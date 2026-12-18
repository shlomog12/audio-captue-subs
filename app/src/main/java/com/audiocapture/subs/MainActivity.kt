package com.audiocapture.subs

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.audiocapture.subs.capture.AudioCaptureService
import com.audiocapture.subs.language.Language
import com.audiocapture.subs.language.SupportedLanguages
import com.audiocapture.subs.settings.AppSettings
import com.google.android.material.materialswitch.MaterialSwitch
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var settings: AppSettings
    private lateinit var sourceSpinner: Spinner
    private lateinit var targetSpinner: Spinner
    private lateinit var apiKeyInput: EditText
    private lateinit var baseUrlInput: EditText
    private lateinit var modelInput: EditText
    private lateinit var showOriginalSwitch: MaterialSwitch
    private lateinit var toggleButton: Button

    private val languages: List<Language> = SupportedLanguages.all

    private val overlayPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (Settings.canDrawOverlays(this)) startCaptureFlow() else toast(R.string.error_overlay_permission)
        }

    private val runtimePermissionsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            if (results[Manifest.permission.RECORD_AUDIO] == true) {
                startCaptureFlow()
            } else {
                toast(R.string.error_audio_permission)
            }
        }

    private val screenCaptureLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val data = result.data
            if (result.resultCode == RESULT_OK && data != null) {
                ContextCompat.startForegroundService(
                    this, AudioCaptureService.startIntent(this, result.resultCode, data),
                )
            } else {
                toast(R.string.error_capture_permission)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        settings = AppSettings(this)

        sourceSpinner = findViewById(R.id.source_language)
        targetSpinner = findViewById(R.id.target_language)
        apiKeyInput = findViewById(R.id.api_key)
        baseUrlInput = findViewById(R.id.api_base_url)
        modelInput = findViewById(R.id.transcription_model)
        showOriginalSwitch = findViewById(R.id.show_original)
        toggleButton = findViewById(R.id.toggle_capture)

        bindSettings()
        toggleButton.setOnClickListener {
            if (AudioCaptureService.running.value) {
                startService(AudioCaptureService.stopIntent(this))
            } else {
                saveSettings()
                startCaptureFlow()
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                AudioCaptureService.running.collect { running ->
                    toggleButton.setText(if (running) R.string.action_stop else R.string.action_start)
                }
            }
        }
    }

    override fun onPause() {
        saveSettings()
        super.onPause()
    }

    private fun bindSettings() {
        val names = languages.map { it.displayName() }
        listOf(sourceSpinner, targetSpinner).forEach { spinner ->
            spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, names).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
        }
        sourceSpinner.setSelection(languages.indexOf(settings.sourceLanguage))
        targetSpinner.setSelection(languages.indexOf(settings.targetLanguage))
        apiKeyInput.setText(settings.apiKey)
        baseUrlInput.setText(settings.apiBaseUrl)
        modelInput.setText(settings.transcriptionModel)
        showOriginalSwitch.isChecked = settings.showOriginalText
    }

    private fun saveSettings() {
        settings.sourceLanguage = languages[sourceSpinner.selectedItemPosition]
        settings.targetLanguage = languages[targetSpinner.selectedItemPosition]
        settings.apiKey = apiKeyInput.text.toString()
        settings.apiBaseUrl = baseUrlInput.text.toString()
        settings.transcriptionModel = modelInput.text.toString()
        settings.showOriginalText = showOriginalSwitch.isChecked
    }

    /** Walks through each prerequisite in turn; every permission callback re-enters here. */
    private fun startCaptureFlow() {
        if (settings.apiKey.isBlank()) {
            apiKeyInput.error = getString(R.string.error_api_key_missing)
            apiKeyInput.requestFocus()
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            overlayPermissionLauncher.launch(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
            return
        }
        val missing = requiredRuntimePermissions().filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (Manifest.permission.RECORD_AUDIO in missing) {
            runtimePermissionsLauncher.launch(missing.toTypedArray())
            return
        }
        val projectionManager = getSystemService(MediaProjectionManager::class.java)
        screenCaptureLauncher.launch(projectionManager.createScreenCaptureIntent())
    }

    private fun requiredRuntimePermissions(): List<String> = buildList {
        add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun toast(messageRes: Int) =
        Toast.makeText(this, messageRes, Toast.LENGTH_LONG).show()
}
