package com.bhupendra.hamroloksewa

import android.app.Application
import androidx.room.Room
import com.bhupendra.hamroloksewa.data.AppDatabase
import com.bhupendra.hamroloksewa.data.ContentRepository
import com.bhupendra.hamroloksewa.data.PreferencesStore
import com.bhupendra.hamroloksewa.data.createApi
import com.bhupendra.hamroloksewa.data.seedIfEmpty
import com.bhupendra.hamroloksewa.data.schedulePeriodicSync

class StudyApp : Application() {
    lateinit var database: AppDatabase
    lateinit var repository: ContentRepository
    lateinit var preferences: PreferencesStore
    override fun onCreate() {
        super.onCreate()
        database = Room.databaseBuilder(this, AppDatabase::class.java, "hamro-loksewa.db").build()
        preferences = PreferencesStore(this)
        repository = ContentRepository(database, createApi())
        database.seedIfEmpty()
        schedulePeriodicSync(this)
    }
}
