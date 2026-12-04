package com.notebook.notes.checklist.ads

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.android.installreferrer.api.InstallReferrerClient
import com.android.installreferrer.api.InstallReferrerStateListener
import timber.log.Timber
import java.util.concurrent.atomic.AtomicBoolean

/** Reads the Play install referrer once and keeps it on the device. */
class ReferrerStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("install_referrer", Context.MODE_PRIVATE)

    val saved: Boolean get() = prefs.getBoolean("saved", false)
    val value: String get() = prefs.getString("value", "").orEmpty()

    /** Calls [onDone] once on the main thread: when the referrer is known, or after [timeoutMs]. */
    fun resolve(timeoutMs: Long = 2_000, onDone: () -> Unit) {
        if (saved) {
            android.util.Log.d("UserType", "referrer already saved: '$value'")
            return onDone()
        }
        android.util.Log.d("UserType", "reading install referrer (max ${timeoutMs}ms)")
        val main = Handler(Looper.getMainLooper())
        val done = AtomicBoolean(false)
        val finish = { if (done.compareAndSet(false, true)) main.post(onDone) }
        main.postDelayed({ finish() }, timeoutMs)
        try {
            val client = InstallReferrerClient.newBuilder(appContext).build()
            client.startConnection(object : InstallReferrerStateListener {
                override fun onInstallReferrerSetupFinished(code: Int) {
                    android.util.Log.d("UserType", "install referrer response code=$code (0=OK)")
                    if (code == InstallReferrerClient.InstallReferrerResponse.OK) {
                        try {
                            prefs.edit().putString("value", client.installReferrer.installReferrer)
                                .putBoolean("saved", true).apply()
//                            prefs.edit().putString("value", "https://play.google.com/store/apps/details?id=com.notebook.notes.checklist&referrer=gclid%3D")
//                                .putBoolean("saved", true).apply()
                        } catch (e: Exception) {
                            Timber.w(e, "install referrer read failed")
                        }
                        client.endConnection()
                    }
                    finish()
                }

                override fun onInstallReferrerServiceDisconnected() {
                    finish()
                }
            })
        } catch (e: Exception) {
            Timber.w(e, "install referrer connect failed")
            finish()
        }
    }
}
