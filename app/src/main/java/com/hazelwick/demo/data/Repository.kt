package com.hazelwick.demo.data

import com.hazelwick.demo.model.ActivityItem
import com.hazelwick.demo.model.Balance
import com.hazelwick.demo.model.Code
import com.hazelwick.demo.model.CreditResult
import com.hazelwick.demo.model.LookupResult
import com.hazelwick.demo.model.Member
import com.hazelwick.demo.model.MemberRef
import com.hazelwick.demo.model.OwnerNumbers
import com.hazelwick.demo.model.RedeemResult
import com.hazelwick.demo.model.Role
import com.hazelwick.demo.model.Session
import com.hazelwick.demo.model.Settings
import com.hazelwick.demo.model.Special
import com.hazelwick.demo.model.SpecialDetail
import com.hazelwick.demo.model.UndoResult
import kotlinx.serialization.json.Json

/**
 * The only data surface the screens know about. Every method throws
 * [com.hazelwick.demo.domain.AppError] with a SPEC 4.8 token on failure.
 */
interface Repository {
    // public
    suspend fun settings(): Settings
    suspend fun demoMembers(): List<MemberRef>
    suspend fun activeSpecials(): List<Special>
    suspend fun special(id: String): SpecialDetail

    // session
    suspend fun signIn(role: Role, memberId: String? = null): Session
    fun restore(session: Session?)

    // customer
    suspend fun me(): Member
    suspend fun balance(): Balance
    suspend fun activity(limit: Int = 5): List<ActivityItem>
    suspend fun codes(): List<Code>
    suspend fun claimedSpecialIds(): Set<String>
    suspend fun birthdayAvailable(): Boolean
    suspend fun redeemReward(): Code
    suspend fun claimBirthday(): Code
    suspend fun claimSpecial(id: String): Code

    // staff
    suspend fun lookup(code: String): LookupResult
    suspend fun creditStamps(memberCode: String, qty: Int, confirmCode: String? = null): CreditResult
    suspend fun undoStamp(memberCode: String, confirmCode: String?): UndoResult
    suspend fun redeemCode(code: String): RedeemResult

    // owner
    suspend fun ownerNumbers(): OwnerNumbers

    // demo
    suspend fun resetDemo()
}

val AppJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = false
}
