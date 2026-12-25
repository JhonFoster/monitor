package com.monitor.app.notification

import com.monitor.app.data.model.PaymentMethod
import java.security.MessageDigest
import java.text.Normalizer

data class RawNotificationData(
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val timestampMillis: Long
)

data class ParsedPurchase(
    val amountCents: Long,
    val merchant: String,
    val paymentMethod: PaymentMethod,
    val sourceAppName: String,
    val sourcePackage: String,
    val rawNotificationText: String,
    val timestampMillis: Long,
    val dedupHash: String
)

object NotificationPurchaseParser {

    // Matches R$ 1.234,56 | R$49,90 | R$ 120 | BRL 35,00 | R$ 12.50
    private val currencyRegex = Regex(
        pattern = """(?:R\$|BRL)\s*([0-9]{1,3}(?:\.[0-9]{3})*,[0-9]{2}|[0-9]+,[0-9]{2}|[0-9]+(?:\.[0-9]{2})?)""",
        option = RegexOption.IGNORE_CASE
    )

    // Phrases that indicate income, refund, denied transaction, bill summary, or promo (NOT a new purchase)
    private val exclusionPhrases = listOf(
        "voce recebeu",
        "pix recebido",
        "transferencia recebida",
        "deposito recebido",
        "pagamento recebido",
        "recebido de",
        "estorno",
        "estornada",
        "reembolso",
        "cashback",
        "fatura fechada",
        "fatura fechou",
        "fatura disponivel",
        "fatura vence",
        "vencimento da fatura",
        "limite disponivel",
        "limite aumentado",
        "novo limite",
        "compra negada",
        "compra recusada",
        "compra cancelada",
        "nao aprovada",
        "nao autorizada",
        "saldo insuficiente",
        "cupom de",
        "ganhe r$",
        "desconto de r$",
        "promocao",
        "oferta imperdivel",
        "emprestimo disponivel",
        "pre-aprovado",
        "rendeu r$"
    )

    // Phrases that indicate an actual purchase or outgoing payment
    private val purchaseKeywords = listOf(
        "compra aprovada",
        "compra no",
        "compra na",
        "compra de",
        "compra realizada",
        "compra efetuada",
        "compra autorizada",
        "compra via",
        "voce pagou",
        "pagamento aprovado",
        "pagamento realizado",
        "pagamento efetuado",
        "pagamento confirmado",
        "pago com",
        "pix enviado",
        "enviou um pix",
        "voce enviou",
        "transferencia enviada",
        "transferencia realizada",
        "debito automatico",
        "no debito",
        "no credito",
        "cartao de credito",
        "cartao de debito",
        "cartao final",
        "cartao virtual",
        "passou no",
        "aprovada em",
        "cobranca de",
        "gasto de",
        "saque de"
    )

    private val merchantPatterns = listOf(
        Regex("""(?:aprovada|realizada|efetuada|autorizada|debito|credito|valor de [^ ]+)\s+(?:em|no|na)\s+([A-Za-z0-9À-ÿ&*._' -]{2,45})""", RegexOption.IGNORE_CASE),
        Regex("""(?:em|para)\s+([A-Za-z0-9À-ÿ&*._' -]{2,45})""", RegexOption.IGNORE_CASE)
    )

    private val trailingNoiseRegex = Regex(
        """\s*(?:para o cart[aã]o|no cart[aã]o|com cart[aã]o|com o cart[aã]o|com mercado pago|cart[aã]o final|final \d{4}|[aà]s \d{1,2}[:h]\d{2}|em \d{2}/\d{2}|via pix|\.).*$""",
        RegexOption.IGNORE_CASE
    )

