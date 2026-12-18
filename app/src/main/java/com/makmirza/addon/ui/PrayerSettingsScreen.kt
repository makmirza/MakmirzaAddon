package com.makmirza.addon.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.data.AddonSettings
import com.makmirza.addon.data.PrayerReminderSettings
import com.makmirza.addon.data.PrayerReminderStore
import com.makmirza.addon.engines.HighLatRule
import com.makmirza.addon.engines.PrayerAudioEngine
import com.makmirza.addon.engines.PrayerCalcMethod
import com.makmirza.addon.engines.PrayerCalculator
import com.makmirza.addon.engines.PrayerPhase
import com.makmirza.addon.engines.PrayerPhaseEngine
import com.makmirza.addon.engines.PrayerRingerManager
import com.makmirza.addon.engines.RingerSwitchResult
import com.makmirza.addon.engines.PrayerSoundMode
import com.makmirza.addon.receivers.PrayerTransitionReceiver
import com.makmirza.addon.widgets.PrayerQiblahWidgetProvider
import com.makmirza.addon.workers.WidgetRefreshWorker
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private fun formatRemainingHm(remainingMs: Long): String {
    val totalMin = ((remainingMs.coerceAtLeast(0L) + 59_999L) / 60_000L).toInt()
    val h = totalMin / 60
    val m = totalMin % 60
    return String.format(Locale.US, "%02d:%02d", h, m)
}

