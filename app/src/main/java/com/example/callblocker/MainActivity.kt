package com.example.callblocker

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.ContactsContract
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import org.json.JSONArray
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { BlockerScreen() } }
    }
}

private data class GlowParticle(val angle: Float, val speed: Float, val radius: Float, val phase: Float)
private data class CallRecord(val number: String, val name: String, val time: String, val blocked: Boolean)

private fun lookupContactName(context: Context, number: String): String? {
    if (number.isBlank() || number == "Скрытый номер" || number == "Hidden number") return null
    return try {
        val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        context.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    } catch (e: Exception) { null }
}

private data class Strings(
    val on: String, val off: String, val callLog: String, val incomingLog: String,
    val noCalls: String, val blocked: String, val allowed: String, val close: String,
    val clear: String, val totalCalls: String, val addContact: String, val block: String,
    val unblock: String, val done: String, val settings: String, val notifyLabel: String,
    val langLabel: String, val about: String, val appDesc: String, val curVer: String,
    val pressCheck: String, val checking: String, val upToDate: String, val checkBtn: String,
    val installBtn: String, val newVerAvail: String, val downloading: String,
    val laterBtn: String, val sysStatus: String, val roleOk: String, val contactsOk: String,
    val batteryOk: String, val fixBtn: String, val appSettingsBtn: String
)

