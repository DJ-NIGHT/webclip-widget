package com.webclip.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

/** تظهر عند إضافة الودجت (وعند إعادة ضبطه): الرابط، المنطقة، مدة التحديث. */
class ConfigureActivity : Activity() {

    private class Selection(
        val url: String,
        val viewW: Int,
        val viewH: Int,
        val sx: Float,
        val sy: Float,
        val l: Int,
        val t: Int,
        val r: Int,
        val b: Int
    )

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var sel: Selection? = null

    private lateinit var urlEdit: EditText
    private lateinit var titleEdit: EditText
    private lateinit var waitEdit: EditText
    private lateinit var intervalSpinner: Spinner
    private lateinit var desktopCheck: CheckBox
    private lateinit var pickInfo: TextView

    private val intervals = intArrayOf(15, 30, 60, 180, 360, 720, 1440)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)

        widgetId = intent.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        setContentView(R.layout.activity_configure)
        urlEdit = findViewById(R.id.url)
        titleEdit = findViewById(R.id.title_edit)
        waitEdit = findViewById(R.id.wait)
        intervalSpinner = findViewById(R.id.interval)
        desktopCheck = findViewById(R.id.desktop)
        pickInfo = findViewById(R.id.pick_info)

        val labels = resources.getStringArray(R.array.interval_labels)
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, labels)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        intervalSpinner.adapter = adapter
        intervalSpinner.setSelection(2) // ساعة

        waitEdit.setText("3")
        pickInfo.setText(R.string.cfg_not_picked)

        // إعادة ضبط ودجت موجود
        Store.load(this, widgetId)?.let { c ->
            urlEdit.setText(c.url)
            titleEdit.setText(c.title)
            waitEdit.setText(c.waitSec.toString())
            desktopCheck.isChecked = c.desktop
            val idx = intervals.indexOf(c.intervalMin)
            if (idx >= 0) intervalSpinner.setSelection(idx)
            sel = Selection(c.url, c.viewW, c.viewH, c.scrollX, c.scrollY, c.left, c.top, c.right, c.bottom)
            pickInfo.text = getString(R.string.cfg_picked, c.right - c.left, c.bottom - c.top)
        }

        findViewById<Button>(R.id.btn_pick).setOnClickListener { pick() }
        findViewById<Button>(R.id.btn_save).setOnClickListener { save() }
    }

    private fun pick() {
        val url = normalizeUrl(urlEdit.text.toString())
        if (url.isEmpty()) {
            Toast.makeText(this, R.string.cfg_need_url, Toast.LENGTH_SHORT).show()
            return
        }
        urlEdit.setText(url)
        val i = Intent(this, PickerActivity::class.java)
            .putExtra("url", url)
            .putExtra("desktop", desktopCheck.isChecked)
            .putExtra("id", widgetId)
        @Suppress("DEPRECATION")
        startActivityForResult(i, REQ_PICK)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_PICK || resultCode != RESULT_OK || data == null) return
        val s = Selection(
            url = data.getStringExtra("url") ?: normalizeUrl(urlEdit.text.toString()),
            viewW = data.getIntExtra("viewW", 0),
            viewH = data.getIntExtra("viewH", 0),
            sx = data.getFloatExtra("sx", 0f),
            sy = data.getFloatExtra("sy", 0f),
            l = data.getIntExtra("l", 0),
            t = data.getIntExtra("t", 0),
            r = data.getIntExtra("r", 0),
            b = data.getIntExtra("b", 0)
        )
        sel = s
        urlEdit.setText(s.url)
        pickInfo.text = getString(R.string.cfg_picked, s.r - s.l, s.b - s.t)
    }

    private fun save() {
        val s = sel
        if (s == null) {
            Toast.makeText(this, R.string.cfg_need_area, Toast.LENGTH_SHORT).show()
            return
        }
        val url = normalizeUrl(urlEdit.text.toString())
        if (url != s.url) {
            Toast.makeText(this, R.string.cfg_url_changed, Toast.LENGTH_LONG).show()
            return
        }

        val cfg = ClipConfig(
            url = url,
            title = titleEdit.text.toString().trim(),
            viewW = s.viewW,
            viewH = s.viewH,
            scrollX = s.sx,
            scrollY = s.sy,
            left = s.l,
            top = s.t,
            right = s.r,
            bottom = s.b,
            intervalMin = intervals[intervalSpinner.selectedItemPosition],
            desktop = desktopCheck.isChecked,
            waitSec = (waitEdit.text.toString().toIntOrNull() ?: 3).coerceIn(0, 30)
        )
        Store.save(this, widgetId, cfg)

        val pick = Store.pickFile(this, widgetId)
        if (pick.exists()) {
            pick.copyTo(Store.imageFile(this, widgetId), overwrite = true)
            pick.delete()
            Store.markOk(this, widgetId)
        }

        Scheduler.ensurePeriodic(this, widgetId, force = true)
        ClipWidgetProvider.refresh(this, widgetId)
        if (!Store.imageFile(this, widgetId).exists()) {
            Scheduler.refreshNow(this, widgetId)
        }

        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }

    companion object {
        private const val REQ_PICK = 1
    }
}
