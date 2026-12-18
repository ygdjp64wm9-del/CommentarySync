package com.example.commentarysync

import kotlin.math.abs

class SyncController(
    private val lockToleranceMs: Double = 30.0
) {
    sealed class Action {
        object Locked : Action()
        data class DelayCommentary(val ms: Double) : Action()
        data class NeedMoreTimeshift(val ms: Double) : Action()
        object Unreliable : Action()
    }

    fun decide(result: DelayResult?): Action {
        if (result == null) return Action.Unreliable

        val lag = result.lagMs
        return when {
            abs(lag) <= lockToleranceMs -> Action.Locked
            lag > 0 -> Action.DelayCommentary(lag)
            else -> Action.NeedMoreTimeshift(abs(lag))
        }
    }
}
