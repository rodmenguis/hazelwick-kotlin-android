package com.hazelwick.demo.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hazelwick.demo.data.Prefs
import com.hazelwick.demo.data.PrefsStore
import com.hazelwick.demo.data.Repository
import com.hazelwick.demo.model.MemberRef
import com.hazelwick.demo.model.Role
import com.hazelwick.demo.model.Session
import com.hazelwick.demo.model.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AppUiState(
    val ready: Boolean = false,
    val session: Session? = null,
    val useServer: Boolean = false,
    val baseUrl: String = "",
    val headline: String = Settings().welcomeHeadline,
    val message: String? = null,
    /** Bumped after a demo reset so screens reload. */
    val dataVersion: Int = 0,
)

/** Session, demo settings and "reset demo". Shared by every screen through the activity. */
class AppViewModel(
    private val repo: Repository,
    private val prefsStore: PrefsStore,
) : ViewModel() {
    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val first = prefsStore.prefs.first { it.loaded }
            repo.restore(first.session)
            _state.update { it.copy(ready = true) }
            prefsStore.prefs.collect { p -> _state.update { it.fromPrefs(p) } }
        }
        refreshHeadline()
    }

    private fun AppUiState.fromPrefs(p: Prefs) = copy(session = p.session, useServer = p.useServer, baseUrl = p.baseUrl)

    private fun refreshHeadline() {
        viewModelScope.launch {
            attempt { repo.settings() }.onSuccess { s -> _state.update { it.copy(headline = s.welcomeHeadline) } }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repo.restore(null)
            prefsStore.saveSession(null)
        }
    }

    fun setUseServer(on: Boolean) {
        viewModelScope.launch {
            repo.restore(null)
            prefsStore.saveSession(null)
            prefsStore.setUseServer(on)
            _state.update { it.copy(message = if (on) "Server mode is on. Sign in again." else "Offline mode is on.") }
            refreshHeadline()
        }
    }

    fun setBaseUrl(url: String) {
        viewModelScope.launch { prefsStore.setBaseUrl(url.trim()) }
    }

    fun resetDemo() {
        viewModelScope.launch {
            attempt { repo.resetDemo() }
                .onSuccess {
                    _state.update { it.copy(message = "Demo data restored.", dataVersion = it.dataVersion + 1) }
                    refreshHeadline()
                }
                .onFailure { e -> _state.update { it.copy(message = e.friendly()) } }
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }
}

data class SignInUiState(
    val members: List<MemberRef> = emptyList(),
    val customerExpanded: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
    val done: Session? = null,
)

class SignInViewModel(
    private val repo: Repository,
    private val prefsStore: PrefsStore,
) : ViewModel() {
    private val _state = MutableStateFlow(SignInUiState())
    val state: StateFlow<SignInUiState> = _state.asStateFlow()

    init { loadMembers() }

    fun loadMembers() {
        viewModelScope.launch {
            attempt { repo.demoMembers() }
                .onSuccess { m -> _state.update { it.copy(members = m, error = null) } }
                .onFailure { e -> _state.update { it.copy(error = e.friendly()) } }
        }
    }

    fun toggleCustomer() = _state.update { it.copy(customerExpanded = !it.customerExpanded) }

    fun continueAs(role: Role, memberId: String? = null) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            attempt { repo.signIn(role, memberId) }
                .onSuccess { s ->
                    prefsStore.saveSession(s)
                    _state.update { it.copy(loading = false, done = s) }
                }
                .onFailure { e -> _state.update { it.copy(loading = false, error = e.friendly()) } }
        }
    }

    fun consumeDone() = _state.update { it.copy(done = null) }
}
