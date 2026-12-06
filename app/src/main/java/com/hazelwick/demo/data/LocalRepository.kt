package com.hazelwick.demo.data

import com.hazelwick.demo.domain.AppError
import com.hazelwick.demo.domain.Rules
import com.hazelwick.demo.model.ActivityItem
import com.hazelwick.demo.model.Balance
import com.hazelwick.demo.model.Code
import com.hazelwick.demo.model.CreditResult
import com.hazelwick.demo.model.DemoData
import com.hazelwick.demo.model.LookupResult
import com.hazelwick.demo.model.Member
import com.hazelwick.demo.model.MemberRef
import com.hazelwick.demo.model.OwnerNumbers
import com.hazelwick.demo.model.RedeemResult
import com.hazelwick.demo.model.Role
import com.hazelwick.demo.model.Seed
import com.hazelwick.demo.model.Session
import com.hazelwick.demo.model.Settings
import com.hazelwick.demo.model.Special
import com.hazelwick.demo.model.SpecialDetail
import com.hazelwick.demo.model.StampEvent
import com.hazelwick.demo.model.UndoResult
import java.time.Instant
import kotlin.random.Random
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Where the working copy of the data survives restarts. */
interface DemoPersistence {
    suspend fun load(): String?
    suspend fun save(json: String)
    suspend fun clear()
}

class InMemoryPersistence : DemoPersistence {
    private var value: String? = null
    override suspend fun load(): String? = value
    override suspend fun save(json: String) { value = json }
    override suspend fun clear() { value = null }
}

/**
 * Fully offline implementation: seed.json rebased to now on first launch, every
 * change persisted. The business rules live in [Rules]; this class applies them.
 */
