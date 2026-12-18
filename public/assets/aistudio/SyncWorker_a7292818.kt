package com.bhupendra.hamroloksewa.data

import android.content.Context
import androidx.work.*
import java.util.concurrent.TimeUnit

class ContentSyncWorker(ctx: Context, params: WorkerParameters): CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        return try {
            val db = androidx.room.Room.databaseBuilder(applicationContext, AppDatabase::class.java, "hamro-loksewa.db").build()
            val count = ContentRepository(db, createApi()).sync().getOrThrow()
            db.close()
            if (count >= 0) Result.success() else Result.retry()
        } catch (_: Exception) { Result.retry() }
    }
}
fun schedulePeriodicSync(context: Context) {
    val request = PeriodicWorkRequestBuilder<ContentSyncWorker>(6, TimeUnit.HOURS)
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
    WorkManager.getInstance(context).enqueueUniquePeriodicWork("content_sync", ExistingPeriodicWorkPolicy.KEEP, request)
}
