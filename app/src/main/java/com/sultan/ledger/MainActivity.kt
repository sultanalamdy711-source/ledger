package com.sultan.ledger

import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sultan.ledger.ui.CustomerScreen
import com.sultan.ledger.ui.Emerald
import com.sultan.ledger.ui.HomeScreen
import com.sultan.ledger.ui.LedgerTheme
import com.sultan.ledger.ui.LockScreen
import com.sultan.ledger.ui.PageBg
import com.sultan.ledger.ui.ReportsScreen
import com.sultan.ledger.ui.SettingsScreen

class MainActivity : FragmentActivity() {
    private lateinit var appLock: AppLock
    private var locked by mutableStateOf(false)
    private var lockEnabled by mutableStateOf(false)
    private var stoppedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appLock = AppLock(this)
        lockEnabled = appLock.isEnabled()
        locked = lockEnabled
        enableEdgeToEdge()

        setContent {
            LedgerTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    // No screenshots / hidden recents preview while the lock is on
                    LaunchedEffect(lockEnabled) {
                        if (lockEnabled) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        }
                    }

                    if (locked) {
                        LockScreen(appLock) { locked = false }
                    } else {
                        AppContent()
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        stoppedAt = SystemClock.elapsedRealtime()
    }

    override fun onStart() {
        super.onStart()
        // Lock again if the app was in the background for more than 20 seconds
        if (stoppedAt != 0L && appLock.isEnabled() &&
            SystemClock.elapsedRealtime() - stoppedAt > 20_000L
        ) {
            locked = true
        }
    }

    @androidx.compose.runtime.Composable
    private fun AppContent() {
        val vm: LedgerViewModel = viewModel()
        var openId by rememberSaveable { mutableStateOf<Long?>(null) }
        var tab by rememberSaveable { mutableIntStateOf(0) }
        BackHandler(enabled = openId != null) { openId = null }
        val id = openId

        Column(Modifier.fillMaxSize().background(PageBg)) {
            Box(Modifier.weight(1f)) {
                if (id != null) {
                    CustomerScreen(vm, id) { openId = null }
                } else if (tab == 1) {
                    ReportsScreen(vm)
                } else if (tab == 2) {
                    SettingsScreen(vm, appLock) { lockEnabled = appLock.isEnabled() }
                } else {
                    HomeScreen(vm) { openId = it }
                }
            }
            if (id == null) {
                NavigationBar(containerColor = Color.White) {
                    val colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Emerald,
                        selectedTextColor = Emerald,
                        indicatorColor = Color(0xFFCCE7E4)
                    )
                    NavigationBarItem(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        icon = { Icon(Icons.Default.Person, contentDescription = null) },
                        label = { Text("العملاء") },
                        colors = colors
                    )
                    NavigationBarItem(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        icon = { Icon(Icons.Default.DateRange, contentDescription = null) },
                        label = { Text("التقارير") },
                        colors = colors
                    )
                    NavigationBarItem(
                        selected = tab == 2,
                        onClick = { tab = 2 },
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        label = { Text("الإعدادات") },
                        colors = colors
                    )
                }
            }
        }
    }
}
