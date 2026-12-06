package com.hazelwick.demo

import com.hazelwick.demo.data.AppJson
import com.hazelwick.demo.domain.Errors
import com.hazelwick.demo.domain.Rules
import com.hazelwick.demo.model.Code
import com.hazelwick.demo.model.Seed
import com.hazelwick.demo.model.Special
import com.hazelwick.demo.model.SpecialStatus
import com.hazelwick.demo.model.StampEvent
import java.time.Duration
import java.time.Instant
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    private val seed: Seed = AppJson.decodeFromString(Seed.serializer(), seedText())
    private val data = Rules.rebase(seed, ANCHOR)

    private fun ev(id: String, kind: String, delta: Int, at: Instant, staff: String? = "stf_002", undoes: String? = null) =
        StampEvent(id, "m1", staff, kind, delta, at, undoes)

    private fun special(active: Boolean = true, starts: Instant? = null, ends: Instant? = null) =
        Special("s", "T", "D", null, starts, ends, active, ANCHOR)

    // ---- codes 4.1 ----

    @Test fun memberCodeIsFormattedWithASpace() = assertEquals("482 193", Rules.formatMemberCode("482193"))

    @Test fun lookupIgnoresSpacesAndCase() {
        assertEquals("482193", Rules.normalizeLookup(" 482 193 "))
        assertEquals("RDM-K7M2QX", Rules.normalizeLookup("rdm- k7m2 qx"))
        assertTrue(Rules.isOneTimeCode("BD-ABCDEF"))
        assertFalse(Rules.isOneTimeCode("482193"))
    }

    @Test fun generatedCodesUsePrefixAlphabetAndAreUnique() {
        val taken = mutableSetOf<String>()
        val random = Random(1)
        repeat(300) {
            val kind = listOf("reward", "birthday", "special")[it % 3]
            val code = Rules.generateCode(kind, taken, random)
            assertTrue(code.startsWith(Rules.prefixFor(kind)))
            val body = code.substringAfter('-')
            assertEquals(6, body.length)
            assertTrue(body.all { c -> c in Rules.CODE_ALPHABET })
            assertTrue("duplicate $code", taken.add(code))
        }
        assertFalse(Rules.CODE_ALPHABET.any { it in "IO01" })
    }

    // ---- stamps 4.2 ----

    @Test fun balanceSumsDeltasAndCountsEarned() {
        val t = ANCHOR
        val events = listOf(
            ev("1", "stamp", 1, t), ev("2", "stamp", 1, t), ev("3", "stamp", 1, t),
            ev("4", "undo", -1, t, undoes = "3"),
            ev("5", "reward_debit", -12, t),
        ) + (6..20).map { ev("$it", "stamp", 1, t) }
        val b = Rules.balance(events, "m1", 12)
        // 18 stamps - 1 undo - 12 debit = 5 now; earned = 18 - 1 = 17
        assertEquals(5, b.currentStamps)
        assertEquals(17, b.totalEarned)
        assertEquals(0, b.rewardsAvailable)
    }

    @Test fun rewardsAvailableIsFloorOfStampsOverCard() {
        val events = (1..25).map { ev("$it", "stamp", 1, ANCHOR) }
        assertEquals(2, Rules.balance(events, "m1", 12).rewardsAvailable)
    }

    @Test fun seedBalancesMatchTheSpecFixtures() {
        assertEquals(7, Rules.balance(data.stampEvents, "mem_001", 12).currentStamps)
        assertEquals(12, Rules.balance(data.stampEvents, "mem_002", 12).currentStamps)
        // Esme earned 23 and spent 12
        val esme = Rules.balance(data.stampEvents, "mem_005", 12)
        assertEquals(11, esme.currentStamps)
        assertEquals(23, esme.totalEarned)
        // Finn had one stamp undone
        assertEquals(5, Rules.balance(data.stampEvents, "mem_006", 12).currentStamps)
    }

    @Test fun cardSlotsAreCappedAtTheCardSize() {
        assertEquals(12, Rules.filledSlots(30, 12))
        assertEquals(0, Rules.filledSlots(-2, 12))
        assertEquals(5, Rules.toNextTreat(7, 12))
        assertEquals(0, Rules.toNextTreat(15, 12))
    }

    // ---- specials 4.6 ----

    @Test fun specialStatusFollowsDatesAndActiveFlag() {
        val now = ANCHOR
        assertEquals(SpecialStatus.Active, Rules.specialStatus(special(), now))
        assertEquals(SpecialStatus.Withdrawn, Rules.specialStatus(special(active = false), now))
        assertEquals(SpecialStatus.Upcoming, Rules.specialStatus(special(starts = now.plusSeconds(1)), now))
        assertEquals(SpecialStatus.Ended, Rules.specialStatus(special(ends = now), now))
        assertEquals(SpecialStatus.Active, Rules.specialStatus(special(starts = now, ends = now.plusSeconds(1)), now))
    }

    @Test fun activeSpecialsAreSortedByEndWithNullsLast() {
        val ids = Rules.activeSpecials(data.specials, ANCHOR).map { it.id }
        // spc_003 ends first, then spc_001, then the open-ended spc_002
        assertEquals(listOf("spc_003", "spc_001", "spc_002"), ids)
    }

    // ---- birthday 4.7 ----

    @Test fun birthdayMonthUsesTheShopTimezone() {
        // 2026-12-01T03:00Z is still 30 November in Chicago
        val lateNov = Instant.parse("2026-12-01T03:00:00Z")
        assertTrue(Rules.isBirthdayMonth("1990-11-20", lateNov))
        assertFalse(Rules.isBirthdayMonth("1990-12-20", lateNov))
    }

    @Test fun birthdayClaimedOncePerCalendarYear() {
        val bd = Code("c", "BD-AAAAAA", "birthday", "m1", null, Instant.parse("2025-12-03T18:00:00Z"))
        assertFalse(Rules.birthdayClaimedThisYear(listOf(bd), "m1", ANCHOR))
        assertTrue(Rules.birthdayClaimedThisYear(listOf(bd.copy(createdAt = ANCHOR)), "m1", ANCHOR))
        assertFalse(Rules.birthdayClaimedThisYear(listOf(bd.copy(createdAt = ANCHOR)), "other", ANCHOR))
    }

    // ---- seed loading ----

    @Test fun rebaseShiftsEveryTimestampByNowMinusAnchor() {
        val later = ANCHOR.plus(Duration.ofDays(3))
        val shifted = Rules.rebase(seed, later)
        val shift = Duration.ofDays(3)
        assertEquals(seed.stampEvents.first().createdAt.plus(shift), shifted.stampEvents.first().createdAt)
        assertEquals(seed.specials[0].endsAt!!.plus(shift), shifted.specials[0].endsAt)
        assertNull(shifted.specials[1].endsAt)
        assertEquals(seed.codes[0].redeemedAt!!.plus(shift), shifted.codes[0].redeemedAt)
        assertNull(shifted.codes[1].redeemedAt)
        // specials stay live relative to the new "now"
        assertTrue(Rules.isSpecialActive(shifted.specials[0], later))
    }

    @Test fun rebaseSetsBirthdayMonthForFlaggedMembersOnly() {
        val march = Instant.parse("2027-03-15T18:00:00Z")
        val d = Rules.rebase(seed, march)
        val ava = d.members.first { it.id == "mem_001" }
        assertEquals("1990-03-01", ava.dateOfBirth)
        assertTrue(Rules.isBirthdayMonth(ava.dateOfBirth, march))
        assertEquals("1991-06-08", d.members.first { it.id == "mem_002" }.dateOfBirth)
    }

    // ---- till guards 4.3, 4.4 ----

    @Test fun duplicateGuardWindowIsTwoMinutesPerStaffAndMember() {
        val events = listOf(ev("1", "stamp", 1, ANCHOR.minusSeconds(60)))
        assertTrue(Rules.needsDuplicateConfirm(events, "m1", "stf_002", ANCHOR))
        assertFalse(Rules.needsDuplicateConfirm(events, "m1", "stf_003", ANCHOR))
        assertFalse(Rules.needsDuplicateConfirm(events, "m1", "stf_002", ANCHOR.plusSeconds(61)))
    }

    @Test fun undoNeedsAFreshUnspentUnundoneStamp() {
        val fresh = ev("1", "stamp", 1, ANCHOR.minus(Duration.ofMinutes(9)))
        assertNotNull(Rules.undoableStamp(listOf(fresh), "m1", 12, ANCHOR))
        assertNull("older than 10 minutes", Rules.undoableStamp(listOf(fresh), "m1", 12, ANCHOR.plus(Duration.ofMinutes(2))))
        val undo = ev("2", "undo", -1, ANCHOR, undoes = "1")
        assertNull("already undone", Rules.undoableStamp(listOf(fresh, undo), "m1", 12, ANCHOR))
        assertNull("balance is zero", Rules.undoableStamp(listOf(fresh, ev("3", "reward_debit", -1, ANCHOR)), "m1", 12, ANCHOR))
    }

    // ---- activity and owner numbers ----

    @Test fun activityIsNewestFirstWithFriendlyTitles() {
        val a = Rules.activity(data, "mem_001", 5)
        assertEquals(5, a.size)
        assertTrue(a.zipWithNext().all { (x, y) -> !x.at.isBefore(y.at) })
        assertTrue(a.first { it.kind == "stamp" }.delta == 1)
        val all = Rules.activity(data, "mem_001", 100)
        assertEquals("Special claimed: Free oat milk swap", all.first { it.kind == "special" }.title)
        assertEquals("Reward redeemed: Free cinnamon bun", Rules.activity(data, "mem_005", 100).first { it.kind == "reward" }.title)
    }

    @Test fun ownerNumbersMatchTheSeed() {
        val n = Rules.ownerNumbers(data, ANCHOR)
        assertEquals(20, n.members)
        assertEquals(0, n.newThisWeek)
        assertEquals(18, n.active30d)
        assertEquals(0, n.stampsToday)
        assertEquals(62, n.stamps7d)
        assertEquals(128, n.stamps30d)
        assertEquals(1, n.rewardsRedeemed)
        assertEquals(1, n.birthdaysRedeemed)
        assertEquals(2, n.specialsRedeemed)
    }

    // ---- time and copy ----

    @Test fun relativeTimeFormats() {
        val now = Instant.parse("2026-12-06T20:30:00Z") // 2:30 PM Chicago, Sunday
        assertEquals("Today, 2:14 PM", Rules.relativeTime(Instant.parse("2026-12-06T20:14:00Z"), now))
        assertEquals("Yesterday, 4:47 PM", Rules.relativeTime(Instant.parse("2026-12-05T22:47:00Z"), now))
        assertEquals("Thu, 12:05 AM", Rules.relativeTime(Instant.parse("2026-12-03T06:05:00Z"), now))
        assertEquals("14 May, 4:47 PM", Rules.relativeTime(Instant.parse("2026-05-14T21:47:00Z"), now))
    }

    @Test fun endsTextAndWhileItLasts() {
        val s = special(ends = Instant.parse("2026-12-09T02:00:00Z")) // Tue 8:00 PM Chicago
        assertEquals("Ends Tue, 8:00 PM", Rules.endsText(s))
        assertEquals("While it lasts", Rules.endsText(special()))
        assertEquals("While it lasts", Rules.availabilityText(special()))
    }

    @Test fun userFacingCopyHasNoDashesOrJargon() {
        Errors.messages.values.forEach {
            assertFalse(it, it.contains('—') || it.contains('–'))
        }
        assertEquals("You need a full card to redeem.", Errors.messageFor("NOT_ENOUGH_STAMPS"))
        assertEquals("That code has already been used.", Errors.messageFor("ALREADY_REDEEMED"))
    }

    // ---- LazyColumn keys (crash "Key cod_146 was already used") ----

    @Test fun rewardsListKeysAreUniqueAcrossCodesAndHistory() {
        val members = data.members.map { it.id }
        assertTrue(members.isNotEmpty())
        var sharedIds = 0
        members.forEach { m ->
            val codes = data.codes.filter { it.memberId == m }
            val history = Rules.activity(data, m, 100)
            sharedIds += codes.count { c -> history.any { it.id == c.id } }
            val keys = codes.map { com.hazelwick.demo.ui.screens.codeKey(it.id) } +
                history.map { com.hazelwick.demo.ui.screens.historyKey(it.id) }
            assertEquals("duplicate keys for $m", keys.size, keys.toSet().size)
        }
        assertTrue("seed must exercise the id overlap that caused the crash", sharedIds > 0)
    }

    // ---- one clock, one zone (happy hour showed an end time before the device clock but was Active) ----

    @Test fun specialStatusAndDisplayShareClockAndZone() {
        val chicago = java.time.ZoneId.of("America/Chicago")
        val s = data.specials.first { it.title == "Cookie happy hour" }
        val end = s.endsAt!!
        // Status flips exactly at the instant the label names, whatever zone the device is in.
        assertEquals(SpecialStatus.Active, Rules.specialStatus(s, end.minusSeconds(1)))
        assertEquals(SpecialStatus.Ended, Rules.specialStatus(s, end))
        val z = end.atZone(chicago)
        val label = Rules.endsText(s, withZone = true)
        assertTrue(label, label.endsWith(" " + Rules.zoneLabel(z)))
        assertEquals("CST", Rules.zoneLabel(z))
        // Same instant read in two device zones gives the same shop-time label.
        assertEquals(Rules.endsText(s, chicago), Rules.endsText(s, java.time.ZoneId.of("America/Chicago")))
        // The label zone is the shop zone, independent of the JVM default zone.
        val saved = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Manila"))
            assertEquals(label, Rules.endsText(s, withZone = true))
        } finally { java.util.TimeZone.setDefault(saved) }
    }

    @Test fun rebaseKeepsHappyHourActiveAtAnyLaunchTime() {
        val now = ANCHOR.plus(Duration.ofHours(7).plusMinutes(30))
        val d = Rules.rebase(seed, now)
        val s = d.specials.first { it.title == "Cookie happy hour" }
        assertEquals(SpecialStatus.Active, Rules.specialStatus(s, now))
        assertEquals(Duration.between(ANCHOR, seed.specials.first { it.id == s.id }.endsAt!!), Duration.between(now, s.endsAt!!))
    }
}
