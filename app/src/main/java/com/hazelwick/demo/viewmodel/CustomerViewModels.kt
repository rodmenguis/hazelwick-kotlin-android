package com.hazelwick.demo.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hazelwick.demo.data.Repository
import com.hazelwick.demo.domain.Rules
import com.hazelwick.demo.model.ActivityItem
import com.hazelwick.demo.model.Balance
import com.hazelwick.demo.model.Code
import com.hazelwick.demo.model.Settings
import com.hazelwick.demo.model.Special
import com.hazelwick.demo.model.SpecialDetail
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the bottom sheet shows: a one-time code and its label. */
data class CodeSheet(val code: Code, val label: String)

data class CardUiState(
    val loading: Boolean = true,
    val firstName: String = "",
    val settings: Settings = Settings(),
    val balance: Balance = Balance(0, 0, 0),
    val specials: List<Special> = emptyList(),
    val claimedCodes: Map<String, Code> = emptyMap(),
    val activity: List<ActivityItem> = emptyList(),
    val sheet: CodeSheet? = null,
    val notice: Notice? = null,
    val now: Instant = Instant.now(),
) {
    val filled: Int get() = Rules.filledSlots(balance.currentStamps, settings.stampsPerCard)
    val rewardReady: Boolean get() = filled >= settings.stampsPerCard
}

class CardViewModel(
    private val repo: Repository,
    private val clock: () -> Instant = { Instant.now() },
) : ViewModel() {
    private val _state = MutableStateFlow(CardUiState())
    val state: StateFlow<CardUiState> = _state.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val result = attempt {
            val settings = repo.settings()
            val me = repo.me()
            val balance = repo.balance()
            val specials = repo.activeSpecials()
            val codes = repo.codes()
            val activity = repo.activity(5)
            CardUiState(
                loading = false,
                firstName = me.firstName,
                settings = settings,
                balance = balance,
                specials = specials,
                claimedCodes = codes.filter { it.kind == "special" && it.specialId != null }.associateBy { it.specialId!! },
                activity = activity,
                now = clock(),
            )
        }
        result
            .onSuccess { fresh -> _state.update { fresh.copy(sheet = it.sheet) } }
            .onFailure { e -> _state.update { it.copy(loading = false, notice = Notice(e.friendly())) } }
    }

    fun claim(special: Special) {
        viewModelScope.launch {
            attempt { repo.claimSpecial(special.id) }
                .onSuccess { code ->
                    _state.update { it.copy(sheet = CodeSheet(code, special.title), notice = null) }
                    load()
                }
                .onFailure { e -> _state.update { it.copy(notice = Notice(e.friendly())) } }
        }
    }

    fun viewCode(special: Special) {
        val code = _state.value.claimedCodes[special.id] ?: return
        _state.update { it.copy(sheet = CodeSheet(code, special.title)) }
    }

    fun dismissSheet() = _state.update { it.copy(sheet = null) }
    fun dismissNotice() = _state.update { it.copy(notice = null) }
}

data class RewardsUiState(
    val loading: Boolean = true,
    val settings: Settings = Settings(),
    val balance: Balance = Balance(0, 0, 0),
    val codes: List<Code> = emptyList(),
    val labels: Map<String, String> = emptyMap(),
    val history: List<ActivityItem> = emptyList(),
    val birthdayAvailable: Boolean = false,
    val sheet: CodeSheet? = null,
    val notice: Notice? = null,
    val now: Instant = Instant.now(),
) {
    val canRedeem: Boolean get() = balance.rewardsAvailable > 0
    val moreStamps: Int get() = Rules.toNextTreat(balance.currentStamps, settings.stampsPerCard)
    val lockedHint: String get() = "$moreStamps more ${if (moreStamps == 1) "stamp" else "stamps"} to unlock your treat."
}

