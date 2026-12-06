package com.hazelwick.demo

import com.hazelwick.demo.data.InMemoryPrefsStore
import com.hazelwick.demo.data.Prefs
import com.hazelwick.demo.model.Role
import com.hazelwick.demo.viewmodel.AppViewModel
import com.hazelwick.demo.viewmodel.CardViewModel
import com.hazelwick.demo.viewmodel.OwnerViewModel
import com.hazelwick.demo.viewmodel.PendingConfirm
import com.hazelwick.demo.viewmodel.RewardsViewModel
import com.hazelwick.demo.viewmodel.SignInViewModel
import com.hazelwick.demo.viewmodel.SpecialViewModel
import com.hazelwick.demo.viewmodel.TillViewModel
import java.time.Duration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private suspend fun fixtureAs(role: Role, memberId: String? = null): Fixture =
        Fixture().also { it.repo.signIn(role, memberId) }

    // ---- sign in and app ----

    @Test fun signInListsSeededMembersAndStoresTheSession() = runTest {
        val f = Fixture()
        val prefs = InMemoryPrefsStore()
        val vm = SignInViewModel(f.repo, prefs)
        assertEquals(20, vm.state.value.members.size)
        assertFalse(vm.state.value.customerExpanded)
        vm.toggleCustomer()
        assertTrue(vm.state.value.customerExpanded)
        vm.continueAs(Role.Customer, "mem_001")
        assertEquals("Ava Demo", vm.state.value.done?.name)
        assertEquals("mem_001", prefs.prefs.value.session?.memberId)
    }

    @Test fun signInAsStaffAndOwnerPickTheDemoAccounts() = runTest {
        val f = Fixture()
        val prefs = InMemoryPrefsStore()
        val vm = SignInViewModel(f.repo, prefs)
        vm.continueAs(Role.Staff)
        assertEquals("Sam Stamper", vm.state.value.done?.name)
        vm.continueAs(Role.Owner)
        assertEquals("Olive Owner", vm.state.value.done?.name)
    }

    @Test fun appViewModelSignOutResetAndServerToggle() = runTest {
        val f = Fixture()
        val prefs = InMemoryPrefsStore()
        SignInViewModel(f.repo, prefs).continueAs(Role.Customer, "mem_001")
        val app = AppViewModel(f.repo, prefs)
        assertTrue(app.state.value.ready)
        assertEquals("mem_001", app.state.value.session?.memberId)
        assertFalse("server mode is off by default", app.state.value.useServer)
        assertEquals("Twelve stamps. One warm bun.", app.state.value.headline)

        val v0 = app.state.value.dataVersion
        app.resetDemo()
        assertEquals(v0 + 1, app.state.value.dataVersion)
        assertEquals("Demo data restored.", app.state.value.message)

        app.setUseServer(true)
        assertTrue(app.state.value.useServer)
        assertNull("toggling the server signs out", app.state.value.session)
        app.setUseServer(false)
        app.signOut()
        assertNull(app.state.value.session)
    }

    @Test fun appStartsFromAStoredSession() = runTest {
        val f = Fixture()
        val session = f.repo.signIn(Role.Customer, "mem_001")
        val prefs = InMemoryPrefsStore(Prefs(loaded = true, session = session))
        val fresh = Fixture(f.clock, f.persistence)
        val app = AppViewModel(fresh.repo, prefs)
        assertTrue(app.state.value.ready)
        assertEquals(7, fresh.repo.balance().currentStamps) // session was restored into the repository
    }

    // ---- card ----

    @Test fun cardShowsGreetingStampsAndOnlyActiveSpecials() = runTest {
        val f = fixtureAs(Role.Customer, "mem_001")
        val vm = CardViewModel(f.repo, f.clock)
        val s = vm.state.value
        assertFalse(s.loading)
        assertEquals("Ava", s.firstName)
        assertEquals(7, s.filled)
        assertFalse(s.rewardReady)
        assertEquals(3, s.specials.size)
        assertEquals(5, s.activity.size)
        assertTrue("spc_002" in s.claimedCodes)
    }

    @Test fun cardClaimOpensCodeSheetAndSecondClaimShowsFriendlyError() = runTest {
        val f = fixtureAs(Role.Customer, "mem_001")
        val vm = CardViewModel(f.repo, f.clock)
        val special = vm.state.value.specials.first { it.id == "spc_001" }
        vm.claim(special)
        val sheet = vm.state.value.sheet
        assertNotNull(sheet)
        assertTrue(sheet!!.code.code.startsWith("SP-"))
        assertEquals("Two for Tuesday", sheet.label)
        assertTrue("spc_001" in vm.state.value.claimedCodes)
        vm.dismissSheet()
        assertNull(vm.state.value.sheet)
        vm.claim(special)
        assertEquals("You have already claimed this special.", vm.state.value.notice?.text)
        vm.viewCode(special)
        assertEquals(sheet.code.code, vm.state.value.sheet?.code?.code)
    }

    @Test fun cardUnlocksAtAFullCard() = runTest {
        val f = fixtureAs(Role.Customer, "mem_002")
        val s = CardViewModel(f.repo, f.clock).state.value
        assertEquals(12, s.filled)
        assertTrue(s.rewardReady)
    }

    // ---- rewards ----

    @Test fun rewardsRedeemIsDisabledBelowAFullCard() = runTest {
        val f = fixtureAs(Role.Customer, "mem_001")
        val vm = RewardsViewModel(f.repo, f.clock)
        val s = vm.state.value
        assertEquals(7, s.balance.currentStamps)
        assertEquals(7, s.balance.totalEarned)
        assertFalse(s.canRedeem)
        assertEquals("5 more stamps to unlock your treat.", s.lockedHint)
        assertTrue("birthday month in the fixture", s.birthdayAvailable)
        vm.redeem()
        assertEquals("You need a full card to redeem.", vm.state.value.notice?.text)
    }

    @Test fun rewardsRedeemAtAFullCardShowsAnRdmCodeAndDropsStamps() = runTest {
        val f = fixtureAs(Role.Customer, "mem_002")
        val vm = RewardsViewModel(f.repo, f.clock)
        assertTrue(vm.state.value.canRedeem)
        vm.redeem()
        val s = vm.state.value
        assertTrue(s.sheet!!.code.code.startsWith("RDM-"))
        assertEquals("Free cinnamon bun", s.sheet.label)
        assertEquals(0, s.balance.currentStamps)
        assertFalse(s.canRedeem)
        assertEquals("12 more stamps to unlock your treat.", s.lockedHint)
        assertTrue(s.codes.any { it.code == s.sheet.code.code })
        // reopen from "Your codes"
        vm.dismissSheet()
        vm.showCode(s.codes.first { it.kind == "reward" })
        assertEquals("Free cinnamon bun", vm.state.value.sheet?.label)
    }

    @Test fun rewardsBirthdayTreatAppearsOnceThenHides() = runTest {
        val f = fixtureAs(Role.Customer, "mem_001")
        val vm = RewardsViewModel(f.repo, f.clock)
        assertTrue(vm.state.value.birthdayAvailable)
        vm.claimBirthday()
        assertTrue(vm.state.value.sheet!!.code.code.startsWith("BD-"))
        assertFalse(vm.state.value.birthdayAvailable)
        assertEquals("Birthday treat", vm.state.value.labels[vm.state.value.sheet!!.code.id])
    }

    @Test fun rewardsHistoryAndCodeTypesLoad() = runTest {
        val f = fixtureAs(Role.Customer, "mem_001")
        val s = RewardsViewModel(f.repo, f.clock).state.value
        assertTrue(s.history.size > 5)
        assertEquals("Free oat milk swap", s.labels["cod_146"])
    }

    // ---- special detail ----

    @Test fun specialDetailSignedInClaimAndViewCode() = runTest {
        val f = fixtureAs(Role.Customer, "mem_001")
        val vm = SpecialViewModel(f.repo, "spc_001", signedInAsCustomer = true)
        assertEquals("Active", vm.state.value.detail?.status?.label)
        assertNull(vm.state.value.claimedCode)
        vm.claim()
        assertNotNull(vm.state.value.claimedCode)
        assertNotNull(vm.state.value.sheet)
        vm.dismissSheet()
        vm.viewCode()
        assertEquals(vm.state.value.claimedCode?.code, vm.state.value.sheet?.code?.code)
    }

    @Test fun specialDetailWorksSignedOutAndShowsEndedStatus() = runTest {
        val f = Fixture() // nobody signed in: deep link case
        val live = SpecialViewModel(f.repo, "spc_001", signedInAsCustomer = false)
        assertEquals("Two for Tuesday", live.state.value.detail?.special?.title)
        assertFalse(live.state.value.signedIn)
        val ended = SpecialViewModel(f.repo, "spc_005", signedInAsCustomer = false)
        assertEquals("Ended", ended.state.value.detail?.status?.label)
        val upcoming = SpecialViewModel(f.repo, "spc_004", signedInAsCustomer = false)
        assertEquals("Not started", upcoming.state.value.detail?.status?.label)
        val missing = SpecialViewModel(f.repo, "nope", signedInAsCustomer = false)
        assertEquals("We could not find that code.", missing.state.value.notice?.text)
    }

    // ---- till ----

    @Test fun tillCreditsAStampAndAsksForConfirmationOnAQuickRepeat() = runTest {
        val f = fixtureAs(Role.Staff)
        val vm = TillViewModel(f.repo)
        vm.onQuery("204 227")
        vm.lookup()
        assertEquals("Ava Demo", vm.state.value.member?.member?.fullName)
        assertEquals("Credit stamp", vm.state.value.creditLabel)
        vm.credit()
        assertEquals(8, vm.state.value.member?.balance?.currentStamps)
        assertEquals(4, vm.state.value.member?.toNextTreat)
        assertFalse(vm.state.value.notice!!.isError)

        vm.credit()
        assertEquals(PendingConfirm.Credit, vm.state.value.confirm)
        vm.submitConfirm("   ")
        assertEquals(PendingConfirm.Credit, vm.state.value.confirm) // blank is ignored
        vm.submitConfirm("1234")
        assertNull(vm.state.value.confirm)
        assertEquals(9, vm.state.value.member?.balance?.currentStamps)
    }

    @Test fun tillQuantityStepperIsClampedAndRelabelsTheButton() = runTest {
        val f = fixtureAs(Role.Staff)
        val vm = TillViewModel(f.repo)
        vm.onQuery("204227"); vm.lookup()
        vm.setQty(3)
        assertEquals("Credit 3 stamps", vm.state.value.creditLabel)
        vm.setQty(99)
        assertEquals(10, vm.state.value.qty)
        vm.setQty(0)
        assertEquals(1, vm.state.value.qty)
        vm.setQty(2)
        vm.credit()
        assertEquals(9, vm.state.value.member?.balance?.currentStamps)
        assertEquals(1, vm.state.value.qty)
    }

    @Test fun tillUndoNeedsConfirmAndThenRemovesTheStamp() = runTest {
        val f = fixtureAs(Role.Staff)
        val vm = TillViewModel(f.repo)
        vm.onQuery("204227"); vm.lookup(); vm.credit()
        vm.undo()
        assertEquals(PendingConfirm.Undo, vm.state.value.confirm)
        vm.submitConfirm("1234")
        assertEquals(7, vm.state.value.member?.balance?.currentStamps)
        vm.undo("1234")
        assertEquals("There is no recent stamp to undo.", vm.state.value.notice?.text)
    }

    @Test fun tillRedeemsACodeOnceAndThenShowsAlreadyUsed() = runTest {
        val f = fixtureAs(Role.Staff)
        val vm = TillViewModel(f.repo)
        vm.onQuery("RDM-H4T9ZB"); vm.lookup()
        assertEquals("Free cinnamon bun", vm.state.value.codeHit?.label)
        vm.markRedeemed()
        assertEquals("Free cinnamon bun", vm.state.value.redeemed?.label)
        assertNotNull(vm.state.value.redeemed?.code?.redeemedAt)

        vm.reset()
        vm.onQuery("rdm-h4t9zb"); vm.lookup()
        assertTrue(vm.state.value.codeHit!!.redeemed)
        vm.markRedeemed()
        assertEquals("That code has already been used.", vm.state.value.notice?.text)
    }

    @Test fun tillShowsFriendlyNotFoundAndBlankInputMessages() = runTest {
        val f = fixtureAs(Role.Staff)
        val vm = TillViewModel(f.repo)
        vm.lookup()
        assertEquals("We could not find that code.", vm.state.value.notice?.text)
        vm.onQuery("999 999"); vm.lookup()
        assertEquals("We could not find that code.", vm.state.value.notice?.text)
        assertNull(vm.state.value.member)
    }

    @Test fun tillMessageAfterLongPauseDoesNotAskForConfirm() = runTest {
        val f = fixtureAs(Role.Staff)
        val vm = TillViewModel(f.repo)
        vm.onQuery("204227"); vm.lookup(); vm.credit()
        f.clock.advance(Duration.ofMinutes(3))
        vm.credit()
        assertNull(vm.state.value.confirm)
        assertEquals(9, vm.state.value.member?.balance?.currentStamps)
    }

    // ---- owner ----

    @Test fun ownerNumbersLoadForTheOwnerAndAreRefusedForStaff() = runTest {
        val owner = fixtureAs(Role.Owner)
        val n = OwnerViewModel(owner.repo).state.value.numbers
        assertEquals(20, n?.members)
        assertEquals(62, n?.stamps7d)
        assertEquals(2, n?.specialsRedeemed)

        val staff = fixtureAs(Role.Staff)
        val denied = OwnerViewModel(staff.repo).state.value
        assertNull(denied.numbers)
        assertEquals("That is not available for your role.", denied.notice?.text)
    }
}
