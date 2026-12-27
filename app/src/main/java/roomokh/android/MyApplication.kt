package roomokh.android

import android.app.Application
import roomokh.android.di.AppContainer

class MyApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
