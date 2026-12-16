package com.webclip.widget

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.webkit.WebView
import kotlin.math.roundToInt

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).roundToInt()

fun normalizeUrl(s: String): String {
    val t = s.trim()
    if (t.isEmpty()) return t
    return if (t.contains("://")) t else "https://$t"
}

/** إعدادات WebView المشتركة بين شاشة الاختيار والعرض الخلفي، ليتطابق شكل الصفحة في الحالتين. */
object Browser {
    private const val DESKTOP_UA =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/124.0.0.0 Safari/537.36"

    @SuppressLint("SetJavaScriptEnabled")
    fun setup(wv: WebView, desktop: Boolean) {
        val s = wv.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.useWideViewPort = true
        s.loadWithOverviewMode = true
        s.setSupportZoom(false)
        s.builtInZoomControls = false
        s.mediaPlaybackRequiresUserGesture = true
        if (desktop) s.userAgentString = DESKTOP_UA
        wv.overScrollMode = View.OVER_SCROLL_NEVER
        wv.isVerticalScrollBarEnabled = false
        wv.isHorizontalScrollBarEnabled = false
    }
}
