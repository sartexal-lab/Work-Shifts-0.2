package com.shiftsapp

import android.app.Application
import com.shiftsapp.data.Graph

class ShiftsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Graph.init(this)
    }
}
