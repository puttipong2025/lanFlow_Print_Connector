package com.lanflow.printconnector

import android.print.PrintAttributes
import android.print.PrinterCapabilitiesInfo
import android.print.PrinterId
import android.print.PrinterInfo
import android.printservice.PrintJob
import android.printservice.PrintService
import android.printservice.PrinterDiscoverySession

class LanFlowPrintService : PrintService() {
    override fun onConnected() {
        super.onConnected()
        // The system spooler survives our process. Reacquire the first non-terminal job on reconnect.
        activePrintJobs
            .filterNot { it.isCompleted || it.isFailed || it.isCancelled }
            .forEachIndexed { index, job ->
                if (index == 0) InMemoryPrintSpooler.recover(applicationContext, job)
                else InMemoryPrintSpooler.accept(applicationContext, job)
            }
    }

    override fun onPrintJobQueued(printJob: PrintJob) {
        InMemoryPrintSpooler.accept(applicationContext, printJob)
    }

    override fun onRequestCancelPrintJob(printJob: PrintJob) {
        InMemoryPrintSpooler.requestCancel(applicationContext, printJob)
    }

    override fun onCreatePrinterDiscoverySession(): PrinterDiscoverySession =
        LanFlowPrinterDiscoverySession()

    private inner class LanFlowPrinterDiscoverySession : PrinterDiscoverySession() {
        private val printerId: PrinterId = generatePrinterId("lanflow_virtual_thermal")

        override fun onStartPrinterDiscovery(priorityList: MutableList<PrinterId>) {
            addPrinters(listOf(buildPrinter()))
        }

        override fun onStopPrinterDiscovery() = Unit

        override fun onValidatePrinters(printerIds: MutableList<PrinterId>) {
            if (printerId in printerIds) addPrinters(listOf(buildPrinter()))
        }

        override fun onStartPrinterStateTracking(printerId: PrinterId) {
            if (this.printerId == printerId) addPrinters(listOf(buildPrinter()))
        }

        override fun onStopPrinterStateTracking(printerId: PrinterId) = Unit

        override fun onDestroy() = Unit

        private fun buildPrinter(): PrinterInfo {
            val media58 = PrintAttributes.MediaSize(
                ThermalMediaProfile.PAPER_58_MM.mediaId,
                ThermalMediaProfile.PAPER_58_MM.label,
                2_283,
                7_874,
            )
            val media80 = PrintAttributes.MediaSize(
                ThermalMediaProfile.PAPER_80_MM.mediaId,
                ThermalMediaProfile.PAPER_80_MM.label,
                3_150,
                7_874,
            )
            val resolution = PrintAttributes.Resolution("203_dpi", "203 DPI", 203, 203)
            val capabilities = PrinterCapabilitiesInfo.Builder(printerId)
                .addMediaSize(media58, false)
                .addMediaSize(media80, true)
                .addResolution(resolution, true)
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .setColorModes(
                    PrintAttributes.COLOR_MODE_MONOCHROME,
                    PrintAttributes.COLOR_MODE_MONOCHROME,
                )
                .build()
            return PrinterInfo.Builder(
                printerId,
                getString(R.string.virtual_printer_name),
                PrinterInfo.STATUS_IDLE,
            )
                .setCapabilities(capabilities)
                .build()
        }
    }
}
