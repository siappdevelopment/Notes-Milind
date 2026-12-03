package com.notebook.notes.checklist.flow

/**
 * Controls which runtime permissions Splash requests before entering [screen_flow].
 */
enum class SplashPermissionMode {
    NONE,
    NOTIFICATION,
    ;

    companion object {
        fun fromRemoteValue(value: String): SplashPermissionMode =
            when (value.trim().uppercase()) {
                "NOTIFICATION", "BOTH" -> NOTIFICATION // BOTH was notification + phone; phone is gone
                else -> NONE
            }
    }
}
