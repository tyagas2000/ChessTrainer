package com.chesstrainer.app

import android.content.Context
import com.chesstrainer.app.analysis.GameReviewEngine
import com.chesstrainer.app.audio.SoundAndHaptics
import com.chesstrainer.app.data.content.ChessContentDatabase
import com.chesstrainer.app.data.user.UserProgressDatabase
import com.chesstrainer.app.engine.UciEngineManager

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val contentDb: ChessContentDatabase by lazy { ChessContentDatabase.getInstance(appContext) }
    val userDb: UserProgressDatabase by lazy { UserProgressDatabase.getInstance(appContext) }
    val engineManager: UciEngineManager by lazy {
        UciEngineManager(appContext, userDb.userProgressDao())
    }
    val gameReviewEngine: GameReviewEngine by lazy {
        GameReviewEngine(engineManager, contentDb.openingDao())
    }
    val soundAndHaptics: SoundAndHaptics by lazy { SoundAndHaptics(appContext) }

    fun release() {
        engineManager.release()
    }
}
