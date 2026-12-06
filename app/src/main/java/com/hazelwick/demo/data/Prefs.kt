package com.hazelwick.demo.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hazelwick.demo.model.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

const val DEFAULT_BASE_URL = "http://10.0.2.2:3000"

data class Prefs(
    val loaded: Boolean = false,
    val useServer: Boolean = false,
    val baseUrl: String = DEFAULT_BASE_URL,
    val session: Session? = null,
)

interface PrefsStore {
    val prefs: StateFlow<Prefs>
    suspend fun setUseServer(on: Boolean)
    suspend fun setBaseUrl(url: String)
    suspend fun saveSession(session: Session?)
}

class InMemoryPrefsStore(initial: Prefs = Prefs(loaded = true)) : PrefsStore {
    private val state = MutableStateFlow(initial)
    override val prefs: StateFlow<Prefs> = state
    override suspend fun setUseServer(on: Boolean) = state.update { it.copy(useServer = on) }
    override suspend fun setBaseUrl(url: String) = state.update { it.copy(baseUrl = url) }
    override suspend fun saveSession(session: Session?) = state.update { it.copy(session = session) }
}

private val Context.prefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "hazelwick_prefs")
private val Context.demoDataStore: DataStore<Preferences> by preferencesDataStore(name = "hazelwick_demo")

class DataStorePrefsStore(context: Context, scope: CoroutineScope) : PrefsStore {
    private val ds = context.applicationContext.prefsDataStore
    private val kUse = booleanPreferencesKey("use_server")
    private val kUrl = stringPreferencesKey("base_url")
    private val kSession = stringPreferencesKey("session")

    override val prefs: StateFlow<Prefs> = ds.data.map { p ->
        Prefs(
            loaded = true,
            useServer = p[kUse] ?: false,
            baseUrl = p[kUrl] ?: DEFAULT_BASE_URL,
            session = p[kSession]?.let { runCatching { AppJson.decodeFromString(Session.serializer(), it) }.getOrNull() },
        )
    }.stateIn(scope, SharingStarted.Eagerly, Prefs())

    override suspend fun setUseServer(on: Boolean) { ds.edit { it[kUse] = on } }
    override suspend fun setBaseUrl(url: String) { ds.edit { it[kUrl] = url } }
    override suspend fun saveSession(session: Session?) {
        ds.edit {
            if (session == null) it.remove(kSession) else it[kSession] = AppJson.encodeToString(Session.serializer(), session)
        }
    }
}

/** The offline working copy of seed.json, stored as one JSON string. */
class DataStorePersistence(context: Context) : DemoPersistence {
    private val ds = context.applicationContext.demoDataStore
    private val key = stringPreferencesKey("demo_data")
    override suspend fun load(): String? = ds.data.first()[key]
    override suspend fun save(json: String) { ds.edit { it[key] = json } }
    override suspend fun clear() { ds.edit { it.remove(key) } }
}
