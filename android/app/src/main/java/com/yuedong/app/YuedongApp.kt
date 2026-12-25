package com.yuedong.app

import android.app.Application
import com.yuedong.app.data.Repository
import com.yuedong.app.workout.ReminderScheduler

class YuedongApp : Application() {
    lateinit var repo: Repository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        repo = Repository(this)
        ReminderScheduler.reschedule(this)
    }

    companion object {
        lateinit var instance: YuedongApp
            private set
    }
}
