package com.audiocapture.subs.capture

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.service.quicksettings.TileService
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.audiocapture.subs.MainActivity
import com.audiocapture.subs.R
import com.audiocapture.subs.history.HistoryEntry
import com.audiocapture.subs.history.HistoryRepository
import com.audiocapture.subs.language.Language
import com.audiocapture.subs.overlay.SubtitleOverlay
import com.audiocapture.subs.settings.AppSettings
import com.audiocapture.subs.tile.CaptionsTileService
import com.audiocapture.subs.transcription.ErrorKind
import com.audiocapture.subs.transcription.ErrorMessages
import com.audiocapture.subs.transcription.StreamingSession
import com.audiocapture.subs.transcription.StreamingTranscriber
import com.audiocapture.subs.transcription.TranscriberFactory
import com.audiocapture.subs.transcription.Transcriber
import com.audiocapture.subs.transcription.TranscriptionException
import com.audiocapture.subs.translation.MlKitTranslator
import com.audiocapture.subs.translation.Translator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground service that captures audio played by other apps, transcribes and translates
 * it, and shows the result in a floating subtitle window.
 *
 * Batch providers get one request per spoken phrase (cut by [SpeechSegmenter]); streaming
 * providers receive audio continuously while someone is speaking (gated by [SpeechGate]).
 */
class AudioCaptureService : Service(), SubtitleOverlay.Callbacks {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var settings: AppSettings
    private lateinit var history: HistoryRepository
    private var projection: MediaProjection? = null
    private var overlay: SubtitleOverlay? = null
    private var translator: Translator? = null
    private var sessionId = 0L

    @Volatile
    private var audioRecord: AudioRecord? = null

    @Volatile
    private var streamingSession: StreamingSession? = null

    /** Last moment any sound (not necessarily speech) was captured, for the "blocked app" hint. */
    @Volatile
    private var lastAudibleAt = 0L
    private var noAudioHintShown = false

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() = stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> if (!running.value) start(intent)
            ACTION_TOGGLE_PAUSE -> onPauseToggled()
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun start(intent: Intent) {
        // Must be in the foreground before obtaining the MediaProjection (Android 14+).
        startForeground(
            NOTIFICATION_ID,
            buildNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
        )

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        val resultData = IntentCompat.getParcelableExtra(intent, EXTRA_RESULT_DATA, Intent::class.java)
        val mediaProjection = resultData?.let {
            getSystemService(MediaProjectionManager::class.java).getMediaProjection(resultCode, it)
        }
        if (mediaProjection == null) {
            Log.e(TAG, "Screen capture permission was not granted")
            stopSelf()
            return
        }
        mediaProjection.registerCallback(projectionCallback, mainHandler)
        projection = mediaProjection

        settings = AppSettings(this)
        history = HistoryRepository(this)
        sessionId = System.currentTimeMillis()
        lastAudibleAt = SystemClock.elapsedRealtime()
        val source = settings.sourceLanguage
        val config = settings.config()

        val subtitleOverlay = SubtitleOverlay(this, settings, this)
        subtitleOverlay.show()
        overlay = subtitleOverlay

        val activeTranslator = MlKitTranslator.create(source, settings.targetLanguage)
        translator = activeTranslator

        mutablePaused.value = false
        mutableRunning.value = true
        requestTileUpdate()

        scope.launch {
            prepareTranslator(activeTranslator, subtitleOverlay)
            val streaming = TranscriberFactory.createStreaming(config)
            if (streaming != null) {
                runStreaming(mediaProjection, streaming, source, activeTranslator)
            } else {
                runBatch(mediaProjection, TranscriberFactory.create(config), source, activeTranslator)
            }
        }
    }

    private suspend fun prepareTranslator(translator: Translator, overlay: SubtitleOverlay) {
        overlay.setStatus(getString(R.string.status_preparing_translation))
        try {
            translator.prepare()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Translation model download failed", e)
            overlay.setStatus(getString(R.string.status_translation_unavailable), isError = true)
            delay(STATUS_ERROR_DISPLAY_MS)
        }
        showListening()
    }

    // region Batch mode

