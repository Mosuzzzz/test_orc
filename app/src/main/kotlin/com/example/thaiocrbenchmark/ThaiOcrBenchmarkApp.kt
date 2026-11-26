package com.example.thaiocrbenchmark

import android.app.Application
import com.example.thaiocrbenchmark.data.local.BenchmarkDatabaseHelper
import com.example.thaiocrbenchmark.data.repository.BenchmarkRepository
import com.example.thaiocrbenchmark.domain.engine.OcrEngineRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ThaiOcrBenchmarkApp : Application() {

    lateinit var dbHelper: BenchmarkDatabaseHelper
        private set

    lateinit var repository: BenchmarkRepository
        private set

    lateinit var engineRegistry: OcrEngineRegistry
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        dbHelper = BenchmarkDatabaseHelper(this)
        repository = BenchmarkRepository(dbHelper)
        engineRegistry = OcrEngineRegistry.defaultRegistry()

        // Bootstrap bundled benchmark dataset on first launch
        CoroutineScope(Dispatchers.IO).launch {
            engineRegistry.initializeAll(applicationContext)
            val slips = dbHelper.getAllSlips()
            if (slips.isEmpty()) {
                repository.loadBundledBenchmarkDataset(applicationContext)
            }
        }
    }

    override fun onTerminate() {
        super.onTerminate()
        engineRegistry.closeAll()
    }

    companion object {
        lateinit var instance: ThaiOcrBenchmarkApp
            private set
    }
}
