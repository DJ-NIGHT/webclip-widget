package com.webclip.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.View
import android.widget.RemoteViews

class ClipWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id)
            Scheduler.ensurePeriodic(context, id)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            Scheduler.cancel(context, id)
            Store.delete(context, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
            if (id != -1) {
                Scheduler.refreshNow(context, id)
            }
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.webclip.widget.REFRESH"

        fun refresh(context: Context, id: Int) {
            updateWidget(context, AppWidgetManager.getInstance(context), id)
        }

        fun updateWidget(context: Context, mgr: AppWidgetManager, id: Int) {
            val rv = RemoteViews(context.packageName, R.layout.widget_clip)
            val cfg = Store.load(context, id)

            if (cfg == null) {
                rv.setViewVisibility(R.id.placeholder, View.VISIBLE)
                rv.setTextViewText(R.id.placeholder, context.getString(R.string.not_configured))
                rv.setTextViewText(R.id.status, "")
                mgr.updateAppWidget(id, rv)
                return
            }

            val file = Store.imageFile(context, id)
            val bmp = if (file.exists()) BitmapFactory.decodeFile(file.path) else null
            if (bmp != null) {
                rv.setImageViewBitmap(R.id.image, bmp)
                rv.setViewVisibility(R.id.placeholder, View.GONE)
            } else {
                rv.setViewVisibility(R.id.placeholder, View.VISIBLE)
                rv.setTextViewText(R.id.placeholder, context.getString(R.string.loading))
            }
            rv.setTextViewText(R.id.status, Store.statusText(context, id, cfg))

            val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

            val open = Intent(Intent.ACTION_VIEW, Uri.parse(cfg.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            rv.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(context, id * 2, open, flags))

            val refreshIntent = Intent(context, ClipWidgetProvider::class.java)
                .setAction(ACTION_REFRESH)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            rv.setOnClickPendingIntent(
                R.id.refresh,
                PendingIntent.getBroadcast(context, id * 2 + 1, refreshIntent, flags)
            )

            mgr.updateAppWidget(id, rv)
        }
    }
}
