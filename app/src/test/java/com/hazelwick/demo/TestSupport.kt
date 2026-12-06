package com.hazelwick.demo

import com.hazelwick.demo.data.InMemoryPersistence
import com.hazelwick.demo.data.LocalRepository
import com.hazelwick.demo.domain.AppError
import java.io.File
import java.time.Duration
import java.time.Instant
import kotlin.random.Random

/** The seed's own anchor, so a clock set here means "no timestamp shift". */
val ANCHOR: Instant = Instant.parse("2026-12-06T18:00:00Z")

fun seedText(): String = File("src/main/assets/seed.json").readText()

class TestClock(var now: Instant = ANCHOR) : () -> Instant {
    override fun invoke(): Instant = now
    fun advance(d: Duration) { now = now.plus(d) }
}

class Fixture(
    val clock: TestClock = TestClock(),
    val persistence: InMemoryPersistence = InMemoryPersistence(),
) {
    val repo = LocalRepository({ seedText() }, persistence, clock, Random(42))

    fun another() = LocalRepository({ seedText() }, persistence, clock, Random(7))
}

/** Runs [block] and returns the SPEC token of the AppError it throws (fails if it does not throw). */
suspend fun errorToken(block: suspend () -> Unit): String {
    try {
        block()
    } catch (e: AppError) {
        return e.token
    }
    throw AssertionError("Expected an AppError but the call succeeded")
}
