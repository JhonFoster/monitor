package com.monitor.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class PaymentMethodTotal(
    val paymentMethod: String,
    val totalCents: Long,
    val count: Int
)

@Dao
interface PurchaseDao {

    @Query(
        """
        SELECT * FROM purchases
        WHERE timestampMillis >= :startMillis AND timestampMillis < :endMillis
        ORDER BY timestampMillis DESC
        """
    )
    fun observePurchasesInRange(startMillis: Long, endMillis: Long): Flow<List<PurchaseEntity>>

    @Query(
        """
        SELECT COALESCE(SUM(amountCents), 0) FROM purchases
        WHERE timestampMillis >= :startMillis AND timestampMillis < :endMillis
        """
    )
    fun observeTotalCentsInRange(startMillis: Long, endMillis: Long): Flow<Long>

    @Query(
        """
        SELECT paymentMethod, COALESCE(SUM(amountCents), 0) AS totalCents, COUNT(*) AS count
        FROM purchases
        WHERE timestampMillis >= :startMillis AND timestampMillis < :endMillis
        GROUP BY paymentMethod
        ORDER BY totalCents DESC
        """
    )
    fun observeTotalsByMethodInRange(
        startMillis: Long,
        endMillis: Long
    ): Flow<List<PaymentMethodTotal>>

    @Query(
        """
        SELECT COUNT(*) FROM purchases
        WHERE dedupHash = :dedupHash AND timestampMillis >= :sinceMillis
        """
    )
    suspend fun countRecentByDedupHash(dedupHash: String, sinceMillis: Long): Int

    @Query(
        """
        SELECT * FROM purchases
        WHERE isManual = 0
          AND amountCents = :amountCents
          AND sourcePackage != :sourcePackage
          AND timestampMillis >= :sinceMillis
          AND timestampMillis <= :untilMillis
        ORDER BY timestampMillis DESC
        LIMIT 1
        """
    )
    suspend fun findRecentCrossAppDuplicate(
        amountCents: Long,
        sourcePackage: String,
        sinceMillis: Long,
        untilMillis: Long
    ): PurchaseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(purchase: PurchaseEntity): Long

    @Update
    suspend fun update(purchase: PurchaseEntity)

    @Query("DELETE FROM purchases WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM purchases")
    suspend fun deleteAll()
}
