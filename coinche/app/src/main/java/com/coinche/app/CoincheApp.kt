package com.coinche.app

import android.app.Application
import com.coinche.app.di.appModule
import com.coinche.app.di.onlineModule
import com.coinche.app.di.dataModule
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin

class CoincheApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidLogger()
            androidContext(this@CoincheApp)
            modules(dataModule, appModule, onlineModule)
        }
    }
}
