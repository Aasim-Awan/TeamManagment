package com.teamfund.manager.core.util

import android.util.Log

/**
 * The one log for the whole app flow, kept in release builds. Logcat filter: `tag=:SquadTally`.
 * Never log names, phone numbers, accounts, amounts or notes.
 */
object AppLog {
    private const val TAG = "SquadTally"

    fun i(message: String) { Log.i(TAG, message) }

    /** Only the kind of [error] is written: its message can hold a file name or a record. */
    fun w(message: String, error: Throwable? = null) {
        Log.w(TAG, if (error == null) message else "$message: ${error.javaClass.simpleName}")
    }
}
