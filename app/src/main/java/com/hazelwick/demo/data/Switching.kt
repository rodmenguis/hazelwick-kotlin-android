package com.hazelwick.demo.data

import com.hazelwick.demo.model.Role
import com.hazelwick.demo.model.Session

/** Picks LocalRepository or RemoteRepository per call, from the "Use server" setting (default off). */
class SwitchingRepository(
    private val local: Repository,
    private val remote: Repository,
    private val useServer: () -> Boolean,
) : Repository {
    private val r: Repository get() = if (useServer()) remote else local

    override suspend fun settings() = r.settings()
    override suspend fun demoMembers() = r.demoMembers()
    override suspend fun activeSpecials() = r.activeSpecials()
    override suspend fun special(id: String) = r.special(id)
    override suspend fun signIn(role: Role, memberId: String?) = r.signIn(role, memberId)
    override fun restore(session: Session?) {
        local.restore(session)
        remote.restore(session)
    }
    override suspend fun me() = r.me()
    override suspend fun balance() = r.balance()
    override suspend fun activity(limit: Int) = r.activity(limit)
    override suspend fun codes() = r.codes()
    override suspend fun claimedSpecialIds() = r.claimedSpecialIds()
    override suspend fun birthdayAvailable() = r.birthdayAvailable()
    override suspend fun redeemReward() = r.redeemReward()
    override suspend fun claimBirthday() = r.claimBirthday()
    override suspend fun claimSpecial(id: String) = r.claimSpecial(id)
    override suspend fun lookup(code: String) = r.lookup(code)
    override suspend fun creditStamps(memberCode: String, qty: Int, confirmCode: String?) =
        r.creditStamps(memberCode, qty, confirmCode)
    override suspend fun undoStamp(memberCode: String, confirmCode: String?) = r.undoStamp(memberCode, confirmCode)
    override suspend fun redeemCode(code: String) = r.redeemCode(code)
    override suspend fun ownerNumbers() = r.ownerNumbers()
    override suspend fun resetDemo() = r.resetDemo()
}