    fun parse(data: RawNotificationData): ParsedPurchase? {
        val combinedRaw = buildString {
            if (data.title.isNotBlank()) append(data.title.trim())
            if (data.text.isNotBlank()) {
                if (isNotEmpty()) append(" — ")
                append(data.text.trim())
            }
        }
        if (combinedRaw.isBlank()) return null

        val normalized = normalizeText(combinedRaw)

        // 1. Reject obvious non-purchase notifications (incoming Pix, refunds, bills, promos, denials)
        if (exclusionPhrases.any { normalized.contains(it) }) {
            return null
        }

        // 2. Extract monetary amount in centavos
        val amountCents = extractAmountCents(combinedRaw) ?: return null
        if (amountCents <= 0L) return null

        // 3. Verify purchase intent (keyword match OR known digital wallet tap notification)
        val isWalletApp = data.packageName in KnownAppCatalog.walletPackages
        val hasPurchaseKeyword = purchaseKeywords.any { normalized.contains(it) }
        if (!hasPurchaseKeyword && !isWalletApp) {
            return null
        }

        val paymentMethod = detectPaymentMethod(normalized, isWalletApp)
        val merchant = extractMerchant(data.title, data.text, data.appName)
        val dedupHash = computeDedupHash(
            packageName = data.packageName,
            amountCents = amountCents,
            normalizedText = normalized
        )

        return ParsedPurchase(
            amountCents = amountCents,
            merchant = merchant,
            paymentMethod = paymentMethod,
            sourceAppName = data.appName,
            sourcePackage = data.packageName,
            rawNotificationText = combinedRaw,
            timestampMillis = data.timestampMillis,
            dedupHash = dedupHash
        )
    }

    internal fun extractAmountCents(text: String): Long? {
        val match = currencyRegex.find(text) ?: return null
        val rawNumber = match.groupValues[1]
        return parseBrazilianAmountToCents(rawNumber)
    }

    internal fun parseBrazilianAmountToCents(raw: String): Long? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return null

        return when {
            cleaned.contains(',') -> {
                // Brazilian format: 1.234,56 or 49,90
                val parts = cleaned.split(',')
                if (parts.size != 2) return null
                val reais = parts[0].replace(".", "").toLongOrNull() ?: return null
                val cents = parts[1].padEnd(2, '0').take(2).toLongOrNull() ?: return null
                reais * 100L + cents
            }
            cleaned.contains('.') -> {
                val parts = cleaned.split('.')
                if (parts.size == 2 && parts[1].length == 2) {
                    // US-style decimal fallback: 49.90
                    val reais = parts[0].toLongOrNull() ?: return null
                    val cents = parts[1].toLongOrNull() ?: return null
                    reais * 100L + cents
                } else {
                    // Thousands separator without cents: 1.200
                    val reais = cleaned.replace(".", "").toLongOrNull() ?: return null
                    reais * 100L
                }
            }
            else -> {
                val reais = cleaned.toLongOrNull() ?: return null
                reais * 100L
            }
        }
    }

    private fun detectPaymentMethod(normalized: String, isWalletApp: Boolean): PaymentMethod {
        return when {
            normalized.contains("pix") -> PaymentMethod.PIX
            normalized.contains("credito") || normalized.contains("cartao virtual") -> PaymentMethod.CREDIT
            normalized.contains("debito") -> PaymentMethod.DEBIT
            isWalletApp || normalized.contains("google wallet") || normalized.contains("samsung pay") -> PaymentMethod.WALLET
            normalized.contains("cartao") -> PaymentMethod.CREDIT
            else -> PaymentMethod.OTHER
        }
    }

    private fun extractMerchant(title: String, text: String, fallbackAppName: String): String {
        val body = text.trim()
        for (pattern in merchantPatterns) {
            val match = pattern.find(body)
            if (match != null) {
                val candidate = match.groupValues[1]
                    .replace(trailingNoiseRegex, "")
                    .trim(' ', '-', ':', '.', ',', ';')
                val normalizedCandidate = normalizeText(candidate)
                if (
                    candidate.length >= 2 &&
                    !normalizedCandidate.startsWith("cartao") &&
                    !normalizedCandidate.startsWith("valor") &&
                    !normalizedCandidate.startsWith("debito") &&
                    !normalizedCandidate.startsWith("credito") &&
                    !normalizedCandidate.startsWith("pix")
                ) {
                    return candidate.take(40)
                }
            }
        }

        val cleanTitle = title.trim()
        if (cleanTitle.isNotBlank() && !normalizeText(cleanTitle).startsWith("compra")) {
            return cleanTitle.take(40)
        }
        return "Compra ($fallbackAppName)"
    }

    private fun normalizeText(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase(), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun computeDedupHash(
        packageName: String,
        amountCents: Long,
        normalizedText: String
    ): String {
        val raw = "$packageName|$amountCents|$normalizedText"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