private fun getStrings(lang: String) = if (lang == "en") Strings(
    on = "ON", off = "OFF", callLog = "Call Log", incomingLog = "Incoming Calls",
    noCalls = "No calls recorded yet.", blocked = "Blocked", allowed = "Allowed", close = "Close",
    clear = "Clear", totalCalls = "Total calls from number", addContact = "Add to Contacts",
    block = "Block", unblock = "Remove from Blacklist", done = "Done", settings = "Settings",
    notifyLabel = "Blocked call notifications", langLabel = "Language", about = "About",
    appDesc = "Spam Call Blocker", curVer = "Current version", pressCheck = "Tap «Check»",
    checking = "Checking GitHub...", upToDate = "You have the latest version", checkBtn = "Check",
    installBtn = "Download & Install", newVerAvail = "New version available", downloading = "Downloading",
    laterBtn = "Later", sysStatus = "System Diagnostics", roleOk = "Caller ID & Spam Role",
    contactsOk = "Contacts Access", batteryOk = "Unrestricted Background", fixBtn = "Fix",
    appSettingsBtn = "System App Settings (Autostart)"
) else Strings(
    on = "ВКЛ", off = "ВЫКЛ", callLog = "Журнал звонков", incomingLog = "Журнал входящих",
    noCalls = "Звонков пока не было.", blocked = "Заблокирован", allowed = "Разрешён", close = "Закрыть",
    clear = "Очистить", totalCalls = "Всего звонков с номера", addContact = "Добавить в контакты",
    block = "Блокировать", unblock = "Убрать из чёрного списка", done = "Готово", settings = "Настройки",
    notifyLabel = "Уведомления о заблокированных", langLabel = "Язык / Language", about = "О программе",
    appDesc = "Блокировщик спам-звонков", curVer = "Текущая версия", pressCheck = "Нажмите «Проверить»",
    checking = "Проверка на GitHub...", upToDate = "У вас актуальная версия", checkBtn = "Проверить",
    installBtn = "Скачать и установить", newVerAvail = "Доступна новая версия", downloading = "Загрузка",
    laterBtn = "Позже", sysStatus = "Состояние системы", roleOk = "Роль «АОН и спам»",
    contactsOk = "Доступ к контактам", batteryOk = "Работа в фоне без ограничений", fixBtn = "Исправить",
    appSettingsBtn = "Настройки приложения (Автозапуск)"
)
@Composable
fun BlockerScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("blocker_prefs", Context.MODE_PRIVATE) }
    var isEnabled by remember { mutableStateOf(prefs.getBoolean("is_enabled", false)) }
    var notifyBlocked by remember { mutableStateOf(prefs.getBoolean("notify_blocked", true)) }
    var lang by remember { mutableStateOf(prefs.getString("app_lang", "ru") ?: "ru") }
    val s = remember(lang) { getStrings(lang) }

    var manualBlocked by remember { mutableStateOf(prefs.getStringSet("manual_blocked", emptySet())?.toSet() ?: emptySet()) }
    var showLogDialog by remember { mutableStateOf(false) }
    var selectedNumber by remember { mutableStateOf<String?>(null) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    var updateStatus by remember { mutableStateOf<String?>(null) }
    var releaseInfo by remember { mutableStateOf<ReleaseInfo?>(null) }
    var autoUpdatePrompt by remember { mutableStateOf<ReleaseInfo?>(null) }
    var downloadProgress by remember { mutableStateOf<Float?>(null) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { refreshTrigger++ }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { p ->
        refreshTrigger++
        if (p[Manifest.permission.READ_CONTACTS] == true) {
            val rm = context.getSystemService(Context.ROLE_SERVICE) as RoleManager
            if (rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) && !rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
                roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
            }
        }
    }

    LaunchedEffect(Unit) {
        val perms = mutableListOf(Manifest.permission.READ_CONTACTS, Manifest.permission.READ_PHONE_STATE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) perms.add(Manifest.permission.POST_NOTIFICATIONS)
        permLauncher.launch(perms.toTypedArray())

        // Автопроверка новой версии на GitHub при запуске
        val currentVer = AppUpdater.getCurrentVersion(context)
        val dismissedVer = prefs.getString("dismissed_version", "") ?: ""
        AppUpdater.checkUpdate().onSuccess { info ->
            if (info != null && info.version != currentVer && info.version != dismissedVer) {
                autoUpdatePrompt = info
            }
        }
    }

    val mainColor by animateColorAsState(if (isEnabled) Color(0xFF00E676) else Color(0xFFFF1744), tween(500), label = "c1")
    val coreColor by animateColorAsState(if (isEnabled) Color(0xFF005025) else Color(0xFF6B0015), tween(500), label = "c2")
    val inf = rememberInfiniteTransition(label = "vfx")
    val pulse by inf.animateFloat(0.95f, 1.08f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "p")
    val pTime by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "t")
    val rot by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "r")
    val particles = remember { List(30) { GlowParticle(Random.nextFloat() * 360f, 0.6f + Random.nextFloat() * 0.8f, 2f + Random.nextFloat() * 3.5f, Random.nextFloat()) } }
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (isPressed) 0.92f else 1f, spring(Spring.DampingRatioMediumBouncy), label = "s")

    Box(
        modifier = Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF1A1D24), Color(0xFF090A0D)), radius = 1200f)),
        contentAlignment = Alignment.Center
    ) {
        IconButton(onClick = { refreshTrigger++; showSettingsDialog = true }, modifier = Modifier.align(Alignment.TopStart).padding(top = 36.dp, start = 16.dp)) {
            Text("⚙", color = Color.White.copy(0.75f), fontSize = 24.sp)
        }
        IconButton(onClick = { updateStatus = null; releaseInfo = null; showAboutDialog = true }, modifier = Modifier.align(Alignment.TopEnd).padding(top = 36.dp, end = 16.dp)) {
            Text("ⓘ", color = Color.White.copy(0.75f), fontSize = 24.sp)
        }

        Canvas(modifier = Modifier.size(360.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = 112.dp.toPx()
            drawCircle(Brush.radialGradient(listOf(mainColor.copy(0.45f), mainColor.copy(0.12f), Color.Transparent), c, r * 1.55f * pulse), r * 1.55f * pulse, c)
            val radA = Math.toRadians(rot.toDouble())
            drawCircle(
                Brush.linearGradient(listOf(mainColor.copy(0.9f), Color.Transparent, mainColor.copy(0.3f)),
                    Offset(c.x + cos(radA).toFloat() * r, c.y + sin(radA).toFloat() * r), Offset(c.x - cos(radA).toFloat() * r, c.y - sin(radA).toFloat() * r)),
                r + 8.dp.toPx(), c, style = Stroke(3.dp.toPx())
            )
            particles.forEach { p ->
                val t = (pTime * p.speed + p.phase) % 1f
                val dist = r * (0.95f + t * 0.65f)
                val rad = Math.toRadians(p.angle.toDouble())
                val alpha = ((1f - t) * (if (isEnabled) 0.9f else 0.45f)).coerceIn(0f, 1f)
                drawCircle(mainColor.copy(alpha = alpha), p.radius.dp.toPx() * (1f - t * 0.4f), Offset(c.x + cos(rad).toFloat() * dist, c.y + sin(rad).toFloat() * dist - t * 28.dp.toPx()))
            }
        }

        Box(
            modifier = Modifier.size(236.dp).scale(pressScale)
                .graphicsLayer { shadowElevation = if (isPressed) 8f else 28f; shape = CircleShape; clip = true }
                .background(Brush.verticalGradient(listOf(Color(0xFF2B303B), Color(0xFF101216))))
                .border(2.dp, Brush.verticalGradient(listOf(Color.White.copy(0.25f), Color.Black)), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier.size(206.dp).clip(CircleShape)
                    .background(Brush.radialGradient(listOf(mainColor, coreColor), Offset(180f, 140f), 340f))
                    .border(3.dp, Brush.verticalGradient(listOf(Color.White.copy(0.65f), Color.Transparent, Color.Black.copy(0.6f))), CircleShape)
                    .clickable(interactionSource = interaction, indication = null) {
                        isEnabled = !isEnabled
                        prefs.edit().putBoolean("is_enabled", isEnabled).apply()
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.align(Alignment.TopCenter).padding(top = 10.dp).width(120.dp).height(55.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(Color.White.copy(0.35f), Color.Transparent))))
                Text(if (isEnabled) s.on else s.off, color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold, style = TextStyle(shadow = Shadow(Color.Black.copy(0.6f), Offset(0f, 4f), 10f)))
            }
        }

        OutlinedButton(
            onClick = { showLogDialog = true }, shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, mainColor.copy(0.5f)),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFF181B22), contentColor = Color.White),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 48.dp).height(48.dp)
        ) { Text(s.callLog, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 12.dp)) }
    }
    val allRecords = remember(showLogDialog, selectedNumber) {
        val arr = try { JSONArray(prefs.getString("call_logs_json", "[]") ?: "[]") } catch (e: Exception) { JSONArray() }
        List(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            val num = obj.getString("number")
            val savedName = obj.optString("name", "")
            val finalName = lookupContactName(context, num) ?: savedName
            CallRecord(num, finalName, obj.getString("time"), obj.getBoolean("blocked"))
        }
    }

    if (showLogDialog) {
        AlertDialog(
            onDismissRequest = { showLogDialog = false }, containerColor = Color(0xFF1A1D24), titleContentColor = Color.White, textContentColor = Color(0xFFD0D5DD),
            title = { Text(s.incomingLog) },
            text = {
                if (allRecords.isEmpty()) Text(s.noCalls)
                else LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(allRecords) { rec ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { selectedNumber = rec.number }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(12.dp).clip(CircleShape).background(if (rec.blocked) Color(0xFFFF1744) else Color(0xFF00E676)))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                if (rec.name.isNotBlank()) {
                                    Text(rec.name, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 15.sp)
                                    Text(rec.number, color = Color(0xFFB0B8C4), fontSize = 13.sp)
                                } else Text(rec.number, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 15.sp)
                                Text("${rec.time} • ${if (rec.blocked) s.blocked else s.allowed}", fontSize = 12.sp, color = Color.Gray)
                            }
                            Text("›", color = Color.Gray, fontSize = 20.sp)
                        }
                        HorizontalDivider(color = Color.White.copy(0.08f))
                    }
                }
            },
            confirmButton = { TextButton({ showLogDialog = false }) { Text(s.close, color = mainColor) } },
            dismissButton = { TextButton({ prefs.edit().remove("call_logs_json").apply(); showLogDialog = false }) { Text(s.clear, color = Color(0xFFFF5252)) } }
        )
    }

    selectedNumber?.let { num ->
        val numHistory = allRecords.filter { it.number == num }
        val resolvedTitle = numHistory.firstOrNull { it.name.isNotBlank() }?.name
        val isSavedInContacts = remember(num) { lookupContactName(context, num) != null }
        val isBlacklisted = manualBlocked.contains(num)
        AlertDialog(
            onDismissRequest = { selectedNumber = null }, containerColor = Color(0xFF1A1D24), titleContentColor = Color.White, textContentColor = Color(0xFFD0D5DD),
            title = {
                Column {
                    if (!resolvedTitle.isNullOrBlank()) {
                        Text(resolvedTitle, fontWeight = FontWeight.Bold)
                        Text(num, fontSize = 14.sp, color = Color.Gray)
                    } else Text(num)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${s.totalCalls}: ${numHistory.size}", fontWeight = FontWeight.Bold, color = Color.White)
                    LazyColumn(Modifier.heightIn(max = 180.dp)) {
                        items(numHistory) { item ->
                            Text("• ${item.time} (${if (item.blocked) s.blocked else s.allowed})", fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp))
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    if (!isSavedInContacts) {
                        Button(
                            onClick = {
                                val intent = Intent(Intent.ACTION_INSERT).apply {
                                    type = ContactsContract.Contacts.CONTENT_TYPE
                                    putExtra(ContactsContract.Intents.Insert.PHONE, num)
                                }
                                context.startActivity(intent)
                            },
                            modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                        ) { Text(s.addContact) }
                    }
                    OutlinedButton(
                        onClick = {
                            val updated = if (isBlacklisted) manualBlocked - num else manualBlocked + num
                            manualBlocked = updated
                            prefs.edit().putStringSet("manual_blocked", updated).apply()
                        },
                        modifier = Modifier.fillMaxWidth(), border = BorderStroke(1.dp, Color(0xFFFF5252))
                    ) { Text(if (isBlacklisted) s.unblock else s.block, color = Color(0xFFFF5252)) }
                }
            },
            confirmButton = { TextButton({ selectedNumber = null }) { Text(s.done, color = mainColor) } }
        )
    }

    if (showSettingsDialog) {
        val hasRole = remember(showSettingsDialog, refreshTrigger) {
            val rm = context.getSystemService(Context.ROLE_SERVICE) as RoleManager
            rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
        }
        val hasContacts = remember(showSettingsDialog, refreshTrigger) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        }
        val isBatteryUnrestricted = remember(showSettingsDialog, refreshTrigger) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            pm.isIgnoringBatteryOptimizations(context.packageName)
        }

        AlertDialog(
            onDismissRequest = { showSettingsDialog = false }, containerColor = Color(0xFF1A1D24), titleContentColor = Color.White, textContentColor = Color(0xFFD0D5DD),
            title = { Text(s.settings) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(s.notifyLabel, modifier = Modifier.weight(1f), fontSize = 14.sp)
                        Switch(checked = notifyBlocked, onCheckedChange = {
                            notifyBlocked = it
                            prefs.edit().putBoolean("notify_blocked", it).apply()
                        })
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(s.langLabel, fontSize = 14.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { lang = "ru"; prefs.edit().putString("app_lang", "ru").apply() },
                                modifier = Modifier.weight(1f), border = BorderStroke(1.5.dp, if (lang == "ru") mainColor else Color.Gray.copy(0.4f))
                            ) { Text("Русский", color = if (lang == "ru") mainColor else Color.White, fontSize = 13.sp) }
                            OutlinedButton(
                                onClick = { lang = "en"; prefs.edit().putString("app_lang", "en").apply() },
                                modifier = Modifier.weight(1f), border = BorderStroke(1.5.dp, if (lang == "en") mainColor else Color.Gray.copy(0.4f))
                            ) { Text("English", color = if (lang == "en") mainColor else Color.White, fontSize = 13.sp) }
                        }
                    }
                    HorizontalDivider(color = Color.White.copy(0.1f))
                    Text(s.sysStatus, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)

                    // 1. Проверка роли АОН
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(if (hasRole) Color(0xFF00E676) else Color(0xFFFF1744)))
                        Spacer(Modifier.width(8.dp))
                        Text(s.roleOk, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        if (!hasRole) TextButton({
                            val rm = context.getSystemService(Context.ROLE_SERVICE) as RoleManager
                            if (rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
                        }) { Text(s.fixBtn, color = mainColor, fontSize = 12.sp) }
                    }
                    // 2. Проверка контактов
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(if (hasContacts) Color(0xFF00E676) else Color(0xFFFF1744)))
                        Spacer(Modifier.width(8.dp))
                        Text(s.contactsOk, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        if (!hasContacts) TextButton({
                            permLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.READ_PHONE_STATE))
                        }) { Text(s.fixBtn, color = mainColor, fontSize = 12.sp) }
                    }
                    // 3. Проверка батареи
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(if (isBatteryUnrestricted) Color(0xFF00E676) else Color(0xFFFFAB00)))
                        Spacer(Modifier.width(8.dp))
                        Text(s.batteryOk, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        if (!isBatteryUnrestricted) TextButton({
                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        }) { Text(s.fixBtn, color = mainColor, fontSize = 12.sp) }
                    }
                    OutlinedButton(
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                        },
                        modifier = Modifier.fillMaxWidth(), border = BorderStroke(1.dp, Color.White.copy(0.25f))
                    ) { Text(s.appSettingsBtn, color = Color.White, fontSize = 12.sp) }
                }
            },
            confirmButton = { TextButton({ showSettingsDialog = false }) { Text(s.close, color = mainColor) } }
        )
    }

    autoUpdatePrompt?.let { info ->
        AlertDialog(
            onDismissRequest = { if (downloadProgress == null) autoUpdatePrompt = null },
            containerColor = Color(0xFF1A1D24), titleContentColor = Color.White, textContentColor = Color(0xFFD0D5DD),
            title = { Text("${s.newVerAvail}: v${info.version}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${s.curVer}: ${AppUpdater.getCurrentVersion(context)}")
                    downloadProgress?.let { p ->
                        LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth().height(8.dp), color = mainColor)
                        Text("${s.downloading}: ${(p * 100).toInt()}%", fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                if (downloadProgress == null) {
                    TextButton({
                        downloadProgress = 0f
                        scope.launch {
                            AppUpdater.downloadAndInstall(context, info.apkUrl) { downloadProgress = it }
                            downloadProgress = null
                            autoUpdatePrompt = null
                        }
                    }) { Text(s.installBtn, color = mainColor) }
                }
            },
            dismissButton = {
                if (downloadProgress == null) {
                    TextButton({
                        prefs.edit().putString("dismissed_version", info.version).apply()
                        autoUpdatePrompt = null
                    }) { Text(s.laterBtn, color = Color.Gray) }
                }
            }
        )
    }

    if (showAboutDialog) {
        val currentVer = remember { AppUpdater.getCurrentVersion(context) }
        AlertDialog(
            onDismissRequest = { if (downloadProgress == null) showAboutDialog = false },
            containerColor = Color(0xFF1A1D24), titleContentColor = Color.White, textContentColor = Color(0xFFD0D5DD),
            title = { Text(s.about) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s.appDesc)
                    Text("${s.curVer}: $currentVer", fontWeight = FontWeight.Bold, color = Color.White)
                    Text(updateStatus ?: s.pressCheck, fontSize = 13.sp, color = mainColor)
                    downloadProgress?.let { p ->
                        LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth().height(8.dp), color = mainColor)
                        Text("${s.downloading}: ${(p * 100).toInt()}%", fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                if (releaseInfo != null && downloadProgress == null) {
                    TextButton({
                        downloadProgress = 0f
                        scope.launch {
                            AppUpdater.downloadAndInstall(context, releaseInfo!!.apkUrl) { downloadProgress = it }
                            downloadProgress = null
                        }
                    }) { Text("${s.installBtn} v${releaseInfo!!.version}", color = mainColor) }
                } else if (downloadProgress == null) {
                    TextButton({
                        updateStatus = s.checking
                        scope.launch {
                            AppUpdater.checkUpdate().fold(
                                onSuccess = { info ->
                                    if (info != null && info.version != currentVer) {
                                        releaseInfo = info
                                        updateStatus = "${s.newVerAvail}: v${info.version}"
                                    } else updateStatus = s.upToDate
                                },
                                onFailure = { err -> updateStatus = err.message ?: "Error" }
                            )
                        }
                    }) { Text(s.checkBtn, color = mainColor) }
                }
            },
            dismissButton = { if (downloadProgress == null) TextButton({ showAboutDialog = false }) { Text(s.close, color = Color.Gray) } }
        )
    }
}

