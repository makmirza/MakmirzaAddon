package com.makmirza.addon.ui

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.data.AddonSettings
import com.makmirza.addon.data.TasbeehState
import com.makmirza.addon.data.TasbeehStore
import com.makmirza.addon.engines.TasbeehFeedback
import com.makmirza.addon.engines.TasbeehMilestone
import com.makmirza.addon.widgets.TasbeehWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class TasbeehBlackActivity : ComponentActivity() {

    private var volumeKeysActive = true
    private var vibrateActive = true
    private var soundActive = false
    private var isArabicActive = false

    private val milestoneBanner = mutableStateOf<String?>(null)
    private val undoPreviousCount = mutableIntStateOf(0)
    private val showUndo = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MakmirzaDarkTheme {
            val settings by AddonPrefsRepository.flow(this).collectAsState(initial = AddonSettings())
            val state by TasbeehStore.flow(this).collectAsState(initial = TasbeehState())

            LaunchedEffect(state.volumeKeysEnabled, state.vibrateEnabled, state.soundEnabled, settings.isArabic) {
                volumeKeysActive = state.volumeKeysEnabled
                vibrateActive = state.vibrateEnabled
                soundActive = state.soundEnabled
                isArabicActive = settings.isArabic
            }

            LaunchedEffect(milestoneBanner.value) {
                if (milestoneBanner.value != null) {
                    delay(3200L)
                    milestoneBanner.value = null
                }
            }
            LaunchedEffect(showUndo.value) {
                if (showUndo.value) {
                    delay(5000L)
                    showUndo.value = false
                }
            }

            TasbeehOledScreen(
                state = state,
                isArabic = settings.isArabic,
                banner = milestoneBanner.value,
                showUndo = showUndo.value,
                onIncrement = { performIncrement() },
                onReset = { performReset() },
                onUndo = { performUndo() },
                onCycle = { step ->
                    lifecycleScope.launch {
                        TasbeehStore.cycleActive(this@TasbeehBlackActivity, step)
                        TasbeehWidgetProvider.updateAll(this@TasbeehBlackActivity)
                    }
                },
                onToggleVibrate = {
                    lifecycleScope.launch { TasbeehStore.setVibrate(this@TasbeehBlackActivity, !state.vibrateEnabled) }
                },
                onToggleSound = {
                    lifecycleScope.launch { TasbeehStore.setSound(this@TasbeehBlackActivity, !state.soundEnabled) }
                },
                onOpenStats = {
                    startActivity(
                        Intent(this@TasbeehBlackActivity, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra("tab", 5)
                        }
                    )
                    finish()
                },
                onClose = { finish() }
            )
        
            }
        }
    }

    private fun performIncrement() {
        lifecycleScope.launch {
            val res = TasbeehStore.incrementActive(this@TasbeehBlackActivity)
            val m = TasbeehFeedback.detectMilestone(res.newSessionCount, res.newLifetimeCount, res.target)
            TasbeehFeedback.trigger(this@TasbeehBlackActivity, m, vibrateActive, soundActive)
            if (m != TasbeehMilestone.NONE) {
                milestoneBanner.value = TasbeehFeedback.milestoneLabel(m, isArabicActive)
            }
            showUndo.value = false
            TasbeehWidgetProvider.updateAll(this@TasbeehBlackActivity)
        }
    }

    private fun performReset() {
        lifecycleScope.launch {
            val prev = TasbeehStore.resetActiveSession(this@TasbeehBlackActivity)
            if (prev > 0) {
                undoPreviousCount.intValue = prev
                showUndo.value = true
                TasbeehFeedback.trigger(this@TasbeehBlackActivity, TasbeehMilestone.NONE, vibrateActive, false)
                TasbeehWidgetProvider.updateAll(this@TasbeehBlackActivity)
            }
        }
    }

    private fun performUndo() {
        val prev = undoPreviousCount.intValue
        if (prev > 0) {
            lifecycleScope.launch {
                TasbeehStore.restoreActiveSession(this@TasbeehBlackActivity, prev)
                showUndo.value = false
                TasbeehWidgetProvider.updateAll(this@TasbeehBlackActivity)
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (!volumeKeysActive) return super.dispatchKeyEvent(event)
        return when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_DOWN -> {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    performIncrement()
                }
                true
            }
            KeyEvent.KEYCODE_VOLUME_UP -> {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    performReset()
                }
                true
            }
            else -> super.dispatchKeyEvent(event)
        }
    }
}