class LocalRepository(
    private val seedJson: () -> String,
    private val persistence: DemoPersistence,
    private val clock: () -> Instant = { Instant.now() },
    private val random: Random = Random.Default,
) : Repository {

    private val mutex = Mutex()
    private var cache: DemoData? = null

    @Volatile private var session: Session? = null

    // ---- storage ----

    private suspend fun load(): DemoData {
        cache?.let { return it }
        val stored = persistence.load()?.let { runCatching { AppJson.decodeFromString<DemoData>(it) }.getOrNull() }
        val data = stored ?: freshSeed()
        cache = data
        if (stored == null) persistence.save(AppJson.encodeToString(DemoData.serializer(), data))
        return data
    }

    private fun freshSeed(): DemoData =
        Rules.rebase(AppJson.decodeFromString(Seed.serializer(), seedJson()), clock())

    private suspend fun <T> read(block: (DemoData, Instant) -> T): T = mutex.withLock { block(load(), clock()) }

    private suspend fun <T> write(block: (DemoData, Instant) -> Pair<DemoData, T>): T = mutex.withLock {
        val (next, result) = block(load(), clock())
        cache = next
        persistence.save(AppJson.encodeToString(DemoData.serializer(), next))
        result
    }

    // ---- identity ----

    private fun memberId(): String = session?.takeIf { it.role == Role.Customer.api }?.memberId ?: throw AppError("UNAUTHORIZED")

    private fun staffId(): String {
        val s = session ?: throw AppError("UNAUTHORIZED")
        if (s.role == Role.Customer.api) throw AppError("FORBIDDEN")
        return s.staffId ?: throw AppError("UNAUTHORIZED")
    }

    private fun DemoData.member(id: String): Member =
        members.firstOrNull { it.id == id && it.deletedAt == null } ?: throw AppError("UNAUTHORIZED")

    private fun nextId(prefix: String, data: DemoData): String {
        val ids = data.stampEvents.map { it.id } + data.codes.map { it.id }
        val max = ids.filter { it.startsWith(prefix) }.maxOfOrNull { it.removePrefix(prefix).toIntOrNull() ?: 0 } ?: 0
        return prefix + (max + 1).toString().padStart(3, '0')
    }

    override fun restore(session: Session?) { this.session = session }

    override suspend fun signIn(role: Role, memberId: String?): Session {
        val data = read { d, _ -> d }
        val s = when (role) {
            Role.Customer -> {
                val m = data.members.firstOrNull { it.id == memberId && it.deletedAt == null }
                    ?: throw AppError("INVALID_INPUT")
                Session(role.api, memberId = m.id, name = m.fullName)
            }
            Role.Staff, Role.Owner -> {
                val id = if (role == Role.Owner) "stf_001" else "stf_002"
                val st = data.staff.firstOrNull { it.id == id && it.active && it.role == role.api }
                    ?: throw AppError("FORBIDDEN")
                Session(role.api, staffId = st.id, name = st.fullName)
            }
        }
        session = s
        return s
    }

    // ---- public ----

    override suspend fun settings(): Settings = read { d, _ -> d.settings }

    override suspend fun demoMembers(): List<MemberRef> = read { d, _ ->
        d.members.filter { it.deletedAt == null }.map { MemberRef(it.id, it.fullName, it.memberCode) }
    }

    override suspend fun activeSpecials(): List<Special> = read { d, now -> Rules.activeSpecials(d.specials, now) }

    override suspend fun special(id: String): SpecialDetail = read { d, now ->
        val s = d.specials.firstOrNull { it.id == id } ?: throw AppError("NOT_FOUND")
        SpecialDetail(s, Rules.specialStatus(s, now))
    }

    // ---- customer ----

    override suspend fun me(): Member { val id = memberId(); return read { d, _ -> d.member(id) } }

    override suspend fun balance(): Balance {
        val id = memberId()
        return read { d, _ -> Rules.balance(d.stampEvents, id, d.settings.stampsPerCard) }
    }

    override suspend fun activity(limit: Int): List<ActivityItem> {
        val id = memberId()
        return read { d, _ -> Rules.activity(d, id, limit) }
    }

    override suspend fun codes(): List<Code> {
        val id = memberId()
        return read { d, _ -> d.codes.filter { it.memberId == id }.sortedByDescending { it.createdAt } }
    }

    override suspend fun claimedSpecialIds(): Set<String> {
        val id = memberId()
        return read { d, _ -> d.codes.filter { it.memberId == id && it.kind == "special" }.mapNotNull { it.specialId }.toSet() }
    }

    override suspend fun birthdayAvailable(): Boolean {
        val id = memberId()
        return read { d, now -> Rules.birthdayAvailable(d.member(id), d.codes, now) }
    }

    override suspend fun redeemReward(): Code {
        val id = memberId()
        return write { d, now ->
            d.member(id)
            val per = d.settings.stampsPerCard
            if (Rules.balance(d.stampEvents, id, per).currentStamps < per) throw AppError("NOT_ENOUGH_STAMPS")
            val debit = StampEvent(nextId("evt_", d), id, null, "reward_debit", -per, now)
            val code = newCode(d, "reward", id, null, now)
            d.copy(stampEvents = d.stampEvents + debit, codes = d.codes + code) to code
        }
    }

    override suspend fun claimBirthday(): Code {
        val id = memberId()
        return write { d, now ->
            Rules.checkBirthday(d.member(id), d.codes, now)
            val code = newCode(d, "birthday", id, null, now)
            d.copy(codes = d.codes + code) to code
        }
    }

    override suspend fun claimSpecial(id: String): Code {
        val member = memberId()
        return write { d, now ->
            d.member(member)
            val s = d.specials.firstOrNull { it.id == id } ?: throw AppError("NOT_FOUND")
            if (!Rules.isSpecialActive(s, now)) throw AppError("SPECIAL_NOT_ACTIVE")
            if (d.codes.any { it.memberId == member && it.kind == "special" && it.specialId == id }) throw AppError("ALREADY_CLAIMED")
            val code = newCode(d, "special", member, id, now)
            d.copy(codes = d.codes + code) to code
        }
    }

    private fun newCode(d: DemoData, kind: String, memberId: String, specialId: String?, now: Instant): Code =
        Code(
            id = nextId("cod_", d),
            code = Rules.generateCode(kind, d.codes.map { it.code }.toSet(), random),
            kind = kind,
            memberId = memberId,
            specialId = specialId,
            createdAt = now,
        )

    // ---- staff ----

    override suspend fun lookup(code: String): LookupResult {
        staffId()
        val key = Rules.normalizeLookup(code)
        return read { d, _ ->
            if (Rules.isOneTimeCode(key)) {
                val c = d.codes.firstOrNull { it.code == key } ?: throw AppError("NOT_FOUND")
                val owner = d.members.firstOrNull { it.id == c.memberId }
                LookupResult.CodeHit(c, Rules.codeLabel(c, d.settings, d.specials), owner?.fullName ?: "Member", c.redeemedAt != null)
            } else {
                val m = d.members.firstOrNull { it.memberCode == key && it.deletedAt == null } ?: throw AppError("NOT_FOUND")
                val per = d.settings.stampsPerCard
                val bal = Rules.balance(d.stampEvents, m.id, per)
                LookupResult.MemberHit(
                    MemberRef(m.id, m.fullName, m.memberCode), bal, per,
                    d.settings.maxStampsPerOrder, Rules.toNextTreat(bal.currentStamps, per),
                )
            }
        }
    }

    private fun DemoData.memberByCode(raw: String): Member {
        val key = Rules.normalizeLookup(raw)
        return members.firstOrNull { it.memberCode == key && it.deletedAt == null } ?: throw AppError("NOT_FOUND")
    }

    override suspend fun creditStamps(memberCode: String, qty: Int, confirmCode: String?): CreditResult {
        val staff = staffId()
        return write { d, now ->
            val m = d.memberByCode(memberCode)
            if (qty < 1 || qty > d.settings.maxStampsPerOrder) throw AppError("INVALID_INPUT")
            if (Rules.needsDuplicateConfirm(d.stampEvents, m.id, staff, now) && confirmCode.isNullOrBlank()) {
                throw AppError("CONFIRM_REQUIRED")
            }
            var working = d
            val ids = mutableListOf<String>()
            repeat(qty) {
                val id = nextId("evt_", working)
                ids += id
                working = working.copy(stampEvents = working.stampEvents + StampEvent(id, m.id, staff, "stamp", 1, now))
            }
            val bal = Rules.balance(working.stampEvents, m.id, d.settings.stampsPerCard)
            working to CreditResult(bal, ids, MemberRef(m.id, m.fullName, m.memberCode))
        }
    }

    override suspend fun undoStamp(memberCode: String, confirmCode: String?): UndoResult {
        val staff = staffId()
        return write { d, now ->
            val m = d.memberByCode(memberCode)
            val per = d.settings.stampsPerCard
            val target = Rules.undoableStamp(d.stampEvents, m.id, per, now) ?: throw AppError("NOTHING_TO_UNDO")
            if (confirmCode.isNullOrBlank()) throw AppError("CONFIRM_REQUIRED")
            val undo = StampEvent(nextId("evt_", d), m.id, staff, "undo", -1, now, undoesEventId = target.id)
            val next = d.copy(stampEvents = d.stampEvents + undo)
            next to UndoResult(Rules.balance(next.stampEvents, m.id, per), target.id)
        }
    }

    override suspend fun redeemCode(code: String): RedeemResult {
        val staff = staffId()
        val key = Rules.normalizeLookup(code)
        return write { d, now ->
            val c = d.codes.firstOrNull { it.code == key } ?: throw AppError("NOT_FOUND")
            if (c.redeemedAt != null) throw AppError("ALREADY_REDEEMED")
            if (c.kind == "special") {
                val s = d.specials.firstOrNull { it.id == c.specialId }
                if (s == null || !Rules.isSpecialActive(s, now)) throw AppError("SPECIAL_ENDED")
            }
            val done = c.copy(redeemedAt = now, redeemedByStaffId = staff)
            val owner = d.members.firstOrNull { it.id == c.memberId }
            d.copy(codes = d.codes.map { if (it.id == c.id) done else it }) to
                RedeemResult(done, Rules.codeLabel(done, d.settings, d.specials), owner?.fullName ?: "Member")
        }
    }

    // ---- owner ----

    override suspend fun ownerNumbers(): OwnerNumbers {
        val s = session ?: throw AppError("UNAUTHORIZED")
        if (s.role != Role.Owner.api) throw AppError("FORBIDDEN")
        return read { d, now -> Rules.ownerNumbers(d, now) }
    }

    // ---- demo ----

    override suspend fun resetDemo() {
        mutex.withLock {
            val data = freshSeed()
            cache = data
            persistence.save(AppJson.encodeToString(DemoData.serializer(), data))
        }
    }
}
