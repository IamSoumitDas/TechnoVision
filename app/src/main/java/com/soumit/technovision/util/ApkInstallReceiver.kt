package com.soumit.technovision.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ApkInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ApkInstaller.ACTION_INSTALL_STATUS) {
            ApkInstaller.onInstallCallback(intent)
        }
    }
}
