package com.hazelwick.demo.domain

import com.hazelwick.demo.model.ActivityItem
import com.hazelwick.demo.model.Balance
import com.hazelwick.demo.model.Code
import com.hazelwick.demo.model.DemoData
import com.hazelwick.demo.model.Member
import com.hazelwick.demo.model.OwnerNumbers
import com.hazelwick.demo.model.Seed
import com.hazelwick.demo.model.Settings
import com.hazelwick.demo.model.Special
import com.hazelwick.demo.model.SpecialStatus
import com.hazelwick.demo.model.StampEvent
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.random.Random

/** Pure business rules from SPEC section 4. No Android, no IO, no clock of its own. */
object Rules {
    val SHOP_ZONE: ZoneId = ZoneId.of("America/Chicago")
    const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val CODE_PREFIXES = listOf("RDM-", "BD-", "SP-")
    val DUPLICATE_WINDOW: Duration = Duration.ofMinutes(2)
    val UNDO_WINDOW: Duration = Duration.ofMinutes(10)

    // ---- codes (4.1) ----

    fun formatMemberCode(code: String): String =
        if (code.length == 6) code.substring(0, 3) + " " + code.substring(3) else code

    fun normalizeLookup(raw: String): String = raw.filterNot { it.isWhitespace() }.uppercase(Locale.ROOT)

    fun isOneTimeCode(normalized: String): Boolean = CODE_PREFIXES.any { normalized.startsWith(it) }

    fun prefixFor(kind: String): String = when (kind) {
        "reward" -> "RDM-"
        "birthday" -> "BD-"
        "special" -> "SP-"
        else -> throw IllegalArgumentException("Unknown code kind $kind")
    }

