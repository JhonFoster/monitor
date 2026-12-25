package com.monitor.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "purchases",
    indices = [
        Index(value = ["timestampMillis"]),
        Index(value = ["dedupHash", "timestampMillis"])
    ]
)
data class PurchaseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val amountCents: Long,
    val merchant: String,
    val paymentMethod: String,
    val sourceAppName: String,
    val sourcePackage: String,
    val rawNotificationText: String,
    val timestampMillis: Long,
    val dedupHash: String,
    val isManual: Boolean = false
)
