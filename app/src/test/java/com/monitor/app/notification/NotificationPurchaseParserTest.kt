package com.monitor.app.notification

import com.monitor.app.data.model.PaymentMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationPurchaseParserTest {

    @Test
    fun parsesNubankCreditPurchase() {
        val result = NotificationPurchaseParser.parse(
            RawNotificationData(
                packageName = "com.nu.production",
                appName = "Nubank",
                title = "Compra no crédito aprovada",
                text = "Compra de R$ 45,90 APROVADA em SUPERMERCADO EXTRA para o cartão com final 1234.",
                timestampMillis = 1_700_000_000_000L
            )
        )

        assertNotNull(result)
        assertEquals(4590L, result!!.amountCents)
        assertEquals(PaymentMethod.CREDIT, result.paymentMethod)
        assertEquals("SUPERMERCADO EXTRA", result.merchant)
        assertEquals("Nubank", result.sourceAppName)
    }

    @Test
    fun parsesPixSentWithThousandsSeparator() {
        val result = NotificationPurchaseParser.parse(
            RawNotificationData(
                packageName = "br.com.intermedium",
                appName = "Inter",
                title = "Pix enviado",
                text = "Você enviou um Pix de R$ 1.250,50 para João Silva.",
                timestampMillis = 1_700_000_000_000L
            )
        )

        assertNotNull(result)
        assertEquals(125050L, result!!.amountCents)
        assertEquals(PaymentMethod.PIX, result.paymentMethod)
        assertEquals("João Silva", result.merchant)
    }

    @Test
    fun parsesDebitPurchase() {
        val result = NotificationPurchaseParser.parse(
            RawNotificationData(
                packageName = "com.itau",
                appName = "Itaú",
                title = "Compra aprovada",
                text = "Sua compra no débito de R$ 27,50 em IFOOD foi aprovada.",
                timestampMillis = 1_700_000_000_000L
            )
        )

        assertNotNull(result)
        assertEquals(2750L, result!!.amountCents)
        assertEquals(PaymentMethod.DEBIT, result.paymentMethod)
    }

    @Test
    fun parsesGoogleWalletNotificationWithoutExplicitKeyword() {
        val result = NotificationPurchaseParser.parse(
            RawNotificationData(
                packageName = "com.google.android.apps.walletnfcrel",
                appName = "Google Wallet",
                title = "Google Wallet",
                text = "R$ 18,50 em Café do Ponto",
                timestampMillis = 1_700_000_000_000L
            )
        )

        assertNotNull(result)
        assertEquals(1850L, result!!.amountCents)
        assertEquals(PaymentMethod.WALLET, result.paymentMethod)
        assertEquals("Café do Ponto", result.merchant)
    }

    @Test
    fun ignoresReceivedPix() {
        val result = NotificationPurchaseParser.parse(
            RawNotificationData(
                packageName = "com.nu.production",
                appName = "Nubank",
                title = "Transferência recebida",
                text = "Você recebeu um Pix de R$ 250,00 de Maria Oliveira.",
                timestampMillis = 1_700_000_000_000L
            )
        )

        assertNull(result)
    }

    @Test
    fun ignoresRefundAndCreditCardBillNotifications() {
        val refund = NotificationPurchaseParser.parse(
            RawNotificationData(
                packageName = "com.nu.production",
                appName = "Nubank",
                title = "Estorno confirmado",
                text = "Estorno de R$ 45,90 aprovado em SUPERMERCADO EXTRA.",
                timestampMillis = 1_700_000_000_000L
            )
        )
        val bill = NotificationPurchaseParser.parse(
            RawNotificationData(
                packageName = "com.nu.production",
                appName = "Nubank",
                title = "Fatura fechada",
                text = "Sua fatura fechou no valor de R$ 1.420,00.",
                timestampMillis = 1_700_000_000_000L
            )
        )
        val denied = NotificationPurchaseParser.parse(
            RawNotificationData(
                packageName = "com.itau",
                appName = "Itaú",
                title = "Compra negada",
                text = "Compra negada de R$ 99,00 em LOJA X por saldo insuficiente.",
                timestampMillis = 1_700_000_000_000L
            )
        )

        assertNull(refund)
        assertNull(bill)
        assertNull(denied)
    }

    @Test
    fun ignoresNotificationsWithoutCurrency() {
        val result = NotificationPurchaseParser.parse(
            RawNotificationData(
                packageName = "com.nu.production",
                appName = "Nubank",
                title = "Código de verificação",
                text = "Seu código de segurança é 123456.",
                timestampMillis = 1_700_000_000_000L
            )
        )

        assertNull(result)
    }
}
