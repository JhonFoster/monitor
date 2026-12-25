package com.monitor.app.data.model

enum class PaymentMethod(val label: String) {
    CREDIT("Crédito"),
    DEBIT("Débito"),
    PIX("Pix"),
    WALLET("Carteira"),
    OTHER("Outro");

    companion object {
        fun fromName(value: String): PaymentMethod =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: OTHER
    }
}
