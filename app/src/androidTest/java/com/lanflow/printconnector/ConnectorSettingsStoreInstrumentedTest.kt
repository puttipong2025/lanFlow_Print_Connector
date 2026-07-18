package com.lanflow.printconnector

import android.content.Context
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking

internal object ConnectorSettingsStoreDeviceCheck {
    fun run(context: Context) = runBlocking {
        val stores = listOf(ConnectorSettingsStore(context), ConnectorSettingsStore(context))

        val snapshots = stores.map { store -> async { store.get() } }.awaitAll()

        check(snapshots.first() == snapshots.last()) { "DataStore wrappers returned different snapshots" }
    }
}
