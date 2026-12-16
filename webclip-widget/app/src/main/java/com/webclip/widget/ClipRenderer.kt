package com.webclip.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient

/**
 * يحمّل الصفحة في WebView، يعيد التمرير إلى نفس الموضع الذي اختاره المستخدم،
 * ثم يلتقط المستطيل المحدد كصورة. يجب استدعاؤه من الخيط الرئيسي.
 *
 * إذا مُرّر [host] يُضاف الـWebView إلى الواجهة (يكون مرئياً للنظام) وهذا أضمن للرسم؛
 * وإلا يُرسم خارج الشاشة.
 */
class ClipRenderer(private val context: Context, private val host: ViewGroup? = null) {

    private val handler = Handler(Looper.getMainLooper())
    private var web: WebView? = null
    private var done = false
    private var capturing = false
    private var captured = false
    private var callback: ((Bitmap?, String?) -> Unit)? = null
    private var cfg: ClipConfig? = null

    private val captureTask = Runnable { scrollThenCapture() }

    fun render(config: ClipConfig, cb: (Bitmap?, String?) -> Unit) {
        cfg = config
        callback = cb

        val wv = WebView(context)
        web = wv
        Browser.setup(wv, config.desktop)
        wv.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                handler.removeCallbacks(captureTask)
                handler.postDelayed(captureTask, config.waitSec * 1000L)
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    fail(error?.description?.toString() ?: "network")
                }
            }
        }

        if (host != null) {
            host.addView(wv, ViewGroup.LayoutParams(config.viewW, config.viewH))
        } else {
            wv.measure(
                View.MeasureSpec.makeMeasureSpec(config.viewW, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(config.viewH, View.MeasureSpec.EXACTLY)
            )
            wv.layout(0, 0, config.viewW, config.viewH)
        }
        wv.onResume()
        wv.resumeTimers()

        // مهلة قصوى: إن لم تنتهِ الصفحة من التحميل نلتقط ما ظهر حتى الآن.
        handler.postDelayed({
            if (!capturing) scrollThenCapture() else fail("timeout")
        }, 75_000L)

        wv.loadUrl(config.url)
    }

    private fun scrollThenCapture() {
        val wv = web
        val c = cfg
        if (done || capturing || wv == null || c == null) return
        capturing = true
        wv.evaluateJavascript("window.scrollTo(${c.scrollX},${c.scrollY});", null)
        handler.postDelayed({
            val w = web
            if (w != null && !done) {
                // احتياط: إن لم يصل رد حالة الرسم نلتقط على أي حال.
                handler.postDelayed({ capture() }, 4000L)
                w.postVisualStateCallback(System.nanoTime(), object : WebView.VisualStateCallback() {
                    override fun onComplete(requestId: Long) {
                        capture()
                    }
                })
            }
        }, 600L)
    }

    private fun capture() {
        val wv = web
        val c = cfg
        if (done || captured || wv == null || c == null) return
        captured = true
        try {
            val full = Bitmap.createBitmap(c.viewW, c.viewH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(full)
            canvas.drawColor(Color.WHITE)
            wv.draw(canvas)

            val l = c.left.coerceIn(0, c.viewW - 1)
            val t = c.top.coerceIn(0, c.viewH - 1)
            val r = c.right.coerceIn(l + 1, c.viewW)
            val b = c.bottom.coerceIn(t + 1, c.viewH)
            val out = Bitmap.createBitmap(full, l, t, r - l, b - t)
            if (out !== full) full.recycle()
            finish(out, null)
        } catch (e: Throwable) {
            fail(e.message ?: "capture failed")
        }
    }

    private fun cleanup() {
        handler.removeCallbacksAndMessages(null)
        val wv = web
        web = null
        if (wv != null) {
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.stopLoading()
            wv.loadUrl("about:blank")
            wv.destroy()
        }
    }

    private fun finish(bmp: Bitmap?, err: String?) {
        if (done) return
        done = true
        cleanup()
        callback?.invoke(bmp, err)
    }

    private fun fail(msg: String) = finish(null, msg)

    /** إلغاء بدون استدعاء الـcallback (مثلاً عند إيقاف المهمة من النظام). */
    fun cancel() {
        if (done) return
        done = true
        cleanup()
    }
}
