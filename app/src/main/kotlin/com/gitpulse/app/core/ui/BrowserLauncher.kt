package com.gitpulse.app.core.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent

object BrowserLauncher {
    fun openUrl(context: Context, url: String) {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return

        val openedWithCustomTab = runCatching {
            val customTabsIntent = CustomTabsIntent.Builder()
                .setShowTitle(true)
                .setUrlBarHidingEnabled(true)
                .build()
            customTabsIntent.launchUrl(context, uri)
            true
        }.getOrDefault(false)

        if (openedWithCustomTab) return

        val openedWithBrowser = runCatching {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)

        if (!openedWithBrowser) {
            Toast.makeText(context, "未找到可用的浏览器打开链接", Toast.LENGTH_SHORT).show()
        }
    }
}
