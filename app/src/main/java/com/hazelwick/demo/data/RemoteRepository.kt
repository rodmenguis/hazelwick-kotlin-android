package com.hazelwick.demo.data

import com.hazelwick.demo.domain.AppError
import com.hazelwick.demo.domain.Rules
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
import com.hazelwick.demo.model.SpecialStatus
import com.hazelwick.demo.model.UndoResult
import java.io.IOException
import java.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@Serializable data class SessionRequest(val role: String, val memberId: String? = null, val staffId: String? = null)
@Serializable data class SessionResponse(val token: String, val role: String, val member: Member? = null, val staff: StaffRef? = null)
@Serializable data class StaffRef(val id: String, val fullName: String, val role: String)
@Serializable data class ClaimsResponse(val specialIds: List<String> = emptyList())
@Serializable data class StampsRequest(val memberCode: String, val qty: Int, val confirmCode: String? = null)
@Serializable data class StampsResponse(val balance: Balance, val eventIds: List<String>, val member: MemberRef)
@Serializable data class UndoRequest(val memberCode: String, val confirmCode: String? = null)
@Serializable data class UndoResponse(val balance: Balance, val undoneEventId: String)
@Serializable data class RedeemRequest(val code: String)
@Serializable data class RedeemResponse(val code: Code, val label: String, val memberName: String)
@Serializable data class ApiErrorBody(val error: String = "", val message: String = "")

/** The endpoints of API.md used by the seven MVP screens. */
interface PantryApi {
    @GET("api/settings") suspend fun settings(): Settings
    @GET("api/specials") suspend fun specials(): List<Special>
    @GET("api/specials/{id}") suspend fun special(@Path("id") id: String): JsonObject
    @GET("api/demo/members") suspend fun demoMembers(): List<MemberRef>
    @POST("api/session") suspend fun session(@Body body: SessionRequest): SessionResponse
    @POST("api/demo/reset") suspend fun reset(): JsonObject
    @GET("api/me") suspend fun me(): Member
    @GET("api/me/balance") suspend fun balance(): Balance
    @GET("api/me/activity") suspend fun activity(@Query("limit") limit: Int): List<ActivityItem>
    @GET("api/me/codes") suspend fun codes(): List<Code>
    @GET("api/me/claims") suspend fun claims(): ClaimsResponse
    @POST("api/me/rewards/redeem") suspend fun redeemReward(): Code
    @POST("api/me/birthday") suspend fun birthday(): Code
    @POST("api/specials/{id}/claim") suspend fun claim(@Path("id") id: String): Code
    @GET("api/till/lookup") suspend fun lookup(@Query("code") code: String): JsonObject
    @POST("api/till/stamps") suspend fun stamps(@Body body: StampsRequest): StampsResponse
    @POST("api/till/undo") suspend fun undo(@Body body: UndoRequest): UndoResponse
    @POST("api/till/redeem") suspend fun redeem(@Body body: RedeemRequest): RedeemResponse
    @GET("api/owner/numbers") suspend fun owner(): OwnerNumbers
}

/**
 * Talks to the Next.js server described in API.md. Only used when "Use server"
 * is on, so with the default setting this class makes no network call at all.
 */
