package com.hazelwick.demo

import com.hazelwick.demo.model.LookupResult
import com.hazelwick.demo.model.Role
import java.time.Duration
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalRepositoryTest {

    private suspend fun Fixture.asAva() = repo.signIn(Role.Customer, "mem_001")
    private suspend fun Fixture.asStaff() = repo.signIn(Role.Staff)

    @Test fun firstLaunchLoadsSeedSettingsAndMembers() = runTest {
        val f = Fixture()
        assertEquals("Twelve stamps. One warm bun.", f.repo.settings().welcomeHeadline)
        val members = f.repo.demoMembers()
        assertEquals(20, members.size)
        assertEquals("204227", members.first { it.fullName == "Ava Demo" }.memberCode)
    }

    @Test fun avaSeesSevenStampsAndOnlyActiveSpecials() = runTest {
        val f = Fixture(); f.asAva()
        assertEquals(7, f.repo.balance().currentStamps)
        assertEquals(listOf("spc_003", "spc_001", "spc_002"), f.repo.activeSpecials().map { it.id })
    }

    @Test fun claimingASpecialCreatesACodeAndASecondClaimIsRefused() = runTest {
        val f = Fixture(); f.asAva()
        val code = f.repo.claimSpecial("spc_001")
        assertTrue(code.code.startsWith("SP-"))
        assertEquals("spc_001", code.specialId)
        assertTrue("spc_001" in f.repo.claimedSpecialIds())
        assertEquals("ALREADY_CLAIMED", errorToken { f.repo.claimSpecial("spc_001") })
        // Ava already holds a seeded claim for the oat milk swap
        assertEquals("ALREADY_CLAIMED", errorToken { f.repo.claimSpecial("spc_002") })
    }

    @Test fun inactiveSpecialsCannotBeClaimed() = runTest {
        val f = Fixture(); f.asAva()
        assertEquals("SPECIAL_NOT_ACTIVE", errorToken { f.repo.claimSpecial("spc_004") }) // upcoming
        assertEquals("SPECIAL_NOT_ACTIVE", errorToken { f.repo.claimSpecial("spc_005") }) // ended
        assertEquals("SPECIAL_NOT_ACTIVE", errorToken { f.repo.claimSpecial("spc_006") }) // withdrawn
        assertEquals("NOT_FOUND", errorToken { f.repo.claimSpecial("nope") })
    }

    @Test fun redeemNeedsAFullCard() = runTest {
        val f = Fixture(); f.asAva()
        assertEquals("NOT_ENOUGH_STAMPS", errorToken { f.repo.redeemReward() })
    }

    @Test fun redeemingDropsStampsByCardSizeAndMakesAnRdmCode() = runTest {
        val f = Fixture(); f.repo.signIn(Role.Customer, "mem_002") // Ben, 12 stamps
        assertEquals(1, f.repo.balance().rewardsAvailable)
        val code = f.repo.redeemReward()
        assertTrue(code.code.startsWith("RDM-"))
        assertNull(code.redeemedAt)
        assertEquals(0, f.repo.balance().currentStamps)
        assertEquals("NOT_ENOUGH_STAMPS", errorToken { f.repo.redeemReward() })
        assertTrue(f.repo.activity(5).any { it.kind == "reward" })
    }

    @Test fun birthdayTreatOnlyOncePerYearAndOnlyInTheMonth() = runTest {
        val f = Fixture(); f.asAva()
        assertTrue(f.repo.birthdayAvailable())
        val code = f.repo.claimBirthday()
        assertTrue(code.code.startsWith("BD-"))
        assertFalse(f.repo.birthdayAvailable())
        assertEquals("ALREADY_CLAIMED_THIS_YEAR", errorToken { f.repo.claimBirthday() })

        f.repo.signIn(Role.Customer, "mem_004") // birthday in April, not December
        assertFalse(f.repo.birthdayAvailable())
        assertEquals("NOT_BIRTHDAY_MONTH", errorToken { f.repo.claimBirthday() })
    }

    @Test fun tillLooksUpMembersWithOrWithoutASpace() = runTest {
        val f = Fixture(); f.asStaff()
        for (input in listOf("204227", "204 227", " 204  227 ")) {
            val hit = f.repo.lookup(input) as LookupResult.MemberHit
            assertEquals("Ava Demo", hit.member.fullName)
            assertEquals(7, hit.balance.currentStamps)
            assertEquals(5, hit.toNextTreat)
        }
        assertEquals("NOT_FOUND", errorToken { f.repo.lookup("000000") })
    }

    @Test fun creditingTwiceInTwoMinutesNeedsAConfirmCode() = runTest {
        val f = Fixture(); f.asStaff()
        assertEquals(8, f.repo.creditStamps("204 227", 1).balance.currentStamps)
        assertEquals("CONFIRM_REQUIRED", errorToken { f.repo.creditStamps("204227", 1) })
        assertEquals("CONFIRM_REQUIRED", errorToken { f.repo.creditStamps("204227", 1, "  ") })
        assertEquals(9, f.repo.creditStamps("204227", 1, "1234").balance.currentStamps)
        f.clock.advance(Duration.ofMinutes(3))
        assertEquals(11, f.repo.creditStamps("204227", 2).balance.currentStamps)
    }

    @Test fun creditQuantityIsBoundedBySettings() = runTest {
        val f = Fixture(); f.asStaff()
        assertEquals("INVALID_INPUT", errorToken { f.repo.creditStamps("204227", 0) })
        assertEquals("INVALID_INPUT", errorToken { f.repo.creditStamps("204227", 11) })
        assertEquals(17, f.repo.creditStamps("204227", 10).balance.currentStamps)
    }

    @Test fun undoReversesTheLastStampWithConfirmationInsideTenMinutes() = runTest {
        val f = Fixture(); f.asStaff()
        val credited = f.repo.creditStamps("204227", 1)
        assertEquals("CONFIRM_REQUIRED", errorToken { f.repo.undoStamp("204227", null) })
        val undone = f.repo.undoStamp("204227", "1234")
        assertEquals(credited.eventIds.single(), undone.undoneEventId)
        assertEquals(7, undone.balance.currentStamps)
        assertEquals("NOTHING_TO_UNDO", errorToken { f.repo.undoStamp("204227", "1234") })
        // an old stamp cannot be undone
        f.clock.advance(Duration.ofMinutes(5))
        f.repo.creditStamps("204227", 1)
        f.clock.advance(Duration.ofMinutes(11))
        assertEquals("NOTHING_TO_UNDO", errorToken { f.repo.undoStamp("204227", "1234") })
    }

    @Test fun aCodeCanBeRedeemedExactlyOnce() = runTest {
        val f = Fixture(); f.asStaff()
        val hit = f.repo.lookup("rdm- h4t9zb") as LookupResult.CodeHit
        assertEquals("Free cinnamon bun", hit.label)
        assertEquals("Nora Specimen", hit.memberName)
        assertFalse(hit.redeemed)
        val done = f.repo.redeemCode("RDM-H4T9ZB")
        assertNotNull(done.code.redeemedAt)
        assertEquals("stf_002", done.code.redeemedByStaffId)
        assertEquals("ALREADY_REDEEMED", errorToken { f.repo.redeemCode("RDM-H4T9ZB") })
        assertEquals("ALREADY_REDEEMED", errorToken { f.repo.redeemCode("RDM-K7M2QX") }) // seeded as used
        assertEquals("NOT_FOUND", errorToken { f.repo.redeemCode("RDM-ZZZZZZ") })
    }

    @Test fun aSpecialCodeIsRejectedOnceItsSpecialHasEnded() = runTest {
        val f = Fixture(); f.asAva()
        val code = f.repo.claimSpecial("spc_001")
        f.repo.signIn(Role.Staff)
        f.clock.advance(Duration.ofDays(10))
        assertEquals("SPECIAL_ENDED", errorToken { f.repo.redeemCode(code.code) })
    }

    @Test fun rolesAreEnforced() = runTest {
        val f = Fixture()
        assertEquals("UNAUTHORIZED", errorToken { f.repo.balance() })
        f.asAva()
        assertEquals("FORBIDDEN", errorToken { f.repo.lookup("204227") })
        assertEquals("FORBIDDEN", errorToken { f.repo.ownerNumbers() })
        f.repo.signIn(Role.Staff)
        assertEquals("FORBIDDEN", errorToken { f.repo.ownerNumbers() })
        assertEquals("UNAUTHORIZED", errorToken { f.repo.balance() })
    }

    @Test fun ownerNumbersReflectLiveChanges() = runTest {
        val f = Fixture(); f.repo.signIn(Role.Owner)
        val before = f.repo.ownerNumbers()
        assertEquals(20, before.members)
        f.repo.signIn(Role.Staff)
        f.repo.creditStamps("204227", 3)
        f.repo.redeemCode("RDM-H4T9ZB")
        f.repo.signIn(Role.Owner)
        val after = f.repo.ownerNumbers()
        assertEquals(before.stampsToday + 3, after.stampsToday)
        assertEquals(before.stamps7d + 3, after.stamps7d)
        assertEquals(before.rewardsRedeemed + 1, after.rewardsRedeemed)
    }

    @Test fun changesPersistAcrossRepositoryInstances() = runTest {
        val f = Fixture(); f.asAva()
        f.repo.claimSpecial("spc_001")
        val reopened = f.another()
        reopened.restore(f.asAva())
        assertTrue("spc_001" in reopened.claimedSpecialIds())
    }

    @Test fun resetDemoRestoresTheSeed() = runTest {
        val f = Fixture(); f.asAva()
        f.repo.claimSpecial("spc_001")
        f.repo.resetDemo()
        assertFalse("spc_001" in f.repo.claimedSpecialIds())
        assertEquals(7, f.repo.balance().currentStamps)
    }

    @Test fun specialsStayLiveWhenTheClockMovesPastTheAnchor() = runTest {
        val f = Fixture()
        f.clock.advance(Duration.ofDays(40)) // first launch happens 40 days after the anchor
        assertEquals(3, f.repo.activeSpecials().size)
        assertEquals("Active", f.repo.special("spc_001").status.label)
    }
}
