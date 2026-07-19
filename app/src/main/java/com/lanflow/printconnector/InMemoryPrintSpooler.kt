package com.lanflow.printconnector

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import android.print.PrintJobInfo
import android.printservice.PrintJob
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import java.util.concurrent.atomic.AtomicBoolean

sealed interface PrintPreviewState {
    data class Idle(val message: String = "เปิดใช้ LanFlow Virtual Printer ในการตั้งค่าการพิมพ์") : PrintPreviewState
    data class Preparing(val jobName: String) : PrintPreviewState
    data class Ready(
        val jobName: String,
        val pageCount: Int,
        val media: ThermalMediaProfile,
        val bitmap: Bitmap,
    ) : PrintPreviewState
    data class Connecting(val jobName: String) : PrintPreviewState
    data class Printing(
        val jobName: String,
        val page: Int,
        val pageCount: Int,
    ) : PrintPreviewState
}

/**
 * Process-local owner of the one accepted PrintJob and its PDF descriptor.
 * Android PrintJob and PrintDocument methods are only invoked from [scope]'s main dispatcher.
 */
object InMemoryPrintSpooler {
    private const val CHANNEL_ID = "print_preview"
    private const val NOTIFICATION_ID = 1042
    private const val LOG_TAG = "LanFlowPrint"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableState = MutableStateFlow<PrintPreviewState>(PrintPreviewState.Idle())
    val state: StateFlow<PrintPreviewState> = mutableState.asStateFlow()

    private data class ActiveJob(
        val printJob: PrintJob,
        var incomingDescriptor: ParcelFileDescriptor?,
        val declaredPdfSize: Long,
        val media: ThermalMediaProfile,
        val jobName: String,
        val jobToken: String,
        val cancelRequested: AtomicBoolean = AtomicBoolean(false),
        var pdfDocument: InMemoryPdfDocument? = null,
        var previewBitmap: Bitmap? = null,
        var previewTask: Job? = null,
        var transport: SppPrinterTransport? = null,
        var isPrinting: Boolean = false,
    )

    private var active: ActiveJob? = null
    private var retiringPreviewTask: Job? = null

    fun hasActiveJob(): Boolean = active != null

    fun accept(context: Context, printJob: PrintJob) {
        scope.launch {
            awaitRetiringPreview()
            when (admissionDecision(printJob)) {
                PrintJobAdmissionDecision.ACCEPT -> prepare(context.applicationContext, printJob)
                PrintJobAdmissionDecision.IGNORE_DUPLICATE -> Unit
                PrintJobAdmissionDecision.REJECT_ADDITIONAL -> rejectAdditionalJob(printJob)
            }
        }
    }

    fun recover(context: Context, printJob: PrintJob) {
        scope.launch {
            awaitRetiringPreview()
            when (admissionDecision(printJob)) {
                PrintJobAdmissionDecision.ACCEPT -> prepare(context.applicationContext, printJob)
                PrintJobAdmissionDecision.IGNORE_DUPLICATE -> Unit
                PrintJobAdmissionDecision.REJECT_ADDITIONAL -> rejectAdditionalJob(printJob)
            }
        }
    }