    fun generateCode(kind: String, taken: Set<String>, random: Random): String {
        val prefix = prefixFor(kind)
        while (true) {
            val body = buildString { repeat(6) { append(CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)]) } }
            val code = prefix + body
            if (code !in taken) return code
        }
    }

    fun codeLabel(code: Code, settings: Settings, specials: List<Special>): String = when (code.kind) {
        "reward" -> settings.rewardName
        "birthday" -> "Birthday treat"
        else -> specials.firstOrNull { it.id == code.specialId }?.title ?: "Special"
    }

    fun codeTypeLabel(kind: String): String = when (kind) {
        "reward" -> "Free treat"
        "birthday" -> "Birthday treat"
        else -> "Special"
    }

    // ---- stamps (4.2) ----

    fun balance(events: List<StampEvent>, memberId: String, stampsPerCard: Int): Balance {
        val mine = events.filter { it.memberId == memberId }
        val current = mine.sumOf { it.delta }
        val earned = mine.count { it.kind == "stamp" } - mine.count { it.kind == "undo" }
        val per = stampsPerCard.coerceAtLeast(1)
        return Balance(current, earned, (current / per).coerceAtLeast(0))
    }

    fun filledSlots(currentStamps: Int, stampsPerCard: Int): Int = currentStamps.coerceIn(0, stampsPerCard)

    fun toNextTreat(currentStamps: Int, stampsPerCard: Int): Int = (stampsPerCard - currentStamps).coerceAtLeast(0)

    // ---- specials (4.6) ----

    fun specialStatus(s: Special, now: Instant): SpecialStatus = when {
        !s.active -> SpecialStatus.Withdrawn
        s.endsAt != null && !now.isBefore(s.endsAt) -> SpecialStatus.Ended
        s.startsAt != null && now.isBefore(s.startsAt) -> SpecialStatus.Upcoming
        else -> SpecialStatus.Active
    }

    fun isSpecialActive(s: Special, now: Instant): Boolean = specialStatus(s, now) == SpecialStatus.Active

    fun activeSpecials(all: List<Special>, now: Instant): List<Special> =
        all.filter { isSpecialActive(it, now) }
            .sortedWith(compareBy<Special, Instant?>(nullsLast()) { it.endsAt })

    // ---- birthday (4.7) ----

    fun isBirthdayMonth(dateOfBirth: String, now: Instant, zone: ZoneId = SHOP_ZONE): Boolean {
        val month = dateOfBirth.substring(5, 7).toInt()
        return month == now.atZone(zone).monthValue
    }

    fun birthdayClaimedThisYear(codes: List<Code>, memberId: String, now: Instant, zone: ZoneId = SHOP_ZONE): Boolean {
        val year = now.atZone(zone).year
        return codes.any { it.memberId == memberId && it.kind == "birthday" && it.createdAt.atZone(zone).year == year }
    }

    /** Throws the SPEC token when the treat is not available. */
    fun checkBirthday(member: Member, codes: List<Code>, now: Instant, zone: ZoneId = SHOP_ZONE) {
        if (!isBirthdayMonth(member.dateOfBirth, now, zone)) throw AppError("NOT_BIRTHDAY_MONTH")
        if (birthdayClaimedThisYear(codes, member.id, now, zone)) throw AppError("ALREADY_CLAIMED_THIS_YEAR")
    }

    fun birthdayAvailable(member: Member, codes: List<Code>, now: Instant, zone: ZoneId = SHOP_ZONE): Boolean =
        isBirthdayMonth(member.dateOfBirth, now, zone) && !birthdayClaimedThisYear(codes, member.id, now, zone)

    // ---- seed loading (timestamp shift, birthday-month rule) ----

    fun rebase(seed: Seed, now: Instant, zone: ZoneId = SHOP_ZONE): DemoData {
        val shift = Duration.between(seed.meta.anchor, now)
        fun shifted(i: Instant): Instant = i.plus(shift)
        fun shiftedOrNull(i: Instant?): Instant? = i?.plus(shift)
        val month = now.atZone(zone).monthValue
        return DemoData(
            settings = seed.settings,
            staff = seed.staff.map { it.copy(createdAt = shifted(it.createdAt), revokedAt = shiftedOrNull(it.revokedAt)) },
            members = seed.members.map {
                val dob = if (it.birthdayThisMonth) {
                    it.dateOfBirth.substring(0, 5) + month.toString().padStart(2, '0') + it.dateOfBirth.substring(7)
                } else it.dateOfBirth
                it.copy(dateOfBirth = dob, createdAt = shifted(it.createdAt), deletedAt = shiftedOrNull(it.deletedAt))
            },
            specials = seed.specials.map {
                it.copy(startsAt = shiftedOrNull(it.startsAt), endsAt = shiftedOrNull(it.endsAt), createdAt = shifted(it.createdAt))
            },
            codes = seed.codes.map { it.copy(createdAt = shifted(it.createdAt), redeemedAt = shiftedOrNull(it.redeemedAt)) },
            stampEvents = seed.stampEvents.map { it.copy(createdAt = shifted(it.createdAt)) },
        )
    }

    // ---- till guards (4.3, 4.4) ----

    fun needsDuplicateConfirm(events: List<StampEvent>, memberId: String, staffId: String, now: Instant): Boolean =
        events.any {
            it.kind == "stamp" && it.memberId == memberId && it.staffId == staffId &&
                !it.createdAt.isAfter(now) && Duration.between(it.createdAt, now) < DUPLICATE_WINDOW
        }

    /** The member's most recent stamp that can still be undone, or null. */
    fun undoableStamp(events: List<StampEvent>, memberId: String, stampsPerCard: Int, now: Instant): StampEvent? {
        val mine = events.filter { it.memberId == memberId }
        val undone = mine.mapNotNull { it.undoesEventId }.toSet()
        val last = mine.filter { it.kind == "stamp" }.maxByOrNull { it.createdAt } ?: return null
        if (last.id in undone) return null
        if (Duration.between(last.createdAt, now) >= UNDO_WINDOW) return null
        if (balance(events, memberId, stampsPerCard).currentStamps < 1) return null
        return last
    }

    // ---- activity (derived) ----

    fun activity(data: DemoData, memberId: String, limit: Int): List<ActivityItem> {
        val fromEvents = data.stampEvents.filter { it.memberId == memberId }.map {
            when (it.kind) {
                "stamp" -> ActivityItem(it.id, "stamp", "Stamp added", it.createdAt, it.delta)
                "undo" -> ActivityItem(it.id, "undo", "Stamp removed", it.createdAt, it.delta)
                else -> ActivityItem(it.id, "reward", "Reward redeemed: ${data.settings.rewardName}", it.createdAt, it.delta)
            }
        }
        val fromCodes = data.codes.filter { it.memberId == memberId && it.kind != "reward" }.map {
            if (it.kind == "birthday") {
                ActivityItem(it.id, "birthday", "Birthday treat", it.createdAt, null)
            } else {
                val title = data.specials.firstOrNull { s -> s.id == it.specialId }?.title ?: "Special"
                ActivityItem(it.id, "special", "Special claimed: $title", it.createdAt, null)
            }
        }
        return (fromEvents + fromCodes).sortedByDescending { it.at }.take(limit.coerceIn(1, 100))
    }

    // ---- owner numbers ----

    fun ownerNumbers(data: DemoData, now: Instant, zone: ZoneId = SHOP_ZONE): OwnerNumbers {
        val startOfToday = now.atZone(zone).toLocalDate().atStartOfDay(zone).toInstant()
        val d7 = now.minus(Duration.ofDays(7))
        val d30 = now.minus(Duration.ofDays(30))
        fun net(since: Instant): Int {
            val ev = data.stampEvents.filter { !it.createdAt.isBefore(since) }
            return ev.count { it.kind == "stamp" } - ev.count { it.kind == "undo" }
        }
        fun redeemed(kind: String) = data.codes.count { it.kind == kind && it.redeemedAt != null }
        return OwnerNumbers(
            members = data.members.count { it.deletedAt == null },
            newThisWeek = data.members.count { !it.createdAt.isBefore(d7) && !it.createdAt.isAfter(now) },
            active30d = data.stampEvents.filter { it.kind == "stamp" && !it.createdAt.isBefore(d30) }
                .map { it.memberId }.toSet().size,
            stampsToday = net(startOfToday),
            stamps7d = net(d7),
            stamps30d = net(d30),
            rewardsRedeemed = redeemed("reward"),
            birthdaysRedeemed = redeemed("birthday"),
            specialsRedeemed = redeemed("special"),
        )
    }

    // ---- time formatting (4.10), locale-proof so no narrow no-break spaces appear ----

    private fun clock(z: ZonedDateTime): String {
        val h = z.hour % 12
        return "${if (h == 0) 12 else h}:${z.minute.toString().padStart(2, '0')} ${if (z.hour < 12) "AM" else "PM"}"
    }

    private fun weekday(d: DayOfWeek) = d.getDisplayName(TextStyle.SHORT, Locale.US)

    private fun dayMonth(z: ZonedDateTime) = "${z.dayOfMonth} ${z.month.getDisplayName(TextStyle.SHORT, Locale.US)}"

    /** "Today, 2:14 PM", "Yesterday, 4:47 PM", "Tue, 4:47 PM" under 7 days, else "14 May, 4:47 PM". */
    fun relativeTime(at: Instant, now: Instant, zone: ZoneId = SHOP_ZONE): String {
        val z = at.atZone(zone)
        val days = ChronoUnit.DAYS.between(z.toLocalDate(), now.atZone(zone).toLocalDate())
        val time = clock(z)
        return when {
            days <= 0L -> "Today, $time"
            days == 1L -> "Yesterday, $time"
            days in 2..6 -> "${weekday(z.dayOfWeek)}, $time"
            else -> "${dayMonth(z)}, $time"
        }
    }

    /** "Ends Tue, 8:00 PM" or "While it lasts". */
    fun endsText(s: Special, zone: ZoneId = SHOP_ZONE, withZone: Boolean = false): String {
        val end = s.endsAt ?: return "While it lasts"
        val z = end.atZone(zone)
        return "Ends ${weekday(z.dayOfWeek)}, ${clock(z)}" + if (withZone) " ${zoneLabel(z)}" else ""
    }

    /** Short zone name (CST/CDT) so shop-time labels cannot be mistaken for the device clock. */
    fun zoneLabel(z: ZonedDateTime): String = DateTimeFormatter.ofPattern("zzz", Locale.US).format(z)

    fun availabilityText(s: Special, zone: ZoneId = SHOP_ZONE, withZone: Boolean = false): String {
        if (s.startsAt == null && s.endsAt == null) return "While it lasts"
        fun fmt(i: Instant): String {
            val z = i.atZone(zone)
            return "${weekday(z.dayOfWeek)} ${dayMonth(z)}, ${clock(z)}" + if (withZone) " ${zoneLabel(z)}" else ""
        }
        val parts = listOfNotNull(s.startsAt?.let { "Starts ${fmt(it)}" }, s.endsAt?.let { "Ends ${fmt(it)}" })
        return parts.joinToString(". ")
    }
}
