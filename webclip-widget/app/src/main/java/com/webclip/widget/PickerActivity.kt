package com.webclip.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.Toast
import org.json.JSONArray
import kotlin.math.roundToInt

/** يعرض الصفحة ليمرّر المستخدم إلى الجزء المطلوب ثم يحدد المستطيل. */
class PickerActivity : Activity() {

    private lateinit var web: WebView
    private lateinit var overlay: SelectionOverlay
    private lateinit var modeBtn: Button
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_picker)

        val url = intent.getStringExtra("url")
        if (url == null) {
            finish()
            return
        }
        widgetId = intent.getIntExtra("id", AppWidgetManager.INVALID_APPWIDGET_ID)
        val desktop = intent.getBooleanExtra("desktop", false)

        web = findViewById(R.id.web)
        overlay = findViewById(R.id.overlay)
        modeBtn = findViewById(R.id.btn_mode)

        Browser.setup(web, desktop)
        web.setBackgroundColor(Color.WHITE)
        web.webViewClient = WebViewClient()
        web.loadUrl(url)

        modeBtn.setOnClickListener {
            overlay.editing = !overlay.editing
            updateModeLabel()
        }
        findViewById<Button>(R.id.btn_save).setOnClickListener { save() }
        findViewById<Button>(R.id.btn_cancel).setOnClickListener { finish() }
        updateModeLabel()

        Toast.makeText(this, R.string.picker_hint, Toast.LENGTH_LONG).show()
    }

    private fun updateModeLabel() {
        modeBtn.setText(if (overlay.editing) R.string.mode_to_scroll else R.string.mode_to_edit)
    }

    private fun save() {
        web.evaluateJavascript("[window.pageXOffset,window.pageYOffset]") { raw ->
            var sx = 0f
            var sy = 0f
            try {
                val arr = JSONArray(raw ?: "[0,0]")
                sx = arr.optDouble(0, 0.0).toFloat()
                sy = arr.optDouble(1, 0.0).toFloat()
            } catch (e: Exception) {
                // نبقي القيم صفراً
            }
            finishWithSelection(sx, sy)
        }
    }

    private fun finishWithSelection(sx: Float, sy: Float) {
        val vw = web.width
        val vh = web.height
        if (vw <= 0 || vh <= 0) return
        val rc = overlay.rect
        val l = rc.left.roundToInt().coerceIn(0, vw - 1)
        val t = rc.top.roundToInt().coerceIn(0, vh - 1)
        val r = rc.right.roundToInt().coerceIn(l + 1, vw)
        val b = rc.bottom.roundToInt().coerceIn(t + 1, vh)

        // لقطة فورية من الشاشة (الـWebView ظاهر الآن) تكون أول صورة للودجت.
        try {
            val full = Bitmap.createBitmap(vw, vh, Bitmap.Config.ARGB_8888)
            web.draw(Canvas(full))
            val crop = Bitmap.createBitmap(full, l, t, r - l, b - t)
            Store.writeBitmap(Store.pickFile(this, widgetId), crop)
        } catch (e: Throwable) {
            // إن فشلت اللقطة سيُنشئ التحديث الأول الصورة
        }

        val data = Intent()
            .putExtra("url", web.url ?: intent.getStringExtra("url"))
            .putExtra("viewW", vw)
            .putExtra("viewH", vh)
            .putExtra("sx", sx)
            .putExtra("sy", sy)
            .putExtra("l", l)
            .putExtra("t", t)
            .putExtra("r", r)
            .putExtra("b", b)
        setResult(RESULT_OK, data)
        finish()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        if (this::web.isInitialized) web.destroy()
        super.onDestroy()
    }
}
