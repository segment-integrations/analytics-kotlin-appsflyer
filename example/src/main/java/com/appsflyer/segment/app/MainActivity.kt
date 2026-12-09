package com.appsflyer.segment.app

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.appsflyer.AppsFlyerLib
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class MainActivity : AppCompatActivity() {

    private lateinit var conversionText: TextView
    private lateinit var deepLinkText: TextView
    private lateinit var eventNameInput: EditText
    private lateinit var propertiesInput: EditText
    private var deepLinkDialog: AlertDialog? = null
    private val padding by lazy { (16 * resources.displayMetrics.density).toInt() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        conversionText = payloadView(SampleApplication.conversionText ?: "Waiting for conversion data…")
        deepLinkText = payloadView(SampleApplication.deepLinkText ?: "No deeplink yet")
        eventNameInput = EditText(this).apply {
            hint = "Event name"
            setSingleLine()
        }
        propertiesInput = EditText(this).apply {
            hint = "Properties (JSON object)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setText("""{"foo":"bar","revenue":1.5}""")
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, padding, padding, padding)
            addView(TextView(context).apply {
                text = "AF x Segment"
                textSize = 24f
                setTypeface(typeface, Typeface.BOLD)
            })
            addView(TextView(context).apply { text = "AppsFlyer SDK ${AppsFlyerLib.getInstance().sdkVersion}" })
            addView(section("Conversion data"))
            addView(conversionText)
            addView(section("Track"))
            addView(button("Track Purchase") {
                track("Purchase", buildJsonObject { put("revenue", 9.99); put("currency", "USD") })
            })
            addView(button("Track Event") { track("Test Event", buildJsonObject {}) })
            addView(eventNameInput)
            addView(propertiesInput)
            addView(button("Track Custom") { trackCustom() })
            addView(section("Deep link"))
            addView(deepLinkText)
        }
        val scroll = ScrollView(this).apply {
            clipToPadding = false
            addView(content)
        }
        setContentView(scroll)
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { view, windowInsets ->
            val bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            windowInsets
        }

        SampleApplication.onConversion = { text -> runOnUiThread { conversionText.text = text } }
        SampleApplication.onDeepLink = { text, found ->
            runOnUiThread {
                deepLinkText.text = text
                if (found) showDeepLinkDialog(SampleApplication.pendingDeepLinkDialog ?: text)
            }
        }
        SampleApplication.conversionText?.let { conversionText.text = it }
        SampleApplication.deepLinkText?.let { deepLinkText.text = it }
        SampleApplication.pendingDeepLinkDialog?.let { showDeepLinkDialog(it) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun onDestroy() {
        SampleApplication.onConversion = null
        SampleApplication.onDeepLink = null
        deepLinkDialog?.dismiss()
        deepLinkDialog = null
        super.onDestroy()
    }

    private fun trackCustom() {
        val name = eventNameInput.text.toString().trim()
        if (name.isEmpty()) return showError("Event name is required")
        val raw = propertiesInput.text.toString().trim()
        val properties = if (raw.isEmpty()) {
            buildJsonObject {}
        } else {
            (runCatching { Json.parseToJsonElement(raw) }.getOrNull() as? JsonObject)
                ?: return showError("Properties must be a JSON object")
        }
        track(name, properties)
    }

    private fun track(name: String, properties: JsonObject) {
        SampleApplication.analytics.track(name, properties)
        Toast.makeText(this, "Tracked $name", Toast.LENGTH_SHORT).show()
    }

    private fun showError(message: String) {
        AlertDialog.Builder(this).setMessage(message).setPositiveButton(android.R.string.ok, null).show()
    }

    private fun showDeepLinkDialog(payload: String) {
        if (isFinishing || isDestroyed) return
        SampleApplication.pendingDeepLinkDialog = null
        deepLinkDialog?.dismiss()
        deepLinkDialog = AlertDialog.Builder(this)
            .setTitle("Deep link")
            .setMessage(payload)
            .setPositiveButton("Done", null)
            .show()
    }

    private fun section(title: String) = TextView(this).apply {
        text = title
        textSize = 18f
        setTypeface(typeface, Typeface.BOLD)
        setPadding(0, padding, 0, padding / 2)
    }

    private fun payloadView(initial: String) = TextView(this).apply {
        text = initial
        typeface = Typeface.MONOSPACE
        textSize = 12f
        setTextIsSelectable(true)
        setBackgroundColor(0xFFEEEEEE.toInt())
        setPadding(padding, padding, padding, padding)
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun button(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        setOnClickListener { onClick() }
    }
}
