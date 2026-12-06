package com.hazelwick.demo.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hazelwick.demo.data.Repository
import com.hazelwick.demo.domain.AppError
import com.hazelwick.demo.model.LookupResult
import com.hazelwick.demo.model.OwnerNumbers
import com.hazelwick.demo.model.RedeemResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PendingConfirm { Credit, Undo }

data class TillUiState(
    val query: String = "",
    val loading: Boolean = false,
    val member: LookupResult.MemberHit? = null,
    val codeHit: LookupResult.CodeHit? = null,
    val redeemed: RedeemResult? = null,
    val qty: Int = 1,
    val notice: Notice? = null,
    val confirm: PendingConfirm? = null,
) {
    val creditLabel: String get() = if (qty > 1) "Credit $qty stamps" else "Credit stamp"
}

class TillViewModel(private val repo: Repository) : ViewModel() {
    private val _state = MutableStateFlow(TillUiState())
    val state: StateFlow<TillUiState> = _state.asStateFlow()

    fun onQuery(text: String) = _state.update { it.copy(query = text) }

    fun lookup() {
        val q = _state.value.query
        if (q.isBlank()) {
            _state.update { it.copy(notice = Notice(AppError("NOT_FOUND").message ?: "")) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, notice = null, member = null, codeHit = null, redeemed = null, qty = 1) }
            attempt { repo.lookup(q) }
                .onSuccess { r ->
                    _state.update {
                        when (r) {
                            is LookupResult.MemberHit -> it.copy(loading = false, member = r)
                            is LookupResult.CodeHit -> it.copy(loading = false, codeHit = r)
                        }
                    }
                }
                .onFailure { e -> _state.update { it.copy(loading = false, notice = Notice(e.friendly())) } }
        }
    }

    fun setQty(qty: Int) = _state.update {
        val max = it.member?.maxStampsPerOrder ?: 1
        it.copy(qty = qty.coerceIn(1, max))
    }

    /** First attempt has no confirm code; on CONFIRM_REQUIRED the screen asks for one and retries. */
    fun credit(confirmCode: String? = null) {
        val m = _state.value.member ?: return
        val qty = _state.value.qty
        viewModelScope.launch {
            _state.update { it.copy(loading = true, notice = null) }
            attempt { repo.creditStamps(m.member.memberCode, qty, confirmCode) }
                .onSuccess { r ->
                    _state.update {
                        it.copy(
                            loading = false,
                            confirm = null,
                            qty = 1,
                            member = m.copy(balance = r.balance, toNextTreat = (m.stampsPerCard - r.balance.currentStamps).coerceAtLeast(0)),
                            notice = Notice(
                                if (qty == 1) "Stamp added for ${r.member.fullName}." else "$qty stamps added for ${r.member.fullName}.",
                                isError = false,
                            ),
                        )
                    }
                }
                .onFailure { e -> handleGuarded(e, PendingConfirm.Credit) }
        }
    }

    fun undo(confirmCode: String? = null) {
        val m = _state.value.member ?: return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, notice = null) }
            attempt { repo.undoStamp(m.member.memberCode, confirmCode) }
                .onSuccess { r ->
                    _state.update {
                        it.copy(
                            loading = false,
                            confirm = null,
                            member = m.copy(balance = r.balance, toNextTreat = (m.stampsPerCard - r.balance.currentStamps).coerceAtLeast(0)),
                            notice = Notice("Last stamp removed for ${m.member.fullName}.", isError = false),
                        )
                    }
                }
                .onFailure { e -> handleGuarded(e, PendingConfirm.Undo) }
        }
    }

    private fun handleGuarded(e: Throwable, which: PendingConfirm) {
        if (e.token() == "CONFIRM_REQUIRED") {
            _state.update { it.copy(loading = false, confirm = which, notice = null) }
        } else {
            _state.update { it.copy(loading = false, confirm = null, notice = Notice(e.friendly())) }
        }
    }

    fun submitConfirm(text: String) {
        val which = _state.value.confirm ?: return
        if (text.isBlank()) return
        if (which == PendingConfirm.Credit) credit(text) else undo(text)
    }

    fun dismissConfirm() = _state.update { it.copy(confirm = null) }

    fun markRedeemed() {
        val hit = _state.value.codeHit ?: return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, notice = null) }
            attempt { repo.redeemCode(hit.code.code) }
                .onSuccess { r -> _state.update { it.copy(loading = false, redeemed = r, codeHit = null) } }
                .onFailure { e -> _state.update { it.copy(loading = false, notice = Notice(e.friendly())) } }
        }
    }

    /** Back to "Next customer, please". */
    fun reset() { _state.value = TillUiState() }
}

data class OwnerUiState(
    val loading: Boolean = true,
    val numbers: OwnerNumbers? = null,
    val notice: Notice? = null,
)

class OwnerViewModel(private val repo: Repository) : ViewModel() {
    private val _state = MutableStateFlow(OwnerUiState())
    val state: StateFlow<OwnerUiState> = _state.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            attempt { repo.ownerNumbers() }
                .onSuccess { n -> _state.update { OwnerUiState(false, n) } }
                .onFailure { e -> _state.update { it.copy(loading = false, notice = Notice(e.friendly())) } }
        }
    }
}
