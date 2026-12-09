package com.example.callblocker

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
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
private data class CallRecord(val number: String, val time: String, val blocked: Boolean)

@Composable
fun BlockerScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("blocker_prefs", Context.MODE_PRIVATE) }
    var isEnabled by remember { mutableStateOf(prefs.getBoolean("is_enabled", false)) }
    var notifyBlocked by remember { mutableStateOf(prefs.getBoolean("notify_blocked", true)) }
    var manualBlocked by remember { mutableStateOf(prefs.getStringSet("manual_blocked", emptySet())?.toSet() ?: emptySet()) }

    var showLogDialog by remember { mutableStateOf(false) }
    var selectedNumber by remember { mutableStateOf<String?>(null) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    var updateStatus by remember { mutableStateOf("Нажмите «Проверить»") }
    var releaseInfo by remember { mutableStateOf<ReleaseInfo?>(null) }
    var downloadProgress by remember { mutableStateOf<Float?>(null) }
    val scope = rememberCoroutineScope()

    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { p ->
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
        IconButton(onClick = { showSettingsDialog = true }, modifier = Modifier.align(Alignment.TopStart).padding(top = 36.dp, start = 16.dp)) {
            Text("⚙", color = Color.White.copy(0.75f), fontSize = 24.sp)
        }
        IconButton(onClick = { showAboutDialog = true }, modifier = Modifier.align(Alignment.TopEnd).padding(top = 36.dp, end = 16.dp)) {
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
                Text(if (isEnabled) "ВКЛ" else "ВЫКЛ", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold, style = TextStyle(shadow = Shadow(Color.Black.copy(0.6f), Offset(0f, 4f), 10f)))
            }
        }

        OutlinedButton(
            onClick = { showLogDialog = true }, shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, mainColor.copy(0.5f)),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFF181B22), contentColor = Color.White),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 48.dp).height(48.dp)
        ) { Text("Журнал звонков", fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 12.dp)) }
    }

    val allRecords = remember(showLogDialog, selectedNumber) {
        val arr = try { JSONArray(prefs.getString("call_logs_json", "[]") ?: "[]") } catch (e: Exception) { JSONArray() }
        List(arr.length()) { i -> arr.getJSONObject(i).let { CallRecord(it.getString("number"), it.getString("time"), it.getBoolean("blocked")) } }
    }

    if (showLogDialog) {
        AlertDialog(
            onDismissRequest = { showLogDialog = false }, containerColor = Color(0xFF1A1D24), titleContentColor = Color.White, textContentColor = Color(0xFFD0D5DD),
            title = { Text("Журнал входящих") },
            text = {
                if (allRecords.isEmpty()) Text("Звонков пока не было.")
                else LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(allRecords) { rec ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { selectedNumber = rec.number }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(12.dp).clip(CircleShape).background(if (rec.blocked) Color(0xFFFF1744) else Color(0xFF00E676)))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(rec.number, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 15.sp)
                                Text("${rec.time} • ${if (rec.blocked) "Заблокирован" else "Разрешён"}", fontSize = 12.sp, color = Color.Gray)
                            }
                            Text("›", color = Color.Gray, fontSize = 20.sp)
                        }
                        HorizontalDivider(color = Color.White.copy(0.08f))
                    }
                }
            },
            confirmButton = { TextButton({ showLogDialog = false }) { Text("Закрыть", color = mainColor) } },
            dismissButton = { TextButton({ prefs.edit().remove("call_logs_json").apply(); showLogDialog = false }) { Text("Очистить", color = Color(0xFFFF5252)) } }
        )
    }

    selectedNumber?.let { num ->
        val numHistory = allRecords.filter { it.number == num }
        val isBlacklisted = manualBlocked.contains(num)
        AlertDialog(
            onDismissRequest = { selectedNumber = null }, containerColor = Color(0xFF1A1D24), titleContentColor = Color.White, textContentColor = Color(0xFFD0D5DD),
            title = { Text(num) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Всего звонков с номера: ${numHistory.size}", fontWeight = FontWeight.Bold, color = Color.White)
                    LazyColumn(Modifier.heightIn(max = 180.dp)) {
                        items(numHistory) { item ->
                            Text("• ${item.time} (${if (item.blocked) "Заблокирован" else "Разрешён"})", fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp))
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = {
                            val intent = Intent(Intent.ACTION_INSERT).apply {
                                type = ContactsContract.Contacts.CONTENT_TYPE
                                putExtra(ContactsContract.Intents.Insert.PHONE, num)
                            }
                            context.startActivity(intent)
                        },
                        modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                    ) { Text("Добавить в контакты") }
                    OutlinedButton(
                        onClick = {
                            val updated = if (isBlacklisted) manualBlocked - num else manualBlocked + num
                            manualBlocked = updated
                            prefs.edit().putStringSet("manual_blocked", updated).apply()
                        },
                        modifier = Modifier.fillMaxWidth(), border = BorderStroke(1.dp, Color(0xFFFF5252))
                    ) { Text(if (isBlacklisted) "Убрать из чёрного списка" else "Блокировать", color = Color(0xFFFF5252)) }
                }
            },
            confirmButton = { TextButton({ selectedNumber = null }) { Text("Готово", color = mainColor) } }
        )
    }

    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false }, containerColor = Color(0xFF1A1D24), titleContentColor = Color.White, textContentColor = Color(0xFFD0D5DD),
            title = { Text("Настройки") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Уведомления о заблокированных", modifier = Modifier.weight(1f), fontSize = 15.sp)
                    Switch(checked = notifyBlocked, onCheckedChange = {
                        notifyBlocked = it
                        prefs.edit().putBoolean("notify_blocked", it).apply()
                    })
                }
            },
            confirmButton = { TextButton({ showSettingsDialog = false }) { Text("Закрыть", color = mainColor) } }
        )
    }

    if (showAboutDialog) {
        val currentVer = remember { AppUpdater.getCurrentVersion(context) }
        AlertDialog(
            onDismissRequest = { if (downloadProgress == null) showAboutDialog = false },
            containerColor = Color(0xFF1A1D24),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFD0D5DD),
            title = { Text("О программе") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Блокировщик спам-звонков")
                    Text("Текущая версия: $currentVer", fontWeight = FontWeight.Bold, color = Color.White)
                    Text(updateStatus, fontSize = 13.sp, color = mainColor)
                    downloadProgress?.let { p ->
                        LinearProgressIndicator(
                            progress = { p },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = mainColor
                        )
                        Text("Загрузка: ${(p * 100).toInt()}%", fontSize = 12.sp)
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
                    }) { Text("Установить v${releaseInfo!!.version}", color = mainColor) }
                } else if (downloadProgress == null) {
                    TextButton({
                        updateStatus = "Проверка на GitHub..."
                        scope.launch {
                            AppUpdater.checkUpdate().fold(
                                onSuccess = { info ->
                                    if (info != null && info.version != currentVer) {
                                        releaseInfo = info
                                        updateStatus = "Доступна новая версия: v${info.version}"
                                    } else updateStatus = "У вас актуальная версия"
                                },
                                onFailure = { err -> updateStatus = err.message ?: "Ошибка проверки" }
                            )
                        }
                    }) { Text("Проверить", color = mainColor) }
                }
            },
            dismissButton = {
                if (downloadProgress == null) {
                    TextButton({ showAboutDialog = false }) { Text("Закрыть", color = Color.Gray) }
                }
            }
        )
    }
}
