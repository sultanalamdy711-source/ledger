package com.sultan.ledger.ui

import android.Manifest
import android.net.Uri
import android.os.Build
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sultan.ledger.AppLock
import com.sultan.ledger.LedgerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: LedgerViewModel, lock: AppLock, onSecurityChanged: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currency by vm.currency.collectAsStateWithLifecycle()
    val countryCode by vm.countryCode.collectAsStateWithLifecycle()

    var cur by remember(currency) { mutableStateOf(currency) }
    var cc by remember(countryCode) { mutableStateOf(countryCode) }
    var pendingRestore by remember { mutableStateOf<Uri?>(null) }

    val shopName by vm.shopName.collectAsStateWithLifecycle()
    val notifyEnabled by vm.notifyEnabled.collectAsStateWithLifecycle()
    var shop by remember(shopName) { mutableStateOf(shopName) }

    var lockOn by remember { mutableStateOf(lock.isEnabled()) }
    var bioOn by remember { mutableStateOf(lock.biometricEnabled()) }
    // null = no PIN screen; otherwise which flow is running
    var pinFlow by remember { mutableStateOf<String?>(null) }
    val bioAvailable = remember { canUseBiometric(context) }

    val notifyPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            vm.setNotify(true)
        } else {
            Toast.makeText(context, "لم يُسمح بالإشعارات", Toast.LENGTH_LONG).show()
        }
    }

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = vm.exportJson()
                val ok = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use {
                            it.write(text.toByteArray(Charsets.UTF_8))
                        }
                        true
                    } catch (e: Exception) {
                        false
                    }
                }
                Toast.makeText(
                    context,
                    if (ok) "تم حفظ النسخة الاحتياطية" else "تعذّر حفظ الملف",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) pendingRestore = uri
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp),
        topBar = {
            TopAppBar(
                title = { Text("الإعدادات", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsCard("عام") {
                OutlinedTextField(
                    value = cur,
                    onValueChange = { cur = it },
                    label = { Text("رمز العملة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cc,
                    onValueChange = { cc = normalizeDigits(it) },
                    label = { Text("مفتاح الدولة (للواتساب)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        vm.saveSettings(cur, cc)
                        Toast.makeText(context, "تم الحفظ", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("حفظ") }
            }

            SettingsCard("المحل") {
                OutlinedTextField(
                    value = shop,
                    onValueChange = { shop = it },
                    label = { Text("اسم المحل (يظهر في الكشف والسند)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        vm.saveShopName(shop)
                        Toast.makeText(context, "تم الحفظ", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("حفظ الاسم") }
            }

            SettingsCard("الأمان") {
                SwitchRow("قفل التطبيق برمز", lockOn) { wantOn ->
                    pinFlow = if (wantOn) "setup" else "disable"
                }
                if (lockOn) {
                    OutlinedButton(
                        onClick = { pinFlow = "change_verify" },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("تغيير الرمز") }
                    if (bioAvailable) {
                        SwitchRow("الفتح بالبصمة", bioOn) { on ->
                            lock.setBiometric(on)
                            bioOn = on
                        }
                    }
                    Text(
                        "عند تفعيل القفل تُمنع لقطات الشاشة، ويُقفل التطبيق تلقائيًا بعد الخروج منه.",
                        color = Dim,
                        fontSize = 12.sp
                    )
                }
            }

            SettingsCard("التنبيهات") {
                SwitchRow("تنبيه يومي بالمستحقات (9 صباحًا)", notifyEnabled) { on ->
                    if (on) {
                        val needsPermission = Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                            PackageManager.PERMISSION_GRANTED
                        if (needsPermission) {
                            notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            vm.setNotify(true)
                        }
                    } else {
                        vm.setNotify(false)
                    }
                }
                Text(
                    "يُرسل إشعارًا بعدد من يستحق سداده اليوم والمتأخرين، بدون ذكر الأسماء.",
                    color = Dim,
                    fontSize = 12.sp
                )
            }

            SettingsCard("النسخ الاحتياطي") {
                Text(
                    "احفظ نسخة من كل بياناتك في ملف تختار مكانه (الجوال أو Drive). عند الاستعادة تُستبدل البيانات الحالية.",
                    color = Dim,
                    fontSize = 13.sp
                )
                Button(
                    onClick = { backupLauncher.launch("ledger-backup.json") },
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("حفظ نسخة احتياطية") }
                OutlinedButton(
                    onClick = { restoreLauncher.launch(arrayOf("application/json", "*/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("استعادة من نسخة") }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                "دفتر الديون  ·  الإصدار 0.3",
                color = Dim,
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    when (pinFlow) {
        "setup" -> PinDialog(
            mode = PinMode.SETUP,
            lock = lock,
            onDone = {
                pinFlow = null
                lockOn = true
                onSecurityChanged()
            },
            onCancel = { pinFlow = null }
        )
        "disable" -> PinDialog(
            mode = PinMode.VERIFY,
            lock = lock,
            onDone = {
                lock.disable()
                pinFlow = null
                lockOn = false
                bioOn = false
                onSecurityChanged()
            },
            onCancel = { pinFlow = null }
        )
        "change_verify" -> PinDialog(
            mode = PinMode.VERIFY,
            lock = lock,
            onDone = { pinFlow = "change_setup" },
            onCancel = { pinFlow = null }
        )
        "change_setup" -> PinDialog(
            mode = PinMode.SETUP,
            lock = lock,
            onDone = {
                pinFlow = null
                onSecurityChanged()
            },
            onCancel = { pinFlow = null }
        )
    }

    pendingRestore?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("استعادة النسخة؟") },
            text = { Text("ستُحذف البيانات الحالية وتُستبدل ببيانات الملف.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestore = null
                    scope.launch {
                        val text = withContext(Dispatchers.IO) {
                            try {
                                context.contentResolver.openInputStream(uri)?.use {
                                    it.readBytes().toString(Charsets.UTF_8)
                                }
                            } catch (e: Exception) {
                                null
                            }
                        }
                        val ok = text != null && vm.importJson(text)
                        Toast.makeText(
                            context,
                            if (ok) "تمت الاستعادة" else "الملف غير صالح",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }) { Text("استعادة", color = DebtRed) }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text("إلغاء") } }
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f), fontSize = 15.sp)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Emerald)
        )
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            content()
        }
    }
}
