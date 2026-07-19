package com.lanflow.printconnector

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle

/** Minimal offline device-check runner; it never reads or logs print payloads. */
class LanFlowInstrumentationRunner : Instrumentation() {
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        start()
    }

    override fun onStart() {
        val results = Bundle()
        try {
            @Suppress("DEPRECATION")
            val appContext = targetContext
            PdfPageRendererDeviceCheck.run(appContext)
            ConnectorSettingsStoreDeviceCheck.run(appContext)
            results.putString("stream", "Non-seekable PDF pipe, renderer, and DataStore checks passed")
            finish(Activity.RESULT_OK, results)
        } catch (error: Throwable) {
            results.putString(
                "stream",
                "Device check failed: ${error::class.java.simpleName}: ${error.message ?: "unknown error"}",
            )
            finish(Activity.RESULT_CANCELED, results)
        }
    }
}
