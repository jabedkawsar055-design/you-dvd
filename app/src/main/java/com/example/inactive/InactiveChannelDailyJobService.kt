package com.example.inactive

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import com.example.cloud.FirestoreCloudBridge
import com.example.data.local.TuboxDatabase
import com.example.data.local.UserPreferencesDataStore
import com.example.data.repository.TuboxNotificationHelper
import com.example.data.repository.TuboxRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/**
 * Automated daily background monitoring job using native Android JobScheduler
 * (zero extra Gradle dependencies). Executes idempotent inactivity classification,
 * milestone notifications, popular-video preservation marking, and pending job retries.
 */
class InactiveChannelDailyJobService : JobService() {

    private val scope = CoroutineScope(Dispatchers.IO)
    private var runningJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        runningJob = scope.launch {
            var reschedule = false
            try {
                val db = TuboxDatabase.getInstance(applicationContext)
                val dao = db.tuboxDao()
                val policy = dao.getInactiveChannelPolicySync()
                if (policy?.autoDailyScanEnabled != false) {
                    val repo = TuboxRepository(
                        dao = dao,
                        prefs = UserPreferencesDataStore(applicationContext),
                        notifier = TuboxNotificationHelper(applicationContext),
                        firebaseBridge = FirestoreCloudBridge(applicationContext),
                        appContext = applicationContext
                    )
                    val result = repo.runAutomatedDailyInactiveChannelSweep(forceNow = true)
                    if (result.isFailure) {
                        reschedule = true
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Daily inactive channel sweep error: ${e.message}")
                reschedule = true
            } finally {
                jobFinished(params, reschedule)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        runningJob?.cancel()
        return true
    }

    companion object {
        private const val TAG = "InactiveDailyJob"
        const val DAILY_JOB_ID = 94210

        fun scheduleDailyCheck(context: Context) {
            runCatching {
                val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
                val component = ComponentName(context, InactiveChannelDailyJobService::class.java)
                val info = JobInfo.Builder(DAILY_JOB_ID, component)
                    .setPeriodic(TimeUnit.HOURS.toMillis(24))
                    .setPersisted(false)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_NONE)
                    .build()
                scheduler.schedule(info)
            }.onFailure {
                Log.w(TAG, "Unable to schedule daily inactive check: ${it.message}")
            }
        }

        fun cancelDailyCheck(context: Context) {
            runCatching {
                val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
                scheduler.cancel(DAILY_JOB_ID)
            }
        }
    }
}
