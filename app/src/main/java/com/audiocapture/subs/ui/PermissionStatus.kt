package com.audiocapture.subs.ui

/** Which of the permissions the app needs are currently granted. */
data class PermissionStatus(
    val overlay: Boolean,
    val audio: Boolean,
    /** Always true below Android 13, where notifications need no runtime permission. */
    val notifications: Boolean,
) {
    val allRequiredGranted: Boolean get() = overlay && audio
    val allGranted: Boolean get() = allRequiredGranted && notifications
}

enum class PermissionStep { OVERLAY, AUDIO, NOTIFICATIONS, SCREEN_SHARE }
