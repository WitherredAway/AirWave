package com.witherredaway.airwave

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.witherredaway.airwave.data.PresetRepository
import com.witherredaway.airwave.model.WaveConfig
import com.witherredaway.airwave.ui.SetupScreen
import com.witherredaway.airwave.ui.TutorialOverlay
import com.witherredaway.airwave.ui.WaveScreen
import com.witherredaway.airwave.ui.theme.AirWaveTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AirWaveTheme {
                AirWaveApp()
            }
        }
    }
}

@Composable
private fun AirWaveApp() {
    val context = LocalContext.current
    val repository = remember(context) { PresetRepository(context.applicationContext) }
    val scope = rememberCoroutineScope()

    val savedConfig by repository.lastConfigFlow.collectAsState(initial = WaveConfig())
    val presets by repository.presetsFlow.collectAsState(initial = PresetRepository.defaultPresets())
    val hasSeenTutorial by repository.hasSeenTutorialFlow.collectAsState(initial = null)

    var activeConfig by remember { mutableStateOf<WaveConfig?>(null) }
    val currentConfig = activeConfig ?: savedConfig
    var isWaving by rememberSaveable { mutableStateOf(false) }
    var manualTutorialOpen by rememberSaveable { mutableStateOf(false) }
    var dismissedInitialTutorial by rememberSaveable { mutableStateOf(false) }

    val showTutorial = manualTutorialOpen || (hasSeenTutorial == false && !dismissedInitialTutorial)

    when {
        isWaving -> {
            BackHandler { isWaving = false }
            WaveScreen(
                config = currentConfig,
                onExit = { isWaving = false }
            )
        }
        showTutorial -> {
            BackHandler {
                manualTutorialOpen = false
                dismissedInitialTutorial = true
                scope.launch { repository.markTutorialSeen() }
            }
            TutorialOverlay(
                onDismiss = {
                    manualTutorialOpen = false
                    dismissedInitialTutorial = true
                    scope.launch { repository.markTutorialSeen() }
                },
                onTryMirrorTest = {
                    val mirrorConfig = currentConfig.copy(mirrorMode = true)
                    activeConfig = mirrorConfig
                    manualTutorialOpen = false
                    dismissedInitialTutorial = true
                    scope.launch {
                        repository.saveLastConfig(mirrorConfig)
                        repository.markTutorialSeen()
                    }
                    isWaving = true
                }
            )
        }
        else -> {
            SetupScreen(
                config = currentConfig,
                presets = presets,
                onConfigChange = { updated ->
                    activeConfig = updated
                    scope.launch { repository.saveLastConfig(updated) }
                },
                onSavePreset = { name ->
                    scope.launch { repository.addPreset(name, currentConfig) }
                },
                onDeletePreset = { id ->
                    scope.launch { repository.deletePreset(id) }
                },
                onResetPresets = {
                    scope.launch { repository.resetPresets() }
                },
                onOpenTutorial = { manualTutorialOpen = true },
                onLaunchWave = { isWaving = true }
            )
        }
    }
}
