package com.appsflyer.segment.app

import android.app.Application
import android.util.Log
import com.appsflyer.AppsFlyerLib
import com.appsflyer.share.AppsFlyerConversionListener
import com.appsflyer.share.deeplink.DeepLinkListener
import com.appsflyer.share.deeplink.DeepLinkResult
import com.segment.analytics.kotlin.android.Analytics
import com.segment.analytics.kotlin.core.Analytics as CoreAnalytics
import com.segment.analytics.kotlin.destinations.appsflyer.AppsFlyerDestination
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.json.JSONObject

/** Host app owns the AppsFlyer SDK; the Segment destination only forwards events. */
class SampleApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        val devKey = BuildConfig.AF_DEV_KEY
        val writeKey = BuildConfig.SEGMENT_WRITE_KEY
        if (devKey.isBlank() || writeKey.isBlank()) {
            Log.e(TAG, "AF_DEV_KEY or SEGMENT_WRITE_KEY is missing. Set them in example/.env and rebuild.")
        }

        val appsFlyer = AppsFlyerLib.getInstance()
        if (devKey.isNotBlank()) {
            appsFlyer.init(devKey, conversionListener, this)
            appsFlyer.setDebugLog(true)
            appsFlyer.subscribeForDeepLink(deepLinkListener)
            appsFlyer.registerSessionReadyListener { appsFlyer.start() }
        }

        analytics = Analytics(writeKey.ifBlank { "<SEGMENT_WRITE_KEY>" }, applicationContext) {
            trackApplicationLifecycleEvents = true
            flushAt = 1
        }
        analytics.add(AppsFlyerDestination(applicationContext))
        analytics.identify("sample-user", buildJsonObject { put("email", "user@example.com") })
    }

    private val conversionListener = object : AppsFlyerConversionListener {
        override fun onConversionDataSuccess(data: MutableMap<String, Any>?) {
            data ?: return
            Log.d(TAG, "onConversionDataSuccess: status=${data["af_status"]}")
            publishConversion(JSONObject(data).toString(2))
        }

        override fun onConversionDataFail(errorMessage: String?) {
            Log.e(TAG, "onConversionDataFail: $errorMessage")
            publishConversion(JSONObject().put("error", errorMessage ?: "Unknown error").toString(2))
        }
    }

    private val deepLinkListener = DeepLinkListener { result: DeepLinkResult ->
        val link = result.deepLink
        Log.d(TAG, "onDeepLinking: status=${result.status}, value=${link?.deepLinkValue}")
        val payload = JSONObject().put("status", result.status.name)
        link?.deepLinkValue?.let { payload.put("deepLinkValue", it) }
        link?.clickEvent?.let { payload.put("clickEvent", it) }
        val text = payload.toString(2)
        val found = result.status == DeepLinkResult.Status.FOUND && link != null
        deepLinkText = text
        if (found) pendingDeepLinkDialog = text
        onDeepLink?.invoke(text, found)
    }

    companion object {
        const val TAG = "SEG_AF"

        lateinit var analytics: CoreAnalytics
            private set

        // Latest payloads survive Activity recreation; the Activity sets the callbacks while visible.
        @Volatile var conversionText: String? = null
        @Volatile var deepLinkText: String? = null
        @Volatile var pendingDeepLinkDialog: String? = null
        @Volatile var onConversion: ((String) -> Unit)? = null
        @Volatile var onDeepLink: ((String, Boolean) -> Unit)? = null

        private fun publishConversion(text: String) {
            conversionText = text
            onConversion?.invoke(text)
        }
    }
}