    private suspend fun prepare(context: Context, printJob: PrintJob) {
        var descriptor: ParcelFileDescriptor? = null
        try {
            val initialState = printJob.lifecycleState()
            when (PrintJobStatePolicy.recovery(initialState)) {
                PrintJobRecoveryDecision.PREPARE_PREVIEW -> Unit
                PrintJobRecoveryDecision.FAIL_UNKNOWN_PARTIAL_OUTPUT -> {
                    failRecoveredStartedJob(printJob)
                    return
                }
                PrintJobRecoveryDecision.IGNORE -> return
            }
            if (initialState == PrintJobLifecycleState.QUEUED) {
                check(printJob.start()) { "Print Spooler refused to start the job" }
            }

            val printDocument = printJob.document
            descriptor = requireNotNull(printDocument.data) { "Print Spooler did not provide PDF data" }
            if (initialState == PrintJobLifecycleState.QUEUED) {
                check(printJob.block("รอยืนยันพิมพ์ใน LanFlow")) {
                    "Print Spooler refused to block the job"
                }
            }
            check(printJob.lifecycleState() == PrintJobLifecycleState.BLOCKED) {
                "Print job is not blocked for preview"
            }

            val info = printJob.info
            val mediaId = info.attributes?.mediaSize?.id
            val media = requireNotNull(ThermalMediaProfile.fromMediaId(mediaId)) {
                "ไม่รองรับขนาดกระดาษที่เลือก: ${mediaId ?: "ไม่มีข้อมูลขนาด"}"
            }
            val held = ActiveJob(
                printJob = printJob,
                incomingDescriptor = descriptor,
                declaredPdfSize = printDocument.info.dataSize,
                media = media,
                jobName = info.label?.takeIf { it.isNotBlank() } ?: "งานพิมพ์จาก Chrome",
                jobToken = Integer.toHexString(printJob.id.toString().hashCode()),
            )
            descriptor = null
            active = held
            mutableState.value = PrintPreviewState.Preparing(held.jobName)
            logEvent(held, "preview_prepare state=BLOCKED media=${held.media.mediaId}")
            held.previewTask = scope.launch { renderPreview(context, held) }
        } catch (error: Throwable) {
            descriptor?.closeQuietly()
            if (!printJob.lifecycleState().isTerminal) {
                failDetachedJob(printJob, error.message ?: "เปิดเอกสาร PDF ไม่สำเร็จ")
            }
            mutableState.value = PrintPreviewState.Idle(
                "รับงานพิมพ์ไม่สำเร็จ: ${error.message ?: "ข้อผิดพลาด PDF"}",
            )
        }
    }

    private suspend fun renderPreview(context: Context, held: ActiveJob) {
        var inMemoryDocument: InMemoryPdfDocument? = null
        var previewDescriptor: ParcelFileDescriptor? = null
        var preview: Bitmap? = null
        try {
            val source = requireNotNull(held.incomingDescriptor) { "PDF descriptor was released" }
            inMemoryDocument = withContext(Dispatchers.IO) {
                InMemoryPdfDocument.readFrom(
                    context = context,
                    source = source,
                    declaredSize = held.declaredPdfSize,
                )
            }
            held.incomingDescriptor = null // readFrom fully consumed and closed the spooler stream.
            if (active !== held || held.cancelRequested.get()) {
                inMemoryDocument.close()
                inMemoryDocument = null
                return
            }
            held.pdfDocument = inMemoryDocument
            inMemoryDocument = null
            logEvent(held, "pdf_buffered bytes=${held.pdfDocument?.sizeBytes ?: 0}")

            previewDescriptor = withContext(Dispatchers.IO) {
                requireNotNull(held.pdfDocument) { "In-memory PDF was released" }.openDescriptor()
            }
            val result = withContext(Dispatchers.Default) {
                val renderer = try {
                    PdfRenderer(requireNotNull(previewDescriptor))
                } catch (error: Throwable) {
                    previewDescriptor?.closeQuietly()
                    throw error
                }
                previewDescriptor = null // PdfRenderer now owns and closes this proxy descriptor.
                renderer.use {
                    require(it.pageCount in 1..PdfPageRenderer.MAX_PAGE_COUNT) {
                        "PDF ต้องมี 1-${PdfPageRenderer.MAX_PAGE_COUNT} หน้า"
                    }
                    val bitmap = PdfPageRenderer.renderPage(
                        renderer = it,
                        pageIndex = 0,
                        widthDots = held.media.printableWidthDots,
                        renderMode = PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY,
                    )
                    bitmap to it.pageCount
                }
            }
            preview = result.first
            if (active !== held || held.cancelRequested.get()) {
                preview.recycle()
                return
            }
            held.previewBitmap = preview
            mutableState.value = PrintPreviewState.Ready(
                jobName = held.jobName,
                pageCount = result.second,
                media = held.media,
                bitmap = preview,
            )
            preview = null // Ownership is now held by ActiveJob and the UI state.
            logEvent(held, "preview_ready pages=${result.second}")
            showPreviewNotification(context)
            val settings = withContext(Dispatchers.IO) { ConnectorSettingsStore(context).get() }
            if (settings.printerAddress == null) {
                logEvent(held, "auto_print_waiting reason=no_saved_printer")
            } else {
                logEvent(held, "auto_print_requested gs_v_0=${settings.gsV0Mode.name}")
                print(context, settings)
            }
        } catch (error: Throwable) {
            preview?.takeUnless(Bitmap::isRecycled)?.recycle()
            previewDescriptor?.closeQuietly()
            inMemoryDocument?.close()
            if (active === held) terminate(
                context = context,
                held = held,
                outcome = TerminalOutcome.Failure(error.message ?: "สร้างพรีวิวไม่สำเร็จ"),
            )
        }
    }

