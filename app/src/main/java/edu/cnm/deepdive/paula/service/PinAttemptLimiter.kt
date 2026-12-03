package edu.cnm.deepdive.paula.service

import android.content.Context
import android.content.SharedPreferences

object PinAttemptLimiter {

    const val MAX_ATTEMPTS: Int = 5
    const val LOCKOUT_DURATION_MS: Long = 30_000L
    const val PREF_NAME: String = "paula_pin_attempts"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getRemainingLockoutSeconds(
        context: Context,
        key: String,
        nowMs: Long = System.currentTimeMillis()
    ): Int = synchronized(this) {
        val remaining = prefs(context).getLong("${key}_lockout_until", 0L) - nowMs
        if (remaining <= 0L) 0 else ((remaining + 999L) / 1000L).toInt()
    }

    fun recordFailure(
        context: Context,
        key: String,
        nowMs: Long = System.currentTimeMillis()
    ): FailureResult = synchronized(this) {
        val sp = prefs(context)
        val existingRemaining = getRemainingLockoutSeconds(context, key, nowMs)
        if (existingRemaining > 0) {
            return@synchronized FailureResult(MAX_ATTEMPTS, MAX_ATTEMPTS, existingRemaining)
        }
        val attempts = sp.getInt("${key}_failed", 0) + 1
        val editor = sp.edit()
        val lockedOutSeconds = if (attempts >= MAX_ATTEMPTS) {
            editor.putLong("${key}_lockout_until", nowMs + LOCKOUT_DURATION_MS)
            editor.remove("${key}_failed")
            (LOCKOUT_DURATION_MS / 1000L).toInt()
        } else {
            editor.putInt("${key}_failed", attempts)
            0
        }
        editor.apply()
        FailureResult(attempts, MAX_ATTEMPTS, lockedOutSeconds)
    }

    fun reset(context: Context, key: String) = synchronized(this) {
        prefs(context).edit()
            .remove("${key}_failed")
            .remove("${key}_lockout_until")
            .apply()
    }

    data class FailureResult(val attempts: Int, val maxAttempts: Int, val lockedOutSeconds: Int)
}