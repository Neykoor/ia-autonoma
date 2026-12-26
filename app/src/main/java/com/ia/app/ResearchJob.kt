package com.ia.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent

class ResearchJob : JobService() {

    override fun onStartJob(params: JobParameters): Boolean {
        Settings(this).topics.forEach { announce(it) }
        return false
    }

    override fun onStopJob(params: JobParameters) = true

    private fun announce(topic: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("research", "Investigación", NotificationManager.IMPORTANCE_LOW)
        )
        val open = Intent(this, MainActivity::class.java)
            .putExtra("topic", topic)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(
            this, topic.hashCode(), open,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = Notification.Builder(this, "research")
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .setContentTitle("Toca para investigar")
            .setContentText(topic)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        manager.notify(topic.hashCode(), notification)
    }

    companion object {
        fun schedule(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            if (Settings(context).topics.isEmpty()) {
                scheduler.cancel(1)
                return
            }
            if (scheduler.getPendingJob(1) != null) return
            val job = JobInfo.Builder(1, ComponentName(context, ResearchJob::class.java))
                .setRequiresBatteryNotLow(true)
                .setPeriodic(12 * 60 * 60 * 1000L)
                .setPersisted(true)
                .build()
            scheduler.schedule(job)
        }
    }
}