    private suspend fun runBatch(
        mediaProjection: MediaProjection,
        transcriber: Transcriber,
        source: Language,
        translator: Translator,
    ) {
        val segments = Channel<ShortArray>(SEGMENT_QUEUE_SIZE, BufferOverflow.DROP_OLDEST)
        val segmenter = SpeechSegmenter(
            SAMPLE_RATE,
            silenceToCloseMs = BATCH_SILENCE_TO_CLOSE_MS,
            maxSegmentMs = BATCH_MAX_SEGMENT_MS,
        )
        scope.launch(Dispatchers.IO) {
            captureLoop(mediaProjection, onPausedFrame = { segmenter.reset() }) { frame ->
                segmenter.accept(frame)?.let { segments.trySend(it) }
            }
            segmenter.flush()?.let { segments.trySend(it) }
            segments.close()
        }

        for (segment in segments) {
            if (paused.value) continue
            overlay?.setActive(true)
            try {
                val text = transcriber.transcribe(segment, SAMPLE_RATE, source)
                if (text.isNotBlank()) commitSubtitle(text, translator)
                showListening()
            } catch (e: TranscriptionException) {
                Log.w(TAG, "Transcription failed", e)
                showError(e)
            } finally {
                overlay?.setActive(false)
            }
        }
    }

    // endregion

    // region Streaming mode

    private suspend fun runStreaming(
        mediaProjection: MediaProjection,
        transcriber: StreamingTranscriber,
        source: Language,
        translator: Translator,
    ) {
        val gate = SpeechGate(SAMPLE_RATE)
        var lastSentAt = 0L
        scope.launch(Dispatchers.IO) {
            captureLoop(mediaProjection, onPausedFrame = { gate.reset() }) { frame ->
                val session = streamingSession ?: return@captureLoop
                val now = SystemClock.elapsedRealtime()
                val toSend = gate.accept(frame)
                if (toSend.isNotEmpty()) {
                    toSend.forEach(session::sendAudio)
                    lastSentAt = now
                } else if (now - lastSentAt > KEEP_ALIVE_INTERVAL_MS) {
                    session.keepAlive()
                    lastSentAt = now
                }
            }
        }

        while (scope.isActive) {
            val session = transcriber.open(source, SAMPLE_RATE)
            streamingSession = session
            try {
                session.results.collect { result ->
                    if (paused.value) return@collect
                    if (result.isFinal) {
                        overlay?.setActive(false)
                        commitSubtitle(result.text, translator)
                        showListening()
                    } else {
                        overlay?.setActive(true)
                        overlay?.showPartial(result.text)
                    }
                }
            } catch (e: TranscriptionException) {
                Log.w(TAG, "Streaming transcription failed", e)
                showError(e)
                if (e.kind == ErrorKind.INVALID_KEY || e.kind == ErrorKind.QUOTA) return
            } finally {
                streamingSession = null
                session.close()
                overlay?.setActive(false)
            }
            delay(RECONNECT_DELAY_MS)
        }
    }

    // endregion

