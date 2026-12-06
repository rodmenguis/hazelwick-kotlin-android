package com.hazelwick.demo.domain

object Errors {
    val messages: Map<String, String> = mapOf(
        "NOT_ENOUGH_STAMPS" to "You need a full card to redeem.",
        "NOT_BIRTHDAY_MONTH" to "Your birthday treat is only available in your birthday month.",
        "ALREADY_CLAIMED_THIS_YEAR" to "You have already had this year's birthday treat.",
        "SPECIAL_NOT_ACTIVE" to "This special is not running right now.",
        "ALREADY_CLAIMED" to "You have already claimed this special.",
        "NOT_FOUND" to "We could not find that code.",
        "CONFIRM_REQUIRED" to "This member was stamped a moment ago. Enter your code to confirm.",
        "NOTHING_TO_UNDO" to "There is no recent stamp to undo.",
        "ALREADY_REDEEMED" to "That code has already been used.",
        "SPECIAL_ENDED" to "That special has ended.",
        "RATE_LIMITED" to "Slow down a little and try again.",
        "LOCKED" to "Too many wrong codes. Try again in 15 minutes.",
        "UNAUTHORIZED" to "Please sign in again.",
        "FORBIDDEN" to "That is not available for your role.",
        "INVALID_INPUT" to "Please check what you entered.",
        "NETWORK" to "We could not reach the server. Check the address in demo settings.",
    )

    fun messageFor(token: String): String = messages[token] ?: "Something went wrong. Please try again."
}

/** A business-rule or transport failure carrying a token from SPEC 4.8. */
class AppError(val token: String, message: String = Errors.messageFor(token)) : Exception(message)
