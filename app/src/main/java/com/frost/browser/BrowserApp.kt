package com.frost.browser

import android.app.Application
import android.util.Log
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings

class BrowserApp : Application() {
    lateinit var geckoRuntime: GeckoRuntime
        private set

    lateinit var preferences: BrowserPreferences
        private set

    lateinit var extensionManager: ExtensionManager
        private set

    override fun onCreate() {
        super.onCreate()

        preferences = BrowserPreferences(this)

        val contentBlocking = ContentBlocking.Settings.Builder()
            .antiTracking(ContentBlocking.AntiTracking.STRICT)
            .enhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.STRICT)
            .safeBrowsing(ContentBlocking.SafeBrowsing.DEFAULT)
            .build()

        val settings = GeckoRuntimeSettings.Builder()
            .contentBlocking(contentBlocking)
            .javaScriptEnabled(true)
            .consoleOutput(false)
            .build()

        geckoRuntime = GeckoRuntime.create(this, settings)
        extensionManager = ExtensionManager(geckoRuntime)

        geckoRuntime.webExtensionController
            .ensureBuiltIn(
                "resource://android/assets/extensions/frost_core/",
                "frost-core@frostbrowser.app"
            )
            .accept(
                { ext ->
                    Log.i("FrostBrowser", "Built-in extension active: ${ext?.id}")
                    extensionManager.refreshInstalled()
                },
                { err -> Log.e("FrostBrowser", "Failed to load built-in extension", err) }
            )
    }
}
