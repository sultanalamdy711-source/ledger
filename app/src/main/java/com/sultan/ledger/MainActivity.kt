package com.sultan.ledger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sultan.ledger.ui.CustomerScreen
import com.sultan.ledger.ui.HomeScreen
import com.sultan.ledger.ui.LedgerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LedgerTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val vm: LedgerViewModel = viewModel()
                    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
                    BackHandler(enabled = openId != null) { openId = null }
                    val id = openId
                    if (id == null) {
                        HomeScreen(vm) { openId = it }
                    } else {
                        CustomerScreen(vm, id) { openId = null }
                    }
                }
            }
        }
    }
}
