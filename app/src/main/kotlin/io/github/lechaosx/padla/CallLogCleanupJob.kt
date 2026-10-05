package io.github.lechaosx.padla

import android.Manifest.permission.WRITE_CALL_LOG
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.PersistableBundle
import android.provider.CallLog

/**
 * Deletes the call-log entries of calls Padla rejected.
 *
 * Telecom logs every call that a non-carrier screening app blocks, ignoring its request to skip
 * the log, and writes the entry only after screening completes. The job therefore runs on the next
 * call-log change.
 */
class CallLogCleanupJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        if (checkSelfPermission(WRITE_CALL_LOG) != PERMISSION_GRANTED) return false
        contentResolver.delete(
            CallLog.Calls.CONTENT_URI,
            "${CallLog.Calls.CALL_SCREENING_COMPONENT_NAME} = ? AND ${CallLog.Calls.TYPE} = ?",
            arrayOf(ComponentName(this, ScreeningService::class.java).flattenToString(), CallLog.Calls.BLOCKED_TYPE.toString()),
        )
        val attempt = params.extras.getInt(ATTEMPT)
        if (attempt < MAX_ATTEMPTS) schedule(this, attempt + 1)
        return false
    }

    override fun onStopJob(params: JobParameters) = false

    companion object {
        private const val JOB_ID = 1
        private const val ATTEMPT = "attempt"

        // Other call-log changes can trigger the job before Telecom writes the rejected call, and the
        // entry of a rejected call that overlapped another can arrive after the job ran.
        private const val MAX_ATTEMPTS = 5

        fun schedule(context: Context, attempt: Int = 0) {
            val job = JobInfo.Builder(JOB_ID, ComponentName(context, CallLogCleanupJob::class.java))
                .addTriggerContentUri(
                    JobInfo.TriggerContentUri(CallLog.Calls.CONTENT_URI, JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS),
                )
                .setTriggerContentUpdateDelay(500)
                .setTriggerContentMaxDelay(2_000)
                .setExtras(PersistableBundle().apply { putInt(ATTEMPT, attempt) })
                .build()
            context.getSystemService(JobScheduler::class.java).schedule(job)
        }
    }
}