    fun print(context: Context, settings: ConnectorSettings) {
        scope.launch {
            val held = active ?: return@launch
            if (held.isPrinting || state.value !is PrintPreviewState.Ready) return@launch
            held.previewTask?.join()
            if (!held.printJob.isBlocked || !held.printJob.start()) {
                terminate(context, held, TerminalOutcome.Failure("เริ่มงานพิมพ์ไม่ได้"))
                return@launch
            }
            held.isPrinting = true
            mutableState.value = PrintPreviewState.Connecting(held.jobName)
            val pdfDocument = held.pdfDocument
            if (pdfDocument == null) {
                terminate(context, held, TerminalOutcome.Failure("ข้อมูล PDF ในหน่วยความจำถูกปิดแล้ว"))
                return@launch
            }

            val transport = SppPrinterTransport(context.applicationContext)
            held.transport = transport
            logEvent(held, "transport_connecting")
            var outcome: TerminalOutcome = TerminalOutcome.Success
            try {
                val transportResult = printDocument(held, pdfDocument, settings, transport)
                outcome = when (transportResult) {
                    PrintTransportResult.Success -> TerminalOutcome.Success
                    is PrintTransportResult.Failure -> TerminalOutcome.Failure(transportResult.reason)
                }
            } catch (_: PrintCancelledException) {
                outcome = TerminalOutcome.Cancelled
            } catch (_: CancellationException) {
                outcome = TerminalOutcome.Cancelled
            } catch (error: Throwable) {
                outcome = TerminalOutcome.Failure(error.message ?: "พิมพ์เอกสารไม่สำเร็จ")
            } finally {
                terminate(context.applicationContext, held, outcome)
            }
        }
    }

    private suspend fun printDocument(
        held: ActiveJob,
        pdfDocument: InMemoryPdfDocument,
        settings: ConnectorSettings,
        transport: SppPrinterTransport,
    ): PrintTransportResult = withContext(Dispatchers.IO) {
        val descriptor = pdfDocument.openDescriptor()
        val renderer = try {
            PdfRenderer(descriptor)
        } catch (error: Throwable) {
            descriptor.closeQuietly()
            throw error
        }
        renderer.use {
            require(it.pageCount in 1..PdfPageRenderer.MAX_PAGE_COUNT) {
                "PDF ต้องมี 1-${PdfPageRenderer.MAX_PAGE_COUNT} หน้า"
            }
            transport.withSession(settings) { session ->
                var documentBytes = 0L
                val initialize = EscPosRasterEncoder.initialize()
                session.write(initialize) { held.cancelRequested.get() }
                documentBytes += initialize.size
                for (pageIndex in 0 until it.pageCount) {
                    if (held.cancelRequested.get()) throw PrintCancelledException()
                    withContext(Dispatchers.Main.immediate) {
                        mutableState.value = PrintPreviewState.Printing(
                            jobName = held.jobName,
                            page = pageIndex + 1,
                            pageCount = it.pageCount,
                        )
                    }
                    var bitmap: Bitmap? = null
                    var pageBytes = 0L
                    try {
                        bitmap = PdfPageRenderer.renderPage(
                            renderer = it,
                            pageIndex = pageIndex,
                            widthDots = held.media.printableWidthDots,
                            renderMode = PdfRenderer.Page.RENDER_MODE_FOR_PRINT,
                        )
                        val printableHeight = BitmapEscPosEncoder.printableHeight(
                            bitmap = bitmap,
                            threshold = settings.rasterThreshold,
                            bottomGuardDots = settings.bottomGuardDots,
                        )
                        for (band in BitmapEscPosEncoder.bands(
                            printableHeight,
                            settings.rasterBandHeightDots,
                        )) {
                            if (held.cancelRequested.get()) throw PrintCancelledException()
                            val bytes = BitmapEscPosEncoder.encodeBand(
                                bitmap = bitmap,
                                band = band,
                                threshold = settings.rasterThreshold,
                                mode = settings.gsV0Mode,
                            )
                            session.write(bytes) { held.cancelRequested.get() }
                            pageBytes += bytes.size
                        }
                    } finally {
                        bitmap?.takeUnless(Bitmap::isRecycled)?.recycle()
                    }
                    documentBytes += pageBytes
                    logEvent(held, "page_written index=${pageIndex + 1}/${it.pageCount} bytes=$pageBytes")
                    withContext(Dispatchers.Main.immediate) {
                        val page = pageIndex + 1
                        held.printJob.setProgress(page.toFloat() / it.pageCount)
                    }
                }
                if (held.cancelRequested.get()) throw PrintCancelledException()
                val finish = EscPosRasterEncoder.finish(settings.feedLines, settings.cutAfterPrint)
                session.write(finish) { held.cancelRequested.get() }
                documentBytes += finish.size
                logEvent(held, "document_written bytes=$documentBytes")
            }
        }
    }