class RemoteRepository(
    private val baseUrl: () -> String,
    private val clock: () -> Instant = { Instant.now() },
) : Repository {

    @Volatile private var session: Session? = null
    private var built: Pair<String, PantryApi>? = null

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .addInterceptor(Interceptor { chain ->
            val token = session?.token
            val req = if (token != null) chain.request().newBuilder().header("Authorization", "Bearer $token").build() else chain.request()
            chain.proceed(req)
        })
        .build()

    @Synchronized
    private fun api(): PantryApi {
        val url = baseUrl().trim().let { if (it.endsWith("/")) it else "$it/" }
        built?.let { if (it.first == url) return it.second }
        val retrofit = try {
            Retrofit.Builder().baseUrl(url).client(client)
                .addConverterFactory(AppJson.asConverterFactory("application/json".toMediaType()))
                .build()
        } catch (e: IllegalArgumentException) {
            throw AppError("NETWORK")
        }
        return retrofit.create(PantryApi::class.java).also { built = url to it }
    }

    private suspend fun <T> call(block: suspend PantryApi.() -> T): T = try {
        api().block()
    } catch (e: HttpException) {
        val body = runCatching { AppJson.decodeFromString<ApiErrorBody>(e.response()?.errorBody()?.string().orEmpty()) }.getOrNull()
        val token = body?.error?.takeIf { it.isNotBlank() } ?: when (e.code()) { 401 -> "UNAUTHORIZED"; 403 -> "FORBIDDEN"; 404 -> "NOT_FOUND"; 429 -> "RATE_LIMITED"; else -> "INVALID_INPUT" }
        throw if (body != null && body.message.isNotBlank()) AppError(token, body.message) else AppError(token)
    } catch (e: IOException) {
        throw AppError("NETWORK")
    }

    override fun restore(session: Session?) { this.session = session }

    override suspend fun signIn(role: Role, memberId: String?): Session {
        val res = call { session(SessionRequest(role.api, memberId = memberId)) }
        val s = Session(
            role = res.role,
            memberId = res.member?.id,
            staffId = res.staff?.id,
            name = res.member?.fullName ?: res.staff?.fullName.orEmpty(),
            token = res.token,
        )
        session = s
        return s
    }

    override suspend fun settings(): Settings = call { settings() }
    override suspend fun demoMembers(): List<MemberRef> = call { demoMembers() }
    override suspend fun activeSpecials(): List<Special> = call { specials() }

    override suspend fun special(id: String): SpecialDetail {
        val obj = call { special(id) }
        val special = AppJson.decodeFromJsonElement(Special.serializer(), obj)
        return SpecialDetail(special, SpecialStatus.fromApi(obj["status"]?.jsonPrimitive?.content))
    }

    override suspend fun me(): Member = call { me() }
    override suspend fun balance(): Balance = call { balance() }
    override suspend fun activity(limit: Int): List<ActivityItem> = call { activity(limit) }
    override suspend fun codes(): List<Code> = call { codes() }
    override suspend fun claimedSpecialIds(): Set<String> = call { claims() }.specialIds.toSet()

    override suspend fun birthdayAvailable(): Boolean = Rules.birthdayAvailable(me(), codes(), clock())

    override suspend fun redeemReward(): Code = call { redeemReward() }
    override suspend fun claimBirthday(): Code = call { birthday() }
    override suspend fun claimSpecial(id: String): Code = call { claim(id) }

    override suspend fun lookup(code: String): LookupResult {
        val obj = call { lookup(code) }
        return if (obj["type"]?.jsonPrimitive?.content == "code") {
            LookupResult.CodeHit(
                AppJson.decodeFromJsonElement(Code.serializer(), obj.getValue("code")),
                obj.getValue("label").jsonPrimitive.content,
                obj.getValue("memberName").jsonPrimitive.content,
                obj["redeemed"]?.jsonPrimitive?.content == "true",
            )
        } else {
            LookupResult.MemberHit(
                AppJson.decodeFromJsonElement(MemberRef.serializer(), obj.getValue("member")),
                AppJson.decodeFromJsonElement(Balance.serializer(), obj.getValue("balance")),
                obj.getValue("stampsPerCard").jsonPrimitive.content.toInt(),
                obj.getValue("maxStampsPerOrder").jsonPrimitive.content.toInt(),
                obj.getValue("toNextTreat").jsonPrimitive.content.toInt(),
            )
        }
    }

    override suspend fun creditStamps(memberCode: String, qty: Int, confirmCode: String?): CreditResult {
        val r = call { stamps(StampsRequest(memberCode, qty, confirmCode)) }
        return CreditResult(r.balance, r.eventIds, r.member)
    }

    override suspend fun undoStamp(memberCode: String, confirmCode: String?): UndoResult {
        val r = call { undo(UndoRequest(memberCode, confirmCode)) }
        return UndoResult(r.balance, r.undoneEventId)
    }

    override suspend fun redeemCode(code: String): RedeemResult {
        val r = call { redeem(RedeemRequest(code)) }
        return RedeemResult(r.code, r.label, r.memberName)
    }

    override suspend fun ownerNumbers(): OwnerNumbers = call { owner() }
    override suspend fun resetDemo() { call { reset() } }
}