@Composable
fun PrayerFullTab(settings: AddonSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    val remSettings by PrayerReminderStore.flow(context).collectAsState(initial = PrayerReminderSettings())
    var ringerModeLabel by remember(settings.isArabic) { mutableStateOf(PrayerRingerManager.currentModeLabel(context, settings.isArabic)) }
    var oemBlockedVibrate by remember { mutableStateOf(false) }
    var exactAlarmOk by remember { mutableStateOf(PrayerTransitionReceiver.canScheduleExact(context)) }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                ringerModeLabel = PrayerRingerManager.currentModeLabel(context, settings.isArabic)
                exactAlarmOk = PrayerTransitionReceiver.canScheduleExact(context)
                if (PrayerRingerManager.hasPolicyAccess(context)) oemBlockedVibrate = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            Toast.makeText(
                context,
                if (settings.isArabic) "يرجى تفعيل إذن الإشعارات لعمل تذكيرات الصلاة" else "Please allow notifications for prayer reminders",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun ensureNotifPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Refresh every 15s (HH:MM display needs no 1-second jitter)
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val prayerSnap = remember(settings, nowMs / 60_000L) {
        PrayerCalculator.compute(
            lat = settings.lat,
            lon = settings.lon,
            methodId = settings.prayerMethodId,
            hanafiAsr = settings.hanafiAsr,
            offsetsMin = settings.offsetsList(),
            highLatRuleId = settings.highLatRuleId
        )
    }

    val phaseSnap = remember(prayerSnap, remSettings, nowMs) {
        PrayerPhaseEngine.evaluate(
            prayerMinutes = prayerSnap.prayerMinutes,
            nowMs = nowMs,
            iqamahDefaultMin = remSettings.iqamahDefaultMin,
            iqamahMaghribMin = remSettings.iqamahMaghribMin
        )
    }

    val phasePrayerName = if (settings.isArabic) {
        PrayerPhaseEngine.prayerNameAr(phaseSnap.prayerIndex)
    } else {
        PrayerPhaseEngine.prayerNameEn(phaseSnap.prayerIndex)
    }
    val remHm = formatRemainingHm(phaseSnap.targetEpochMs - nowMs)

    // 1. Luxury Qiblah Compass (with معايرة / Calibrate button)
    LuxuryQiblahCompassCard(settings = settings)

    // 2. Live 4-Phase Prayer Schedule & HH:MM Countdown Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0x281B2B4C), Color(0x220B1222))))
            .border(
                1.2.dp,
                when (phaseSnap.phase) {
                    PrayerPhase.IQAMAH_NOW, PrayerPhase.ADHAN_NOW -> Color(0xAA34D399)
                    PrayerPhase.IQAMAH_COUNTDOWN -> Color(0xAA38BDF8)
                    else -> Color(0x4AD4AF37)
                },
                RoundedCornerShape(24.dp)
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = "📍 ${settings.activeCityName()}",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (settings.isArabic) "الشروق: ${prayerSnap.sunriseText} • ${prayerSnap.method.nameAr}"
                           else "Sunrise: ${prayerSnap.sunriseText} • ${prayerSnap.method.nameEn}",
                    color = Color(0xFF94A3B8),
                    fontSize = 11.5.sp
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                val topCaption = when (phaseSnap.phase) {
                    PrayerPhase.NEXT_PRAYER -> if (settings.isArabic) "القادمة: $phasePrayerName" else "Next: $phasePrayerName"
                    PrayerPhase.ADHAN_NOW -> PrayerPhaseEngine.adhanBanner(phaseSnap.prayerIndex, settings.isArabic)
                    PrayerPhase.IQAMAH_COUNTDOWN -> if (settings.isArabic) "الإقامة ($phasePrayerName)" else "Iqamah ($phasePrayerName)"
                    PrayerPhase.IQAMAH_NOW -> PrayerPhaseEngine.iqamahBanner(settings.isArabic)
                }
                val mainVal = when (phaseSnap.phase) {
                    PrayerPhase.NEXT_PRAYER -> remHm
                    PrayerPhase.ADHAN_NOW -> if (settings.isArabic) "🕌 الآن" else "🕌 Now"
                    PrayerPhase.IQAMAH_COUNTDOWN -> remHm
                    PrayerPhase.IQAMAH_NOW -> {
                        if (PrayerRingerManager.isManagedVibrateActive(context)) {
                            if (settings.isArabic) "🔇 اهتزاز" else "🔇 Vibrate"
                        } else {
                            if (settings.isArabic) "🕌 ١٥ د" else "🕌 15m"
                        }
                    }
                }
                Text(
                    text = topCaption,
                    color = if (phaseSnap.phase == PrayerPhase.NEXT_PRAYER) Color(0xFF38BDF8) else Color(0xFF34D399),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = mainVal,
                    color = if (phaseSnap.phase == PrayerPhase.IQAMAH_COUNTDOWN) Color(0xFF34D399) else Color(0xFFFFDF6B),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            val names = if (settings.isArabic) PrayerCalculator.namesAr else PrayerCalculator.namesEn
            for (i in 0..4) {
                val isActive = i == phaseSnap.prayerIndex
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isActive) Color(0x40D4AF37) else Color(0x26000000))
                        .border(1.dp, if (isActive) Color(0xFFFFDF7E) else Color(0x26FFFFFF), RoundedCornerShape(12.dp))
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(names[i], color = if (isActive) Color(0xFFFFE699) else Color(0xFFCBD5E1), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(2.dp))
                    Text(prayerSnap.times[i], color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // 3. Prayer, Iqamah, Auto-Vibrate (15m) & Duha Reminders Card
    val activeMode = remSettings.soundMode()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0x1CFFFFFF))
            .border(1.2.dp, Color(0x4A38BDF8), RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = Color(0xFF7DD3FC), modifier = Modifier.size(19.dp))
            Text(
                text = if (settings.isArabic) "تذكيرات الأذان والإقامة والضحى" else "Adhan, Iqamah & Duha Reminders",
                color = Color(0xFFFFE082),
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Sound Mode Selector (5 options)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PrayerSoundMode.entries.forEach { mode ->
                FilterChip(
                    selected = activeMode == mode,
                    onClick = {
                        if (mode != PrayerSoundMode.OFF) ensureNotifPermission()
                        scope.launch {
                            PrayerReminderStore.setSoundMode(context, mode)
                            PrayerQiblahWidgetProvider.updateAll(context)
                        }
                    },
                    label = { Text(if (settings.isArabic) mode.labelAr else mode.labelEn, fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
                )
            }
        }

        // Audio Preview Controls (when Voice or MP3 selected)
        if (activeMode == PrayerSoundMode.VOICE_MALE || activeMode == PrayerSoundMode.VOICE_FEMALE || activeMode == PrayerSoundMode.MP3_AUDIO) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = {
                        PrayerAudioEngine.playPrayerReminder(
                            context = context,
                            mode = activeMode,
                            prayerIndex = phaseSnap.prayerIndex,
                            isIqamah = false,
                            isArabic = settings.isArabic
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A5F), contentColor = Color(0xFF7DD3FC)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                    Text(if (settings.isArabic) "تجربة الأذان" else "Test Adhan", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        PrayerAudioEngine.playPrayerReminder(
                            context = context,
                            mode = activeMode,
                            prayerIndex = phaseSnap.prayerIndex,
                            isIqamah = true,
                            isArabic = settings.isArabic
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A5F), contentColor = Color(0xFF34D399)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                    Text(if (settings.isArabic) "تجربة الإقامة" else "Test Iqamah", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { PrayerAudioEngine.stopAll() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0x38EF4444), contentColor = Color(0xFFFCA5A5)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(15.dp))
                }
            }
        }

        // Per-Prayer On/Off Toggles (Fajr, Dhuhr, Asr, Maghrib, Isha)
        Text(
            text = if (settings.isArabic) "الصلوات المفعّل لها التذكير:" else "Active Prayers for Reminders:",
            color = Color(0xFFCBD5E1),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            val names = if (settings.isArabic) PrayerCalculator.namesAr else PrayerCalculator.namesEn
            for (i in 0..4) {
                val enabled = remSettings.isPrayerEnabled(i)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (enabled) Color(0x3610B981) else Color(0x20000000))
                        .border(1.dp, if (enabled) Color(0xFF34D399) else Color(0x28FFFFFF), RoundedCornerShape(11.dp))
                        .clickable {
                            scope.launch {
                                PrayerReminderStore.setPrayerEnabled(context, i, !enabled)
                                PrayerQiblahWidgetProvider.updateAll(context)
                            }
                        }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = names[i],
                        color = if (enabled) Color(0xFFA7F3D0) else Color(0xFF64748B),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        HorizontalDivider(color = Color(0x22FFFFFF))

        // Iqamah Reminder Switch (15m default, 5m Maghrib)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = if (settings.isArabic) "تذكير الإقامة (١٥ د • المغرب ٥ د)" else "Iqamah Reminder (15m • Maghrib 5m)",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (settings.isArabic) "يتبع نفس نوع الصوت المختار أعلاه" else "Follows the selected Adhan reminder voice/MP3",
                    color = Color(0xFF94A3B8),
                    fontSize = 10.5.sp
                )
            }
            Switch(
                checked = remSettings.iqamahReminderEnabled,
                onCheckedChange = { on ->
                    if (on) ensureNotifPermission()
                    scope.launch {
                        PrayerReminderStore.setIqamahReminderEnabled(context, on)
                        PrayerQiblahWidgetProvider.updateAll(context)
                    }
                }
            )
        }

        // Volume Mode Control: Ring <-> Vibrate During Prayer (15 min) — NO Do Not Disturb
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Rounded.Vibration, contentDescription = null, tint = Color(0xFFD4AF37), modifier = Modifier.size(16.dp))
                    Text(
                        text = if (settings.isArabic) "تحويل وضع الصوت للاهتزاز أثناء الصلاة (١٥ دقيقة)" else "Switch Volume to Vibrate for Prayer (15 min)",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = if (settings.isArabic) {
                        "يحوّل وضع الرنين في النظام إلى اهتزاز عند الإقامة ويعيده للرنين بعد ١٥ دقيقة (ولا يفعّل عدم الإزعاج، ولا يغيّره إذا كان اهتزازاً/صامتاً من قبل)"
                    } else {
                        "Switches system ringer (Ring -> Vibrate) at Iqamah and restores Ring after 15m (does not use DND; skipped if already vibrate/silent)"
                    },
                    color = Color(0xFF94A3B8),
                    fontSize = 10.5.sp,
                    lineHeight = 14.5.sp
                )
            }
            Switch(
                checked = remSettings.autoVibrateDuringPrayer,
                onCheckedChange = { on ->
                    scope.launch {
                        PrayerReminderStore.setAutoVibrateDuringPrayer(context, on)
                        PrayerQiblahWidgetProvider.updateAll(context)
                    }
                    ringerModeLabel = PrayerRingerManager.currentModeLabel(context, settings.isArabic)
                }
            )
        }

        // Live System Volume Mode Indicator + 1-Tap Ring <-> Vibrate Test
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x22000000))
                .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (settings.isArabic) "وضع الصوت الحالي: $ringerModeLabel" else "System Volume Mode: $ringerModeLabel",
                color = Color(0xFFFFE699),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Button(
                onClick = {
                    val res = PrayerRingerManager.testToggleRingVibrate(context)
                    ringerModeLabel = PrayerRingerManager.currentModeLabel(context, settings.isArabic)
                    when (res) {
                        RingerSwitchResult.SWITCHED_TO_VIBRATE -> {
                            oemBlockedVibrate = false
                            Toast.makeText(
                                context,
                                if (settings.isArabic) "✓ تم التحويل إلى الاهتزاز — لاحظ أيقونة الاهتزاز بالأعلى" else "✓ Switched to Vibrate — check status bar icon",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        RingerSwitchResult.RESTORED_TO_RING -> {
                            oemBlockedVibrate = false
                            Toast.makeText(
                                context,
                                if (settings.isArabic) "✓ تم إعادة وضع الرنين" else "✓ Restored to Ring mode",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        RingerSwitchResult.BLOCKED_BY_SYSTEM -> {
                            oemBlockedVibrate = true
                            Toast.makeText(
                                context,
                                if (settings.isArabic) "نظام الهاتف يمنع تغيير وضع الصوت بدون إذن" else "Phone requires Sound Control permission to change ringer mode",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        else -> Unit
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A5F), contentColor = Color(0xFF7DD3FC)),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = if (settings.isArabic) "تجربة: اهتزاز ⇄ رنين" else "Test: Vibrate ⇄ Ring",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (oemBlockedVibrate) {
            Button(
                onClick = {
                    try {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                    } catch (_: Throwable) { }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B), contentColor = Color.Black),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (settings.isArabic) "السماح للنظام بتبديل وضع الصوت (رنين / اهتزاز)" else "Allow System Ringer Mode Switching",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (!exactAlarmOk && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Button(
                onClick = {
                    try {
                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        context.startActivity(intent)
                    } catch (_: Throwable) { }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0x38FBBF24), contentColor = Color(0xFFFDE68A)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (settings.isArabic) "تفعيل المنبهات الدقيقة لمنع تأخر الأذان والإقامة" else "Allow Exact Alarms for On-Time Adhan & Iqamah",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        HorizontalDivider(color = Color(0x22FFFFFF))

        // Duha Prayer Reminder Toggle + System Tone Picker
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(16.dp))
                    Text(
                        text = if (settings.isArabic) "تذكير صلاة الضحى" else "Duha Prayer Reminder",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = if (settings.isArabic) "إشعار بعد الشروق بـ ٢٠ دقيقة بنغمة النظام المختارة" else "Notification 20m after sunrise with your chosen system tone",
                    color = Color(0xFF94A3B8),
                    fontSize = 10.5.sp
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x24FFFFFF))
                        .clickable {
                            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                            if (nm != null) PrayerTransitionReceiver.ensureChannels(context, nm, settings.isArabic)
                            try {
                                val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    putExtra(Settings.EXTRA_CHANNEL_ID, PrayerTransitionReceiver.CHANNEL_DUHA)
                                }
                                context.startActivity(intent)
                            } catch (_: Throwable) { }
                        }
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = Color(0xFF7DD3FC), modifier = Modifier.size(13.dp))
                        Text(if (settings.isArabic) "النغمة" else "Tone", color = Color(0xFF7DD3FC), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Switch(
                    checked = remSettings.duhaReminderEnabled,
                    onCheckedChange = { on ->
                        if (on) ensureNotifPermission()
                        scope.launch {
                            PrayerReminderStore.setDuhaReminderEnabled(context, on)
                            PrayerQiblahWidgetProvider.updateAll(context)
                        }
                    }
                )
            }
        }
    }

    // 4. Full Calculation Methods (All 12 Authorities)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0x18FFFFFF))
            .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (settings.isArabic) "طريقة حساب المواقيت (١٢ هيئة عالمية)" else "Calculation Authority (12 Global Methods)",
            color = Color(0xFFFFE082),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = prayerSnap.method.summarySpec(),
            color = Color(0xFF38BDF8),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold
        )

        PrayerCalcMethod.entries.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pair.forEach { method ->
                    val sel = settings.prayerMethodId == method.id
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (sel) Color(0x36D4AF37) else Color(0x22000000))
                            .border(1.dp, if (sel) Color(0xFFD4AF37) else Color(0x24FFFFFF), RoundedCornerShape(12.dp))
                            .clickable {
                                scope.launch {
                                    AddonPrefsRepository.setPrayerMethod(context, method.id)
                                    WidgetRefreshWorker.refreshAllWidgets(context)
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (settings.isArabic) method.nameAr else method.nameEn,
                            color = if (sel) Color(0xFFFFE699) else Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = method.summarySpec(),
                            color = Color(0xFF94A3B8),
                            fontSize = 9.5.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(if (settings.isArabic) "مذهب العصر الحنفي" else "Hanafi Asr (2x Shadow)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (settings.isArabic) "الافتراضي: الشافعي والمالكي والحنبلي" else "Default: Standard (Shafi'i, Maliki, Hanbali)",
                    color = Color(0xFF94A3B8),
                    fontSize = 10.5.sp
                )
            }
            Switch(
                checked = settings.hanafiAsr,
                onCheckedChange = {
                    scope.launch {
                        AddonPrefsRepository.setHanafiAsr(context, it)
                        WidgetRefreshWorker.refreshAllWidgets(context)
                    }
                }
            )
        }

        Text(
            text = if (settings.isArabic) "تعديل خطوط العرض العليا (للمدن الأوروبية)" else "High-Latitude Adjustment (Europe / North)",
            color = Color(0xFFCBD5E1),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HighLatRule.entries.forEach { rule ->
                FilterChip(
                    selected = settings.highLatRuleId == rule.id,
                    onClick = {
                        scope.launch {
                            AddonPrefsRepository.setHighLatRule(context, rule.id)
                            WidgetRefreshWorker.refreshAllWidgets(context)
                        }
                    },
                    label = { Text(if (settings.isArabic) rule.nameAr else rule.nameEn, fontSize = 11.sp) }
                )
            }
        }
    }

    // 5. Per-Prayer Manual Minute Adjustments (-15 to +15 min)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0x18FFFFFF))
            .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (settings.isArabic) "تعديل الدقائق اليدوي لكل صلاة" else "Manual Minute Adjustments",
                color = Color(0xFFFFE082),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = {
                scope.launch {
                    AddonPrefsRepository.setOffsets(context, listOf(0, 0, 0, 0, 0))
                    WidgetRefreshWorker.refreshAllWidgets(context)
                }
            }) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                Text(if (settings.isArabic) " تصفير" else " Reset", fontSize = 11.5.sp)
            }
        }

        val offsets = settings.offsetsList()
        val names = if (settings.isArabic) PrayerCalculator.namesAr else PrayerCalculator.namesEn
        for (i in 0..4) {
            val v = offsets[i]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x22000000))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${names[i]} (${prayerSnap.times[i]})", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0x28FFFFFF))
                            .clickable {
                                val next = offsets.toMutableList()
                                next[i] = (v - 1).coerceAtLeast(-15)
                                scope.launch {
                                    AddonPrefsRepository.setOffsets(context, next)
                                    WidgetRefreshWorker.refreshAllWidgets(context)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Remove, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp)) }

                    Text(
                        text = "${if (v > 0) "+" else ""}${v}m",
                        color = if (v == 0) Color(0xFF94A3B8) else Color(0xFFD4AF37),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0x33D4AF37))
                            .clickable {
                                val next = offsets.toMutableList()
                                next[i] = (v + 1).coerceAtMost(15)
                                scope.launch {
                                    AddonPrefsRepository.setOffsets(context, next)
                                    WidgetRefreshWorker.refreshAllWidgets(context)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Add, contentDescription = null, tint = Color(0xFFD4AF37), modifier = Modifier.size(16.dp)) }
                }
            }
        }
    }
}
