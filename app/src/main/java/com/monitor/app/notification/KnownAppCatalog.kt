package com.monitor.app.notification

object KnownAppCatalog {
    private val knownPackages = mapOf(
        "com.nu.production" to "Nubank",
        "br.com.intermedium" to "Inter",
        "com.itau" to "Itaú",
        "com.itau.pers" to "Itaú Personnalité",
        "com.itaucard.activity" to "Itaú Cartões",
        "com.bradesco" to "Bradesco",
        "br.com.bradesco.next" to "Next",
        "com.santander.app" to "Santander",
        "com.santander.way" to "Santander Way",
        "br.com.bb.android" to "Banco do Brasil",
        "br.com.gabba.Caixa" to "Caixa",
        "br.gov.caixa.tem" to "Caixa Tem",
        "com.mercadopago.wallet" to "Mercado Pago",
        "com.picpay" to "PicPay",
        "com.c6bank.app" to "C6 Bank",
        "br.com.uol.ps.myaccount" to "PagBank",
        "com.btg.pactual.digital.mobile" to "BTG Pactual",
        "br.com.xp.carteira" to "XP",
        "com.google.android.apps.walletnfcrel" to "Google Wallet",
        "com.samsung.android.spay" to "Samsung Wallet",
        "com.whatsapp" to "WhatsApp",
        "com.paypal.android.p2pmobile" to "PayPal",
        "com.willbank.app" to "Will Bank",
        "br.com.neon" to "Neon",
        "com.ame.digital" to "Ame Digital",
        "com.recargapay.android" to "RecargaPay"
    )

    val walletPackages = setOf(
        "com.google.android.apps.walletnfcrel",
        "com.samsung.android.spay"
    )

    fun friendlyName(packageName: String, fallbackLabel: String? = null): String {
        knownPackages[packageName]?.let { return it }
        if (!fallbackLabel.isNullOrBlank()) return fallbackLabel
        return packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
    }
}
