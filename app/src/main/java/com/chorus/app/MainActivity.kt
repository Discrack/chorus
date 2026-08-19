package com.chorus.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chorus.app.ui.discover.ChorusViewModel
import com.chorus.app.ui.discover.FeedScreen
import com.chorus.app.ui.discover.NavTab
import com.chorus.app.ui.discover.Screen
import com.chorus.app.ui.discover.ViewMode
import com.chorus.app.ui.main.MainScaffold
import com.chorus.app.ui.onboarding.OnboardingScreen
import com.chorus.app.ui.theme.ChorusInk
import com.chorus.app.ui.theme.ChorusPink
import com.chorus.app.ui.theme.ChorusTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ChorusTheme {
                val vm: ChorusViewModel = viewModel()
                val screen by vm.screen.collectAsStateWithLifecycle()
                val mode by vm.viewMode.collectAsStateWithLifecycle()
                val nav by vm.nav.collectAsStateWithLifecycle()

                // Back mundur selangkah demi selangkah: dari mode swipe balik ke
                // list, dari tab lain balik ke Home, baru setelah itu nutup app.
                BackHandler(enabled = screen == Screen.MAIN && mode == ViewMode.SWIPE) {
                    vm.setViewMode(ViewMode.LIST)
                }
                BackHandler(
                    enabled = screen == Screen.MAIN && mode == ViewMode.LIST && nav != NavTab.HOME
                ) {
                    vm.setNav(NavTab.HOME)
                }

                // Audio berhenti pas app ditinggal, lanjut pas dibuka lagi.
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_STOP -> vm.onAppBackground()
                            Lifecycle.Event.ON_START -> vm.onAppForeground()
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                // Surface, bukan Box. Di Material3 warna teks default diambil
                // dari LocalContentColor, dan di luar Surface nilainya hitam —
                // itu yang bikin judul lagu sempet gak keliatan di background gelap.
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = ChorusInk,
                    contentColor = Color.White,
                ) {
                    Box(Modifier.fillMaxSize()) {
                        when (screen) {
                            Screen.LOADING ->
                                CircularProgressIndicator(
                                    modifier = Modifier.align(Alignment.Center),
                                    color = ChorusPink,
                                )
                            Screen.ONBOARDING -> OnboardingScreen(vm)
                            Screen.MAIN -> when (mode) {
                                ViewMode.LIST -> MainScaffold(vm)
                                ViewMode.SWIPE -> FeedScreen(vm)
                            }
                        }
                    }
                }
            }
        }
    }
}
