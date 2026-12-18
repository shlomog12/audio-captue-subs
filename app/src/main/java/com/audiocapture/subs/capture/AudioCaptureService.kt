package com.audiocapture.subs.capture

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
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
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.audiocapture.subs.MainActivity
import com.audiocapture.subs.R
import com.audiocapture.subs.language.Language
import com.audiocapture.subs.overlay.SubtitleOverlay
import com.audiocapture.subs.settings.AppSettings
import com.audiocapture.subs.transcription.OpenAiTranscriber
import com.audiocapture.subs.transcription.TranscriptionException
import com.audiocapture.subs.transcription.Transcriber
import com.audiocapture.subs.translation.MlKitTranslator
import com.audiocapture.subs.translation.Translator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground service that captures audio played by other apps, cuts it into speech
 * segments, transcribes and translates each one, and shows the result in a floating
 * subtitle window.
 */
class AudioCaptureService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var projection: MediaProjection? = null
    @Volatile
    private var audioRecord: AudioRecord? = null
    private var overlay: SubtitleOverlay? = null
    private var translator: Translator? = null

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() = stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> if (!running.value) start(intent) else Unit
            ACTION_STOP -> stopSelf()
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
        mediaProjection.registerCallback(projectionCallback, Handler(Looper.getMainLooper()))
        projection = mediaProjection

        val settings = AppSettings(this)
        val source = settings.sourceLanguage
        val target = settings.targetLanguage

        val subtitleOverlay = SubtitleOverlay(this, settings.showOriginalText) { stopSelf() }
        subtitleOverlay.show()
        overlay = subtitleOverlay

        val activeTranslator = MlKitTranslator.create(source, target)
        translator = activeTranslator
        val transcriber = OpenAiTranscriber(
            baseUrl = settings.apiBaseUrl,
            apiKey = settings.apiKey,
            model = settings.transcriptionModel,
        )

        val segments = Channel<ShortArray>(
            capacity = SEGMENT_QUEUE_SIZE,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
        scope.launch(Dispatchers.IO) { captureLoop(mediaProjection, segments) }
        scope.launch { processLoop(segments, transcriber, activeTranslator, source, subtitleOverlay) }

        mutableRunning.value = true
    }

    private fun captureLoop(mediaProjection: MediaProjection, segments: SendChannel<ShortArray>) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            Log.e(TAG, "RECORD_AUDIO permission missing")
            segments.close()
            return
        }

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
        val record = AudioRecord.Builder()
            .setAudioFormat(format)
            .setBufferSizeInBytes(maxOf(minBufferBytes, FRAME_SAMPLES * 2 * 4))
            .setAudioPlaybackCaptureConfig(captureConfig)
            .build()
        audioRecord = record

        val segmenter = SpeechSegmenter(SAMPLE_RATE)
        val frame = ShortArray(FRAME_SAMPLES)
        try {
            record.startRecording()
            while (scope.isActive && record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                val read = record.read(frame, 0, frame.size)
                if (read <= 0) {
                    if (read < 0) Log.w(TAG, "AudioRecord.read returned $read")
                    continue
                }
                val chunk = if (read == frame.size) frame.copyOf() else frame.copyOf(read)
                segmenter.accept(chunk)?.let { segments.trySend(it) }
            }
            segmenter.flush()?.let { segments.trySend(it) }
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Audio capture stopped", e)
        } finally {
            runCatching { record.release() }
            segments.close()
        }
    }

    private suspend fun processLoop(
        segments: Channel<ShortArray>,
        transcriber: Transcriber,
        translator: Translator,
        source: Language,
        overlay: SubtitleOverlay,
    ) {
        overlay.setStatus(getString(R.string.status_preparing_translation))
        try {
            translator.prepare()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Translation model download failed", e)
            overlay.setStatus(getString(R.string.status_translation_unavailable))
        }
        overlay.setStatus(getString(R.string.status_listening))

        for (segment in segments) {
            overlay.setStatus(getString(R.string.status_processing))
            try {
                val text = transcriber.transcribe(segment, SAMPLE_RATE, source)
                if (text.isNotBlank()) {
                    overlay.showSubtitle(text, translateOrOriginal(translator, text))
                }
                overlay.setStatus(getString(R.string.status_listening))
            } catch (e: TranscriptionException) {
                Log.w(TAG, "Transcription failed", e)
                overlay.setStatus(getString(R.string.status_error, e.message))
            }
        }
    }

    private suspend fun translateOrOriginal(translator: Translator, text: String): String = try {
        translator.translate(text)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Translation failed", e)
        text
    }

    override fun onDestroy() {
        scope.cancel()
        // Unblocks a pending AudioRecord.read() so the capture loop can finish.
        runCatching { audioRecord?.stop() }
        audioRecord = null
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
        super.onDestroy()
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
        val stop = PendingIntent.getService(
            this, 1, stopIntent(this), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_subtitles)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setContentIntent(openApp)
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(null, getString(R.string.action_stop), stop).build()
            )
            .build()
    }

    companion object {
        private const val TAG = "AudioCaptureService"
        private const val ACTION_START = "com.audiocapture.subs.action.START"
        private const val ACTION_STOP = "com.audiocapture.subs.action.STOP"
        private const val EXTRA_RESULT_CODE = "result_code"
        private const val EXTRA_RESULT_DATA = "result_data"
        private const val CHANNEL_ID = "capture"
        private const val NOTIFICATION_ID = 1

        /** 16 kHz mono is what speech-recognition models expect; it also keeps uploads small. */
        const val SAMPLE_RATE = 16_000
        private const val FRAME_SAMPLES = SAMPLE_RATE / 10 // 100 ms
        private const val SEGMENT_QUEUE_SIZE = 3

        private val mutableRunning = MutableStateFlow(false)
        val running: StateFlow<Boolean> = mutableRunning.asStateFlow()

        fun startIntent(context: Context, resultCode: Int, resultData: Intent): Intent =
            Intent(context, AudioCaptureService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_RESULT_CODE, resultCode)
                .putExtra(EXTRA_RESULT_DATA, resultData)

        fun stopIntent(context: Context): Intent =
            Intent(context, AudioCaptureService::class.java).setAction(ACTION_STOP)
    }
}