    fun requestCancel(context: Context, printJob: PrintJob) {
        scope.launch {
            val held = active
            if (held == null || held.printJob.id != printJob.id) {
                if (!printJob.lifecycleState().isTerminal) printJob.cancel()
                return@launch
            }
            held.cancelRequested.set(true)
            held.transport?.cancelActiveSession()
            if (!held.isPrinting) terminate(context.applicationContext, held, TerminalOutcome.Cancelled)
        }
    }

    fun cancelActive(context: Context) {
        scope.launch {
            val held = active ?: return@launch
            held.cancelRequested.set(true)
            held.transport?.cancelActiveSession()
            if (!held.isPrinting) terminate(context.applicationContext, held, TerminalOutcome.Cancelled)
        }
    }

    private suspend fun terminate(context: Context, held: ActiveJob, outcome: TerminalOutcome) {
        if (active !== held) return
        var terminalMessage = "ล้างทรัพยากรงานพิมพ์แล้ว แต่ยืนยันสถานะ Android Print Spooler ไม่สำเร็จ"
        try {
            terminalMessage = transitionToTerminalState(held.printJob, outcome)
            logEvent(held, "terminal outcome=${outcome.logName()} state=${held.printJob.lifecycleState()}")
        } finally {
            val previewTask = held.previewTask
                ?.takeIf { it !== coroutineContext[Job] && it.isActive }
            previewTask?.cancel()
            retiringPreviewTask = previewTask
            active = null
            held.previewTask = null
            held.transport?.cancelActiveSession()
            held.transport = null
            held.incomingDescriptor?.closeQuietly()
            held.incomingDescriptor = null
            held.pdfDocument?.close()
            held.pdfDocument = null
            context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
            mutableState.value = PrintPreviewState.Idle(terminalMessage)
            // The displayed bitmap is released by StateFlow/Compose/GC. Recycling it here can
            // invalidate a frame that Compose still owns. Non-UI page bitmaps are recycled eagerly.
            held.previewBitmap = null
        }
    }

    private suspend fun awaitRetiringPreview() {
        val task = retiringPreviewTask ?: return
        task.join()
        if (retiringPreviewTask === task) retiringPreviewTask = null
    }

    private fun admissionDecision(printJob: PrintJob): PrintJobAdmissionDecision {
        val held = active
        return PrintJobStatePolicy.admission(
            hasActiveJob = held != null,
            isSameJob = held?.printJob?.id == printJob.id,
        )
    }

    private fun failRecoveredStartedJob(printJob: PrintJob) {
        val reason = "งานก่อนหน้าหยุดระหว่างพิมพ์ จึงยกเลิกเพื่อป้องกันการพิมพ์ซ้ำ"
        val failed = failDetachedJob(printJob, reason)
        mutableState.value = PrintPreviewState.Idle(
            if (failed) reason else "Android Print Spooler ไม่ยอมปิดงานที่อาจพิมพ์ไปบางส่วน กรุณายกเลิกงานจากระบบ",
        )
    }

