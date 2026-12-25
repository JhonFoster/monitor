package com.monitor.app

import android.app.Application
import com.monitor.app.data.local.MonitorDatabase
import com.monitor.app.data.repository.PurchaseRepository

class MonitorApplication : Application() {

    val database: MonitorDatabase by lazy {
        MonitorDatabase.getInstance(this)
    }

    val repository: PurchaseRepository by lazy {
        PurchaseRepository(
            purchaseDao = database.purchaseDao(),
            context = this
        )
    }
}
