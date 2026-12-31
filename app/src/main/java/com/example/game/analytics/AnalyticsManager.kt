package com.example.game.analytics

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics

object AnalyticsManager {
    private var analytics: FirebaseAnalytics? = null

    fun init(context: Context) {
        if (analytics == null) {
            analytics = FirebaseAnalytics.getInstance(context.applicationContext)
        }
    }

    fun logLevelStart(level: Int) {
        analytics?.logEvent(
            FirebaseAnalytics.Event.LEVEL_START,
            Bundle().apply { putLong(FirebaseAnalytics.Param.LEVEL, level.toLong()) }
        )
    }

    fun logLevelEnd(level: Int, success: Boolean, score: Int) {
        analytics?.logEvent(
            FirebaseAnalytics.Event.LEVEL_END,
            Bundle().apply {
                putLong(FirebaseAnalytics.Param.LEVEL, level.toLong())
                putLong(FirebaseAnalytics.Param.SUCCESS, if (success) 1L else 0L)
                putLong(FirebaseAnalytics.Param.SCORE, score.toLong())
            }
        )
    }
}
