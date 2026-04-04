package com.aircast.ui.browser

import android.content.Context
import android.util.Log
import com.aircast.app.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONObject
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.WebExtension
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "GeckoRuntimeHolder"

@Singleton
class GeckoRuntimeHolder @Inject constructor(
    @ApplicationContext private val context: Context
) {
    /** Callback invoked when the WebExtension reports a detected video URL. */
    var videoDetectedCallback: ((String) -> Unit)? = null

    /** Live port to the extension background script — null until the extension connects. */
    private var extensionPort: WebExtension.Port? = null

    val runtime: GeckoRuntime by lazy {
        val rt = GeckoRuntime.create(context, buildRuntimeSettings())
        rt.webExtensionController
            .ensureBuiltIn(
                "resource://android/assets/extensions/aircast/",
                "aircast@aircast.app"
            )
            .accept(
                { ext -> if (ext != null) onExtensionReady(ext) },
                { e -> Log.e(TAG, "WebExtension install failed", e) }
            )
        rt
    }

    private fun onExtensionReady(extension: WebExtension) {
        val portDelegate = object : WebExtension.PortDelegate {
            override fun onPortMessage(message: Any, port: WebExtension.Port) {
                if (message is JSONObject) {
                    when (message.optString("type")) {
                        "video" -> {
                            val url = message.optString("url")
                            if (url.isNotBlank()) {
                                videoDetectedCallback?.invoke(url)
                            }
                        }
                    }
                }
            }

            override fun onDisconnect(port: WebExtension.Port) {
                extensionPort = null
            }
        }

        extension.setMessageDelegate(object : WebExtension.MessageDelegate {
            override fun onConnect(port: WebExtension.Port) {
                extensionPort = port
                port.setDelegate(portDelegate)
            }
        }, "aircast")
    }

    /**
     * Toggle the two-layer ad blocker: ContentBlocking ETP at engine level +
     * extension-side adBlockEnabled flag via port message.
     *
     * Must be called on the main thread (GeckoView settings are main-thread only).
     * BrowserViewModel.toggleAdBlock() is invoked from the UI via viewModelScope
     * which defaults to Dispatchers.Main, so no additional handler is needed.
     */
    fun setAdBlockEnabled(enabled: Boolean) {
        runtime.settings.contentBlocking.setAntiTracking(
            if (enabled) ContentBlocking.AntiTracking.DEFAULT else ContentBlocking.AntiTracking.NONE
        )
        runtime.settings.contentBlocking.setEnhancedTrackingProtectionLevel(
            if (enabled) ContentBlocking.EtpLevel.DEFAULT else ContentBlocking.EtpLevel.NONE
        )
        // Notify extension to sync its in-memory adBlockEnabled flag
        extensionPort?.postMessage(
            JSONObject().put("type", "setAdBlock").put("enabled", enabled)
        )
    }

    companion object {
        fun buildRuntimeSettings(): GeckoRuntimeSettings =
            GeckoRuntimeSettings.Builder()
                .fissionEnabled(true)           // GPU crash containment — Mali BAD_ALLOC fix (Fission = multi-process isolation)
                .javaScriptEnabled(true)
                .remoteDebuggingEnabled(BuildConfig.DEBUG)
                .consoleOutput(BuildConfig.DEBUG)
                .contentBlocking(
                    ContentBlocking.Settings.Builder()
                        .antiTracking(ContentBlocking.AntiTracking.DEFAULT)       // BROW-03: AD + ANALYTIC + SOCIAL + TEST
                        .enhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.DEFAULT)  // BROW-03: engine-level ETP
                        .build()
                )
                .build()
    }
}
