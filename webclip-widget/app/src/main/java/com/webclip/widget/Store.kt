package com.webclip.widget

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.text.format.DateFormat
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Date
import kotlin.math.sqrt

/**
 * إعدادات ودجت واحد.
 * المنطقة المقتطعة تُحفظ كما كانت في شاشة الاختيار: حجم الـWebView، موضع التمرير، ومستطيل الاقتطاع بالبكسل.
 */
data class ClipConfig(
    val url: String,
    val title: String,
    val viewW: Int,
    val viewH: Int,
    val scrollX: Float,
    val scrollY: Float,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val intervalMin: Int,
    val desktop: Boolean,
    val waitSec: Int
) {
    val displayName: String
        get() = title.ifBlank { Uri.parse(url).host ?: url }

    fun toJson(): JSONObject = JSONObject().apply {
        put("url", url)
        put("title", title)
        put("viewW", viewW)
        put("viewH", viewH)
        put("sx", scrollX.toDouble())
        put("sy", scrollY.toDouble())
        put("l", left)
        put("t", top)
        put("r", right)
        put("b", bottom)
        put("interval", intervalMin)
        put("desktop", desktop)
        put("wait", waitSec)
    }

    companion object {
        fun fromJson(o: JSONObject) = ClipConfig(
            url = o.getString("url"),
            title = o.optString("title", ""),
            viewW = o.getInt("viewW"),
            viewH = o.getInt("viewH"),
            scrollX = o.optDouble("sx", 0.0).toFloat(),
            scrollY = o.optDouble("sy", 0.0).toFloat(),
            left = o.getInt("l"),
            top = o.getInt("t"),
            right = o.getInt("r"),
            bottom = o.getInt("b"),
            intervalMin = o.optInt("interval", 60),
            desktop = o.optBoolean("desktop", false),
            waitSec = o.optInt("wait", 3)
        )
    }
}

object Store {
    private const val MAX_PIXELS = 900_000L

    private fun sp(c: Context) = c.getSharedPreferences("clips", Context.MODE_PRIVATE)

    fun save(c: Context, id: Int, cfg: ClipConfig) {
        sp(c).edit().putString("cfg$id", cfg.toJson().toString()).apply()
    }

    fun load(c: Context, id: Int): ClipConfig? {
        val s = sp(c).getString("cfg$id", null) ?: return null
        return try {
            ClipConfig.fromJson(JSONObject(s))
        } catch (e: Exception) {
            null
        }
    }

    fun delete(c: Context, id: Int) {
        sp(c).edit().remove("cfg$id").remove("t$id").remove("e$id").apply()
        imageFile(c, id).delete()
        pickFile(c, id).delete()
    }

    fun imageFile(c: Context, id: Int) = File(c.filesDir, "clip_$id.png")

    /** صورة مؤقتة تُلتقط من شاشة الاختيار قبل الضغط على «حفظ» في شاشة الإعداد. */
    fun pickFile(c: Context, id: Int) = File(c.filesDir, "pick_$id.png")

    /** يحفظ الصورة بعد تصغيرها عند الحاجة (حد الذاكرة في RemoteViews). */
    fun writeBitmap(file: File, bmp: Bitmap) {
        var b = bmp
        val px = bmp.width.toLong() * bmp.height
        if (px > MAX_PIXELS) {
            val f = sqrt(MAX_PIXELS.toDouble() / px)
            b = Bitmap.createScaledBitmap(
                bmp,
                (bmp.width * f).toInt().coerceAtLeast(1),
                (bmp.height * f).toInt().coerceAtLeast(1),
                true
            )
        }
        FileOutputStream(file).use { out -> b.compress(Bitmap.CompressFormat.PNG, 100, out) }
    }

    fun markOk(c: Context, id: Int) {
        sp(c).edit().putLong("t$id", System.currentTimeMillis()).remove("e$id").apply()
    }

    fun markError(c: Context, id: Int, msg: String) {
        sp(c).edit().putString("e$id", msg).apply()
    }

    fun statusText(c: Context, id: Int, cfg: ClipConfig): String {
        val err = sp(c).getString("e$id", null)
        if (err != null) return c.getString(R.string.status_error, cfg.displayName, err)
        val t = sp(c).getLong("t$id", 0L)
        val time = if (t > 0L) DateFormat.getTimeFormat(c).format(Date(t)) else "--"
        return c.getString(R.string.status_ok, cfg.displayName, time)
    }
}
