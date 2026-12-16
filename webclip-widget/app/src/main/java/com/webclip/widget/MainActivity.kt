package com.webclip.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * شاشة التعليمات + قائمة الودجتات الحالية مع زر «حدّث الآن».
 * التحديث من هنا يتم والتطبيق مفتوح (الـWebView ظاهر للنظام) فهو الأضمن للرسم.
 */
class MainActivity : Activity() {

    private lateinit var list: LinearLayout
    private lateinit var host: ViewGroup

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        list = findViewById(R.id.list)
        host = findViewById(R.id.host)
    }

    override fun onResume() {
        super.onResume()
        rebuildList()
    }

    private fun rebuildList() {
        list.removeAllViews()
        val ids = AppWidgetManager.getInstance(this)
            .getAppWidgetIds(ComponentName(this, ClipWidgetProvider::class.java))

        var any = false
        for (id in ids) {
            val cfg = Store.load(this, id) ?: continue
            any = true

            val row = LinearLayout(this)
            row.orientation = LinearLayout.VERTICAL
            row.setPadding(0, dp(8), 0, dp(8))

            val name = TextView(this)
            name.text = cfg.displayName
            name.textSize = 16f
            row.addView(name)

            val url = TextView(this)
            url.text = cfg.url
            url.textSize = 12f
            url.setTextColor(Color.GRAY)
            row.addView(url)

            val btn = Button(this)
            btn.setText(R.string.refresh_now)
            btn.setOnClickListener {
                btn.isEnabled = false
                btn.setText(R.string.refreshing)
                ClipRenderer(this@MainActivity, host).render(cfg) { bmp, err ->
                    if (bmp != null) {
                        Store.writeBitmap(Store.imageFile(this@MainActivity, id), bmp)
                        Store.markOk(this@MainActivity, id)
                        Toast.makeText(this@MainActivity, R.string.refreshed, Toast.LENGTH_SHORT).show()
                    } else {
                        Store.markError(this@MainActivity, id, err ?: "error")
                        Toast.makeText(this@MainActivity, err ?: "error", Toast.LENGTH_LONG).show()
                    }
                    ClipWidgetProvider.refresh(this@MainActivity, id)
                    btn.isEnabled = true
                    btn.setText(R.string.refresh_now)
                }
            }
            row.addView(btn)
            list.addView(row)
        }

        if (!any) {
            val empty = TextView(this)
            empty.setText(R.string.main_no_widgets)
            list.addView(empty)
        }
    }
}
