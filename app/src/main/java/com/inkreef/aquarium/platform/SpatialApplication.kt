package com.inkreef.aquarium.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.inkreef.aquarium.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