class RewardsViewModel(
    private val repo: Repository,
    private val clock: () -> Instant = { Instant.now() },
) : ViewModel() {
    private val _state = MutableStateFlow(RewardsUiState())
    val state: StateFlow<RewardsUiState> = _state.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        attempt {
            val settings = repo.settings()
            val codes = repo.codes()
            val specials = repo.activeSpecials()
            val labels = codes.associate { c ->
                c.id to when (c.kind) {
                    "reward" -> settings.rewardName
                    "birthday" -> "Birthday treat"
                    else -> specials.firstOrNull { it.id == c.specialId }?.title
                        ?: runCatching { repo.special(c.specialId.orEmpty()).special.title }.getOrDefault("Special")
                }
            }
            RewardsUiState(
                loading = false,
                settings = settings,
                balance = repo.balance(),
                codes = codes,
                labels = labels,
                history = repo.activity(100),
                birthdayAvailable = repo.birthdayAvailable(),
                now = clock(),
            )
        }
            .onSuccess { fresh -> _state.update { fresh.copy(sheet = it.sheet, notice = it.notice) } }
            .onFailure { e -> _state.update { it.copy(loading = false, notice = Notice(e.friendly())) } }
    }

    fun redeem() {
        viewModelScope.launch {
            attempt { repo.redeemReward() }
                .onSuccess { code ->
                    _state.update { it.copy(sheet = CodeSheet(code, it.settings.rewardName), notice = null) }
                    load()
                }
                .onFailure { e -> _state.update { it.copy(notice = Notice(e.friendly())) } }
        }
    }

    fun claimBirthday() {
        viewModelScope.launch {
            attempt { repo.claimBirthday() }
                .onSuccess { code ->
                    _state.update { it.copy(sheet = CodeSheet(code, "Birthday treat"), notice = null) }
                    load()
                }
                .onFailure { e -> _state.update { it.copy(notice = Notice(e.friendly())) } }
        }
    }

    fun showCode(code: Code) {
        val label = _state.value.labels[code.id] ?: "Code"
        _state.update { it.copy(sheet = CodeSheet(code, label)) }
    }

    fun dismissSheet() = _state.update { it.copy(sheet = null) }
    fun dismissNotice() = _state.update { it.copy(notice = null) }
}

data class SpecialUiState(
    val loading: Boolean = true,
    val detail: SpecialDetail? = null,
    val claimedCode: Code? = null,
    val sheet: CodeSheet? = null,
    val notice: Notice? = null,
    val signedIn: Boolean = false,
)

class SpecialViewModel(
    private val repo: Repository,
    private val specialId: String,
    signedInAsCustomer: Boolean,
) : ViewModel() {
    private val _state = MutableStateFlow(SpecialUiState(signedIn = signedInAsCustomer))
    val state: StateFlow<SpecialUiState> = _state.asStateFlow()

    init { load() }

    fun load() {
        viewModelScope.launch {
            attempt {
                val detail = repo.special(specialId)
                val code = if (_state.value.signedIn) {
                    repo.codes().firstOrNull { it.kind == "special" && it.specialId == specialId }
                } else null
                detail to code
            }
                .onSuccess { (d, c) -> _state.update { it.copy(loading = false, detail = d, claimedCode = c) } }
                .onFailure { e -> _state.update { it.copy(loading = false, notice = Notice(e.friendly())) } }
        }
    }

    fun claim() {
        val title = _state.value.detail?.special?.title ?: return
        viewModelScope.launch {
            attempt { repo.claimSpecial(specialId) }
                .onSuccess { code ->
                    _state.update { it.copy(claimedCode = code, sheet = CodeSheet(code, title), notice = null) }
                }
                .onFailure { e -> _state.update { it.copy(notice = Notice(e.friendly())) } }
        }
    }

    fun viewCode() {
        val s = _state.value
        val code = s.claimedCode ?: return
        _state.update { it.copy(sheet = CodeSheet(code, s.detail?.special?.title ?: "Special")) }
    }

    fun dismissSheet() = _state.update { it.copy(sheet = null) }
}
