package com.webclip.widget

import android.app.job.JobParameters
import android.app.job.JobService

/** يعمل على الخيط الرئيسي، وهو المطلوب لإنشاء WebView. */
class RefreshJobService : JobService() {

    private val renderers = HashMap<Int, ClipRenderer>()

    override fun onStartJob(params: JobParameters): Boolean {
        val id = params.extras.getInt(Scheduler.EXTRA_ID, -1)
        val cfg = if (id != -1) Store.load(this, id) else null
        if (cfg == null) return false

        val renderer = ClipRenderer(applicationContext)
        renderers[params.jobId] = renderer
        renderer.render(cfg) { bmp, err ->
            renderers.remove(params.jobId)
            if (bmp != null) {
                try {
                    Store.writeBitmap(Store.imageFile(this, id), bmp)
                    Store.markOk(this, id)
                } catch (e: Exception) {
                    Store.markError(this, id, e.message ?: "save failed")
                }
            } else {
                Store.markError(this, id, err ?: "error")
            }
            ClipWidgetProvider.refresh(this, id)
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        renderers.remove(params.jobId)?.cancel()
        return true
    }
}
