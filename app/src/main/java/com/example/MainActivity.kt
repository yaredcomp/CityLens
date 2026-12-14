package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.data.remote.ai.configureAppCheck
import com.example.presentation.navigation.CityLensApp
import dagger.hilt.android.AndroidEntryPoint

/**
 * Main activity for CityLens.
 * Initializes Firebase App Check synchronously with the launch intent before
 * enabling edge-to-edge rendering or instantiating ViewModels.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Must execute prior to setContent or any Firebase AI / ViewModel operation.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            CityLensApp()
        }
    }
}
