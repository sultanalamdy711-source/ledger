package com.sultan.ledger.ui

import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.sultan.ledger.AppLock

fun canUseBiometric(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < 28) return false
    val result = BiometricManager.from(context)
        .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
    return result == BiometricManager.BIOMETRIC_SUCCESS
}

fun showBiometric(activity: FragmentActivity, onSuccess: () -> Unit) {
    val executor = ContextCompat.getMainExecutor(activity)
    val prompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            onSuccess()
        }
    })
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle("دفتر الديون")
        .setSubtitle("افتح التطبيق بالبصمة")
        .setNegativeButtonText("استخدام الرمز")
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
        .build()
    prompt.authenticate(info)
}

@Composable
fun PinPad(
    title: String,
    subtitle: String?,
    error: String?,
    onPin: (String) -> Unit,
    onBiometric: (() -> Unit)?
) {
    var pin by remember { mutableStateOf("") }

    LaunchedEffect(pin) {
        if (pin.length == 4) {
            onPin(pin)
            pin = ""
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Lock, contentDescription = null, tint = Emerald, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(16.dp))
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        if (subtitle != null) {
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = Dim, fontSize = 14.sp)
        }
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            for (i in 0 until 4) {
                Box(
                    Modifier
                        .size(16.dp)
                        .background(if (i < pin.length) Emerald else Color(0xFFD1D5DB), CircleShape)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(error ?: "", color = DebtRed, fontSize = 13.sp, modifier = Modifier.height(20.dp))
        Spacer(Modifier.height(16.dp))

        // The keypad always reads left-to-right (1 2 3 / 4 5 6 / 7 8 9)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))
                for (row in rows) {
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        for (digit in row) {
                            KeyButton(digit, 24) { if (pin.length < 4) pin += digit }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    if (onBiometric != null) {
                        KeyButton("بصمة", 13) { onBiometric() }
                    } else {
                        Spacer(Modifier.size(72.dp))
                    }
                    KeyButton("0", 24) { if (pin.length < 4) pin += "0" }
                    KeyButton("⌫", 22) { if (pin.isNotEmpty()) pin = pin.dropLast(1) }
                }
            }
        }
    }
}

@Composable
private fun KeyButton(label: String, textSize: Int, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(Color.White)
            .border(1.dp, Color(0xFFE5E7EB), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = textSize.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun LockScreen(lock: AppLock, onUnlocked: () -> Unit) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    var error by remember { mutableStateOf<String?>(null) }
    val bio = remember { lock.biometricEnabled() && canUseBiometric(context) }

    LaunchedEffect(Unit) {
        if (bio && activity != null) {
            showBiometric(activity, onUnlocked)
        }
    }

    Box(Modifier.fillMaxSize().background(PageBg)) {
        PinPad(
            title = "أدخل الرمز",
            subtitle = "دفتر الديون",
            error = error,
            onPin = { pin ->
                if (lock.verify(pin)) {
                    error = null
                    onUnlocked()
                } else {
                    val secs = lock.lockoutSeconds()
                    error = if (secs > 0) "محاولات كثيرة، انتظر $secs ثانية" else "الرمز غير صحيح"
                }
            },
            onBiometric = if (bio && activity != null) {
                { showBiometric(activity, onUnlocked) }
            } else {
                null
            }
        )
    }
}

enum class PinMode { SETUP, VERIFY }

// Full-screen PIN entry used from Settings: set a new PIN (enter twice) or verify the current one
@Composable
fun PinDialog(mode: PinMode, lock: AppLock, onDone: () -> Unit, onCancel: () -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    var first by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(Modifier.fillMaxSize().background(PageBg)) {
            PinPad(
                title = when {
                    mode == PinMode.VERIFY -> "أدخل الرمز الحالي"
                    step == 0 -> "اختر رمزًا من 4 أرقام"
                    else -> "أعد إدخال الرمز"
                },
                subtitle = null,
                error = error,
                onPin = { pin ->
                    if (mode == PinMode.VERIFY) {
                        if (lock.verify(pin)) {
                            onDone()
                        } else {
                            val secs = lock.lockoutSeconds()
                            error = if (secs > 0) "محاولات كثيرة، انتظر $secs ثانية" else "الرمز غير صحيح"
                        }
                    } else if (step == 0) {
                        first = pin
                        step = 1
                        error = null
                    } else if (pin == first) {
                        lock.setPin(pin)
                        onDone()
                    } else {
                        error = "الرمزان غير متطابقين"
                        step = 0
                    }
                },
                onBiometric = null
            )
            TextButton(
                onClick = onCancel,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(16.dp)
            ) { Text("إلغاء") }
        }
    }
}
