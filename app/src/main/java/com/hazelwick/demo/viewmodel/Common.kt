package com.hazelwick.demo.viewmodel

import com.hazelwick.demo.domain.AppError
import kotlin.coroutines.cancellation.CancellationException

data class Notice(val text: String, val isError: Boolean = true)

/** Runs [block], turning failures into a [Result] but never swallowing coroutine cancellation. */
suspend fun <T> attempt(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}

fun Throwable.friendly(): String =
    if (this is AppError) message ?: "Something went wrong. Please try again." else "Something went wrong. Please try again."

fun Throwable.token(): String? = (this as? AppError)?.token
