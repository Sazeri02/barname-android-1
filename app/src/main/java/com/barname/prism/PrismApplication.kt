package com.barname.prism

import android.app.Application
import android.content.Context
import com.barname.prism.audio.NativeSynth
import com.barname.prism.model.SynthController
import com.barname.prism.ui.play.PlayField

/** Holds the engine and instrument state so they outlive activity recreation. */
class PrismApplication : Application() {
    val engine by lazy { NativeSynth() }
    val controller by lazy {
        SynthController(engine, getSharedPreferences("prism", Context.MODE_PRIVATE))
    }
    val field by lazy { PlayField(engine) }
}
