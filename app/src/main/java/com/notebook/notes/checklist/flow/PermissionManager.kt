package com.notebook.notes.checklist.flow

import android.Manifest
import android.os.Build
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Decides which runtime permissions SplashActivity requests (Remote Config driven).
 */
@Singleton
class PermissionManager @Inject constructor(
    private val remoteConfigManager: RemoteConfigManager
) {

    fun splashPermissionsToRequest(
        mode: SplashPermissionMode = remoteConfigManager.getSplashPermissionMode()
    ): List<String> {
        val permissions = mutableListOf<String>()
        when (mode) {
            SplashPermissionMode.NONE -> Unit
            SplashPermissionMode.NOTIFICATION -> addNotification(permissions)
        }
        return permissions
    }

    private fun addNotification(permissions: MutableList<String>) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