@Composable
private fun TasbeehOledScreen(
    state: TasbeehState,
    isArabic: Boolean,
    banner: String?,
    showUndo: Boolean,
    onIncrement: () -> Unit,
    onReset: () -> Unit,
    onUndo: () -> Unit,
    onCycle: (Int) -> Unit,
    onToggleVibrate: () -> Unit,
    onToggleSound: () -> Unit,
    onOpenStats: () -> Unit,
    onClose: () -> Unit
) {
    val zikr = state.activeItem()
    val target = zikr.target.coerceAtLeast(1)
    val progress = ((zikr.sessionCount % target).toFloat() / target.toFloat()).let {
        if (zikr.sessionCount > 0 && zikr.sessionCount % target == 0) 1f else it
    }
    val ringAccent = if (progress >= 1f) Color(0xFF34D399) else Color(0xFFD4AF37)
    val rounds = zikr.sessionCount / target

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black) // True OLED #000000 for maximum battery saving
            .systemBarsPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top minimal controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = null, tint = Color(0xFF94A3B8))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleVibrate) {
                    Icon(
                        Icons.Rounded.Vibration,
                        contentDescription = null,
                        tint = if (state.vibrateEnabled) Color(0xFFD4AF37) else Color(0xFF475569)
                    )
                }
                IconButton(onClick = onToggleSound) {
                    Icon(
                        if (state.soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = null,
                        tint = if (state.soundEnabled) Color(0xFF38BDF8) else Color(0xFF475569)
                    )
                }
                IconButton(onClick = onOpenStats) {
                    Icon(Icons.Rounded.BarChart, contentDescription = null, tint = Color(0xFFD4AF37))
                }
            }
        }

        // Active Zikr text & Switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = { onCycle(-1) }) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = Color(0xFF64748B))
            }
            Column(
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = zikr.textAr,
                    color = Color(0xFFFFF3D1),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    lineHeight = 26.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (banner != null) banner else (if (isArabic) zikr.virtueAr else zikr.virtueEn),
                    color = if (banner != null) Color(0xFF34D399) else Color(0xFF64748B),
                    fontSize = 11.5.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 16.sp,
                    maxLines = 2
                )
            }
            IconButton(onClick = { onCycle(1) }) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color(0xFF64748B))
            }
        }

        // Center Giant Battery-Saving Luminous OLED Tap Ring
        Box(
            modifier = Modifier
                .size(285.dp)
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onIncrement
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeW = 14.dp.toPx()
                val pad = strokeW * 1.2f
                val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                val topLeft = Offset(pad, pad)

                drawArc(
                    color = Color(0xFF1A202C),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW)
                )
                drawArc(
                    color = ringAccent,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
                // Inner subtle golden bezel hairline
                drawCircle(
                    color = Color(0x28D4AF37),
                    radius = size.minDimension * 0.37f,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${zikr.sessionCount}",
                    color = Color.White,
                    fontSize = 64.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "/ $target" + if (rounds > 0) "  •  ×$rounds" else "",
                    color = ringAccent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isArabic) "الإجمالي: ${zikr.lifetimeCount}" else "Lifetime: ${zikr.lifetimeCount}",
                    color = Color(0xFF64748B),
                    fontSize = 11.5.sp
                )
            }
        }

        // Bottom Controls (Undo Safety + Reset + Volume Keys Hint)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (showUndo) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x3338BDF8))
                            .border(1.dp, Color(0xFF38BDF8), RoundedCornerShape(14.dp))
                            .clickable(onClick = onUndo)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.Undo, contentDescription = null, tint = Color(0xFF7DD3FC), modifier = Modifier.size(16.dp))
                        Text(if (isArabic) "تراجع" else "Undo", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x16FFFFFF))
                        .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(14.dp))
                        .clickable(onClick = onReset)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
                    Text(if (isArabic) "تصفير" else "Reset", color = Color(0xFFCBD5E1), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(
                text = if (state.volumeKeysEnabled) {
                    if (isArabic) "زر خفض الصوت (–): تسبيح  •  زر رفع الصوت (+): تصفير"
                    else "Volume Down (–): Count +1  •  Volume Up (+): Reset"
                } else {
                    if (isArabic) "اضغط على الدائرة للتسبيح" else "Tap the ring to count"
                },
                color = Color(0xFF475569),
                fontSize = 11.sp
            )
        }
    }
}
