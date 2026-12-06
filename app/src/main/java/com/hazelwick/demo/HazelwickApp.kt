package com.hazelwick.demo

import android.app.Application
import com.hazelwick.demo.data.DataStorePersistence
import com.hazelwick.demo.data.DataStorePrefsStore
import com.hazelwick.demo.data.LocalRepository
import com.hazelwick.demo.data.PrefsStore
import com.hazelwick.demo.data.RemoteRepository
import com.hazelwick.demo.data.Repository
import com.hazelwick.demo.data.SwitchingRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Hand-rolled dependency container: screens only ever see the [Repository] interface. */
class AppContainer(app: Application) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val prefs: PrefsStore = DataStorePrefsStore(app, scope)

    private val local = LocalRepository(
        seedJson = { app.assets.open("seed.json").bufferedReader().use { it.readText() } },
        persistence = DataStorePersistence(app),
    )
    private val remote = RemoteRepository(baseUrl = { prefs.prefs.value.baseUrl })

    /** Offline unless the "Use server" setting is on (default off). */
    val repository: Repository = SwitchingRepository(local, remote) { prefs.prefs.value.useServer }
}

class HazelwickApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
