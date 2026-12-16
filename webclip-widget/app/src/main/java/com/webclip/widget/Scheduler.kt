package com.webclip.widget

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.os.PersistableBundle

/** جدولة التحديث الدوري (JobScheduler) بدون أي مكتبات خارجية. */
object Scheduler {
    const val EXTRA_ID = "id"
    private const val ONE_SHOT_OFFSET = 1_000_000

    private fun js(c: Context): JobScheduler = c.getSystemService(JobScheduler::class.java)

    private fun component(c: Context) = ComponentName(c, RefreshJobService::class.java)

    private fun extras(id: Int) = PersistableBundle().apply { putInt(EXTRA_ID, id) }

    fun ensurePeriodic(c: Context, id: Int, force: Boolean = false) {
        val cfg = Store.load(c, id) ?: return
        val s = js(c)
        if (!force && s.getPendingJob(id) != null) return
        val minutes = cfg.intervalMin.coerceAtLeast(15)
        val info = JobInfo.Builder(id, component(c))
            .setPeriodic(minutes * 60_000L)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPersisted(true)
            .setExtras(extras(id))
            .build()
        s.schedule(info)
    }

    fun refreshNow(c: Context, id: Int) {
        val info = JobInfo.Builder(ONE_SHOT_OFFSET + id, component(c))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setOverrideDeadline(0L)
            .setExtras(extras(id))
            .build()
        js(c).schedule(info)
    }

    fun cancel(c: Context, id: Int) {
        val s = js(c)
        s.cancel(id)
        s.cancel(ONE_SHOT_OFFSET + id)
    }
}
