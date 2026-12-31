package com.lifeos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeos.core.designsystem.LifeOsTheme
import com.lifeos.core.navigation.LifeOsNavigation
import com.lifeos.data.repository.SettingsStore
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var settings: SettingsStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val light by settings.lightTheme.collectAsStateWithLifecycle(false)
            LifeOsTheme(light) { LifeOsNavigation() }
        }
    }
}