    private fun transitionToTerminalState(printJob: PrintJob, outcome: TerminalOutcome): String {
        val command = when (outcome) {
            TerminalOutcome.Success -> PrintJobTerminalCommand.COMPLETE
            TerminalOutcome.Cancelled -> PrintJobTerminalCommand.CANCEL
            is TerminalOutcome.Failure -> PrintJobTerminalCommand.FAIL
        }
        val transitionAccepted = when (outcome) {
            TerminalOutcome.Success -> printJob.complete()
            TerminalOutcome.Cancelled -> printJob.cancel()
            is TerminalOutcome.Failure -> printJob.fail(outcome.reason)
        }
        var evaluation = PrintJobStatePolicy.evaluateTerminal(
            command = command,
            transitionAccepted = transitionAccepted,
            observedState = printJob.lifecycleState(),
        )
        if (evaluation.requestedTransitionConfirmed) {
            return when (outcome) {
                TerminalOutcome.Success -> "ส่งงานพิมพ์ครบทุกหน้าแล้ว"
                TerminalOutcome.Cancelled -> "ยกเลิกงานพิมพ์แล้ว"
                is TerminalOutcome.Failure -> "งานพิมพ์ล้มเหลว: ${outcome.reason}"
            }
        }

        if (evaluation.shouldFallbackToFailure && command != PrintJobTerminalCommand.FAIL) {
            val fallbackAccepted = printJob.fail("Android Print Spooler ปฏิเสธสถานะสุดท้ายของงาน")
            evaluation = PrintJobStatePolicy.evaluateTerminal(
                command = PrintJobTerminalCommand.FAIL,
                transitionAccepted = fallbackAccepted,
                observedState = printJob.lifecycleState(),
            )
            if (evaluation.requestedTransitionConfirmed) {
                return "Android Print Spooler ปฏิเสธสถานะที่ร้องขอ จึงปิดงานเป็นล้มเหลวเพื่อป้องกันการพิมพ์ซ้ำ"
            }
        }

        return when (evaluation.actualState) {
            PrintJobLifecycleState.COMPLETED -> "Android Print Spooler ปิดงานเป็นเสร็จสมบูรณ์แล้ว"
            PrintJobLifecycleState.CANCELLED -> "Android Print Spooler ปิดงานเป็นยกเลิกแล้ว"
            PrintJobLifecycleState.FAILED -> "Android Print Spooler ปิดงานเป็นล้มเหลวแล้ว"
            else -> "ล้างทรัพยากรแล้ว แต่ Android Print Spooler ยังไม่ยอมปิดงาน กรุณายกเลิกงานจากระบบ"
        }
    }

    private fun failDetachedJob(printJob: PrintJob, reason: String): Boolean {
        val accepted = printJob.fail(reason)
        return accepted && printJob.lifecycleState() == PrintJobLifecycleState.FAILED
    }

    private fun rejectAdditionalJob(printJob: PrintJob) {
        if (!failDetachedJob(printJob, "LanFlow รองรับงานในหน่วยความจำครั้งละหนึ่งงาน") &&
            !printJob.lifecycleState().isTerminal
        ) {
            printJob.cancel()
        }
    }

    private fun PrintJob.lifecycleState(): PrintJobLifecycleState = when (info.state) {
        PrintJobInfo.STATE_QUEUED -> PrintJobLifecycleState.QUEUED
        PrintJobInfo.STATE_STARTED -> PrintJobLifecycleState.STARTED
        PrintJobInfo.STATE_BLOCKED -> PrintJobLifecycleState.BLOCKED
        PrintJobInfo.STATE_COMPLETED -> PrintJobLifecycleState.COMPLETED
        PrintJobInfo.STATE_FAILED -> PrintJobLifecycleState.FAILED
        PrintJobInfo.STATE_CANCELED -> PrintJobLifecycleState.CANCELLED
        else -> PrintJobLifecycleState.UNKNOWN
    }

    private fun showPreviewNotification(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.preview_notification_channel),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle(context.getString(R.string.preview_notification_title))
            .setContentText(context.getString(R.string.preview_notification_text))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        try {
            manager.notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // The preview remains available when the user opens the app manually.
        }
    }

    private sealed interface TerminalOutcome {
        data object Success : TerminalOutcome
        data object Cancelled : TerminalOutcome
        data class Failure(val reason: String) : TerminalOutcome
    }

    private fun TerminalOutcome.logName(): String = when (this) {
        TerminalOutcome.Success -> "success"
        TerminalOutcome.Cancelled -> "cancelled"
        is TerminalOutcome.Failure -> "failure"
    }

    private fun logEvent(held: ActiveJob, event: String) {
        Log.i(LOG_TAG, "job=${held.jobToken} $event")
    }

    private class PrintCancelledException : Exception()

    private fun ParcelFileDescriptor.closeQuietly() {
        runCatching { close() }
    }
}
