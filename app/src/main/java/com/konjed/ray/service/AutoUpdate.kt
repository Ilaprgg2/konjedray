package com.konjed.ray.service

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.konjed.ray.data.Repository
import com.konjed.ray.data.Subscription
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex

/**
 * Updates subscriptions by itself every few hours (Settings.autoUpdateHours).
 * Android's JobScheduler does it in the background, also after a restart. Some phones hold
 * background work back, so anything that's due is also updated when the app is opened.
 */
object AutoUpdate {
    private const val JOB = 41
    private const val HOUR = 3_600_000L
    /** 0 = off */
    val choices = listOf(0, 1, 6, 12, 24)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val busy = Mutex()

    /** How often the job looks: three times per interval, so an update is never late by much. */
    internal fun checkEvery(hours: Int): Long = hours * HOUR / 3

    internal fun due(subs: List<Subscription>, hours: Int, now: Long): List<Subscription> =
        if (hours <= 0) emptyList()
        // half a check early is fine; a time in the future means the clock was changed
        else subs.filter { it.updatedAt > now || now - it.updatedAt >= hours * HOUR - checkEvery(hours) / 2 }

    /** Makes Android's schedule match the setting. */
    fun schedule(ctx: Context) {
        runCatching {
            val js = ctx.getSystemService(JobScheduler::class.java)
            val hours = Repository.settings.autoUpdateHours
            if (hours <= 0) { js.cancel(JOB); return }
            val every = checkEvery(hours)
            if (js.getPendingJob(JOB)?.intervalMillis == every) return // keep its rhythm
            js.schedule(JobInfo.Builder(JOB, ComponentName(ctx, SubscriptionJob::class.java))
                .setPeriodic(every).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build())
        }
    }

    fun set(ctx: Context, hours: Int) {
        Repository.updateSettings { it.copy(autoUpdateHours = hours) }
        schedule(ctx)
        runDue()
    }

    /** Updates everything that's due, quietly. A failed one is simply tried again next time. */
    fun runDue(done: () -> Unit = {}): Job = scope.launch {
        try {
            if (busy.tryLock()) try {
                due(Repository.store.value.subs, Repository.settings.autoUpdateHours, System.currentTimeMillis())
                    .forEach { Repository.refreshSubscription(it) }
                Repository.awaitSaved()
            } finally { busy.unlock() }
        } finally { done() }
    }
}

class SubscriptionJob : JobService() {
    private var job: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        job = AutoUpdate.runDue { jobFinished(params, false) }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean { job?.cancel(); return true }
}