    /**
     * Reads captured audio until the service stops, passing each 100 ms frame to [onFrame]
     * unless paused. Runs on an IO thread.
     */
    private fun captureLoop(
        mediaProjection: MediaProjection,
        onPausedFrame: () -> Unit,
        onFrame: (ShortArray) -> Unit,
    ) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            Log.e(TAG, "RECORD_AUDIO permission missing")
            return
        }
        val record = createAudioRecord(mediaProjection)
        audioRecord = record
        val frame = ShortArray(FRAME_SAMPLES)
        try {
            record.startRecording()
            while (scope.isActive && record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                val read = record.read(frame, 0, frame.size)
                if (read <= 0) {
                    if (read < 0) Log.w(TAG, "AudioRecord.read returned $read")
                    continue
                }
                val chunk = frame.copyOf(read)
                trackAudibility(chunk)
                if (paused.value) onPausedFrame() else onFrame(chunk)
            }
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Audio capture stopped", e)
        } finally {
            runCatching { record.release() }
        }
    }

    private fun createAudioRecord(mediaProjection: MediaProjection): AudioRecord {
        val captureConfig = AudioPlaybackCaptureConfiguration.Builder(mediaProjection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .build()
        val minBufferBytes = AudioRecord.getMinBufferSize(
            SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
        )
        @Suppress("MissingPermission") // checked by the caller
        return AudioRecord.Builder()
            .setAudioFormat(format)
            .setBufferSizeInBytes(maxOf(minBufferBytes, FRAME_SAMPLES * 2 * 4))
            .setAudioPlaybackCaptureConfig(captureConfig)
            .build()
    }

    /** Shows a hint when nothing at all is captured for a while: the playing app may block capture. */
    private fun trackAudibility(frame: ShortArray) {
        val now = SystemClock.elapsedRealtime()
        if (SpeechSegmenter.rms(frame) >= AUDIBLE_RMS) {
            lastAudibleAt = now
            if (noAudioHintShown) {
                noAudioHintShown = false
                mainHandler.post { showListening() }
            }
        } else if (!noAudioHintShown && !paused.value && now - lastAudibleAt > NO_AUDIO_HINT_MS) {
            noAudioHintShown = true
            mainHandler.post { overlay?.setStatus(getString(R.string.status_no_audio)) }
        }
    }

    private suspend fun commitSubtitle(original: String, translator: Translator) {
        val translation = try {
            translator.translate(original)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Translation failed", e)
            original
        }
        overlay?.showSubtitle(original, translation)
        if (settings.saveHistory) {
            scope.launch {
                history.append(HistoryEntry(System.currentTimeMillis(), sessionId, original, translation))
            }
        }
    }

    private fun showListening() {
        overlay?.setStatus(
            getString(if (paused.value) R.string.status_paused else R.string.status_listening)
        )
    }

    private fun showError(error: TranscriptionException) {
        overlay?.setStatus(ErrorMessages.describe(this, error), isError = true)
    }

    // region Overlay callbacks

    override fun onCloseRequested() = stopSelf()

    override fun onPauseToggled() {
        if (!running.value) return
        mutablePaused.value = !paused.value
        overlay?.setPaused(paused.value)
        overlay?.setActive(false)
        showListening()
        requestTileUpdate()
    }

    override fun onOpenAppRequested() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .setAction(MainActivity.ACTION_OPEN_PROVIDER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    // endregion

    override fun onDestroy() {
        scope.cancel()
        // Unblocks a pending AudioRecord.read() so the capture loop can finish.
        runCatching { audioRecord?.stop() }
        audioRecord = null
        streamingSession?.close()
        streamingSession = null
        projection?.run {
            unregisterCallback(projectionCallback)
            stop()
        }
        projection = null
        overlay?.dismiss()
        overlay = null
        translator?.close()
        translator = null
        mutableRunning.value = false
        mutablePaused.value = false
        requestTileUpdate()
        super.onDestroy()
    }

    private fun requestTileUpdate() {
        TileService.requestListeningState(this, ComponentName(this, CaptionsTileService::class.java))
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            )
        )
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val pause = PendingIntent.getService(
            this, 2, Intent(this, AudioCaptureService::class.java).setAction(ACTION_TOGGLE_PAUSE),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(this, 1, stopIntent(this), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_subtitles)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setContentIntent(openApp)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, getString(R.string.action_pause_resume), pause).build())
            .addAction(Notification.Action.Builder(null, getString(R.string.action_stop), stop).build())
            .build()
    }

    companion object {
        private const val TAG = "AudioCaptureService"
        private const val ACTION_START = "com.audiocapture.subs.action.START"
        private const val ACTION_STOP = "com.audiocapture.subs.action.STOP"
        private const val ACTION_TOGGLE_PAUSE = "com.audiocapture.subs.action.TOGGLE_PAUSE"
        private const val EXTRA_RESULT_CODE = "result_code"
        private const val EXTRA_RESULT_DATA = "result_data"
        private const val CHANNEL_ID = "capture"
        private const val NOTIFICATION_ID = 1

        /** 16 kHz mono is what speech-recognition models expect; it also keeps uploads small. */
        const val SAMPLE_RATE = 16_000
        private const val FRAME_SAMPLES = SAMPLE_RATE / 10 // 100 ms
        private const val SEGMENT_QUEUE_SIZE = 3

        // Shorter than the segmenter defaults: subtitles appear sooner, at the cost of
        // occasionally splitting a long sentence in two.
        private const val BATCH_SILENCE_TO_CLOSE_MS = 400
        private const val BATCH_MAX_SEGMENT_MS = 4_000
        private const val KEEP_ALIVE_INTERVAL_MS = 8_000L
        private const val RECONNECT_DELAY_MS = 3_000L
        private const val STATUS_ERROR_DISPLAY_MS = 2_500L
        private const val NO_AUDIO_HINT_MS = 20_000L
        private const val AUDIBLE_RMS = 30.0

        private val mutableRunning = MutableStateFlow(false)
        val running: StateFlow<Boolean> = mutableRunning.asStateFlow()

        private val mutablePaused = MutableStateFlow(false)
        val paused: StateFlow<Boolean> = mutablePaused.asStateFlow()

        fun startIntent(context: Context, resultCode: Int, resultData: Intent): Intent =
            Intent(context, AudioCaptureService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_RESULT_CODE, resultCode)
                .putExtra(EXTRA_RESULT_DATA, resultData)

        fun togglePauseIntent(context: Context): Intent =
            Intent(context, AudioCaptureService::class.java).setAction(ACTION_TOGGLE_PAUSE)

        fun stopIntent(context: Context): Intent =
            Intent(context, AudioCaptureService::class.java).setAction(ACTION_STOP)
    }
}
