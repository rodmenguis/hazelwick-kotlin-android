@file:UseSerializers(InstantSerializer::class)

package com.hazelwick.demo.model

import java.time.Instant
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

object InstantSerializer : KSerializer<Instant> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("Instant", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Instant) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): Instant = Instant.parse(decoder.decodeString())
}


@Serializable
data class Settings(
    val stampsPerCard: Int = 12,
    val maxStampsPerOrder: Int = 10,
    val rewardName: String = "Free cinnamon bun",
    val rewardDescription: String = "Redeem one free cinnamon bun at the counter.",
    val welcomeHeadline: String = "Twelve stamps. One warm bun.",
)

@Serializable
data class Member(
    val id: String,
    val fullName: String,
    val dateOfBirth: String,
    val email: String,
    val phone: String,
    val memberCode: String,
    val createdAt: Instant,
    val emailOptIn: Boolean = false,
    val deletedAt: Instant? = null,
    val birthdayThisMonth: Boolean = false,
) {
    val firstName: String get() = fullName.substringBefore(' ')
}

@Serializable
data class Staff(
    val id: String,
    val fullName: String,
    val workEmail: String,
    val role: String,
    val active: Boolean,
    val createdAt: Instant,
    val revokedAt: Instant? = null,
)

@Serializable
data class StampEvent(
    val id: String,
    val memberId: String,
    val staffId: String? = null,
    val kind: String,
    val delta: Int,
    val createdAt: Instant,
    val undoesEventId: String? = null,
)

@Serializable
data class Special(
    val id: String,
    val title: String,
    val description: String,
    val imagePath: String? = null,
    val startsAt: Instant? = null,
    val endsAt: Instant? = null,
    val active: Boolean,
    val createdAt: Instant,
)

@Serializable
data class Code(
    val id: String,
    val code: String,
    val kind: String,
    val memberId: String,
    val specialId: String? = null,
    val createdAt: Instant,
    val redeemedAt: Instant? = null,
    val redeemedByStaffId: String? = null,
)

@Serializable
data class SeedMeta(val brand: String = "", val anchor: Instant, val timezone: String = "America/Chicago", val version: Int = 1)

@Serializable
data class Seed(
    val meta: SeedMeta,
    val settings: Settings,
    val staff: List<Staff>,
    val members: List<Member>,
    val specials: List<Special>,
    val codes: List<Code>,
    val stampEvents: List<StampEvent>,
)

/** The persisted, rebased working copy of the seed. */
@Serializable
data class DemoData(
    val settings: Settings,
    val staff: List<Staff>,
    val members: List<Member>,
    val specials: List<Special>,
    val codes: List<Code>,
    val stampEvents: List<StampEvent>,
)

@Serializable
data class Balance(val currentStamps: Int, val totalEarned: Int, val rewardsAvailable: Int)

@Serializable
data class ActivityItem(val id: String, val kind: String, val title: String, val at: Instant, val delta: Int? = null)

@Serializable
data class MemberRef(val id: String, val fullName: String, val memberCode: String)

@Serializable
data class OwnerNumbers(
    val members: Int,
    val newThisWeek: Int,
    val active30d: Int,
    val stampsToday: Int,
    val stamps7d: Int,
    val stamps30d: Int,
    val rewardsRedeemed: Int,
    val birthdaysRedeemed: Int,
    val specialsRedeemed: Int,
)

enum class SpecialStatus(val label: String) {
    Active("Active"), Upcoming("Not started"), Ended("Ended"), Withdrawn("Withdrawn");

    companion object {
        fun fromApi(s: String?): SpecialStatus = when (s) {
            "active" -> Active
            "upcoming" -> Upcoming
            "ended" -> Ended
            else -> Withdrawn
        }
    }
}

data class SpecialDetail(val special: Special, val status: SpecialStatus)

enum class Role(val api: String) {
    Customer("customer"), Staff("staff"), Owner("owner");

    companion object {
        fun fromApi(s: String): Role = entries.first { it.api == s }
    }
}

@Serializable
data class Session(
    val role: String,
    val memberId: String? = null,
    val staffId: String? = null,
    val name: String = "",
    val token: String? = null,
) {
    val roleEnum: Role get() = Role.fromApi(role)
}

sealed interface LookupResult {
    data class MemberHit(
        val member: MemberRef,
        val balance: Balance,
        val stampsPerCard: Int,
        val maxStampsPerOrder: Int,
        val toNextTreat: Int,
    ) : LookupResult

    data class CodeHit(val code: Code, val label: String, val memberName: String, val redeemed: Boolean) : LookupResult
}

data class CreditResult(val balance: Balance, val eventIds: List<String>, val member: MemberRef)
data class UndoResult(val balance: Balance, val undoneEventId: String)
data class RedeemResult(val code: Code, val label: String, val memberName: String)
