package com.makmirza.addon.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makmirza.addon.data.ATHKAR_DECK
import com.makmirza.addon.data.AddonSettings
import com.makmirza.addon.data.AthkarMode
import com.makmirza.addon.data.AthkarPeriod
import com.makmirza.addon.data.AthkarState
import com.makmirza.addon.data.AthkarStore
import com.makmirza.addon.engines.NightSolarEngine
import com.makmirza.addon.engines.PrayerCalculator
import com.makmirza.addon.engines.SolarNightPhase
import com.makmirza.addon.engines.TasbeehFeedback
import com.makmirza.addon.engines.TasbeehMilestone
import com.makmirza.addon.widgets.AthkarWidgetProvider
import kotlinx.coroutines.launch

@Composable
fun AthkarNightTab(settings: AddonSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val prayer = remember(settings) {
        PrayerCalculator.compute(
            settings.lat, settings.lon, settings.prayerMethodId,
            settings.hanafiAsr, settings.offsetsList(), settings.highLatRuleId
        )
    }
    val solar = remember(prayer) { NightSolarEngine.compute(prayer) }
    val state by AthkarStore.flow(context).collectAsState(initial = AthkarState())
    val period = state.resolvedPeriod(prayer)
    val curIdx = state.currentIndex(period)
    val activeEntry = ATHKAR_DECK[curIdx]
    val curCount = state.countFor(period, activeEntry.id)
    val doneItems = state.completedEntries(period)

    // 1. Night Thirds & Solar Ephemeris Glass Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0x2E1A2A4B), Color(0x240C1426), Color(0x30060A14))))
            .border(1.2.dp, Color(0x4AD4AF37), RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.NightsStay, contentDescription = null, tint = Color(0xFFFFE082), modifier = Modifier.size(19.dp))
                Text(
                    text = if (settings.isArabic) "أثلاث الليل والضحى والزوال" else "Night Thirds & Solar Strip",
                    color = Color(0xFFFFE082),
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = if (settings.isArabic) solar.nightDurationLabelAr else solar.nightDurationLabelEn,
                color = Color(0xFF94A3B8),
                fontSize = 11.5.sp
            )
        }

        Text(
            text = "✨ ${solar.activeLabel(settings.isArabic)}  •  📍 ${settings.activeCityName()}",
            color = Color(0xFF7DD3FC),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SolarTile(if (settings.isArabic) "الضحى" else "Duha", solar.duhaStart, solar.activePhase == SolarNightPhase.DUHA, Color(0xFFFBBF24), Modifier.weight(1f))
            SolarTile(if (settings.isArabic) "الزوال" else "Zawal", solar.zawalTime, solar.activePhase == SolarNightPhase.ZAWAL, Color(0xFFF59E0B), Modifier.weight(1f))
            SolarTile(if (settings.isArabic) "الثلث ١" else "1st 1/3", solar.firstThirdStart, solar.activePhase == SolarNightPhase.FIRST_THIRD, Color(0xFF38BDF8), Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SolarTile(if (settings.isArabic) "منتصف الليل" else "Midnight", solar.midnightTime, solar.activePhase == SolarNightPhase.MIDDLE_NIGHT, Color(0xFF818CF8), Modifier.weight(1f))
            SolarTile(if (settings.isArabic) "التهجد (الثلث الأخير)" else "Last Third (Tahajjud)", solar.lastThirdStart, solar.activePhase == SolarNightPhase.TAHAJJUD, Color(0xFF34D399), Modifier.weight(1.35f))
            SolarTile(if (settings.isArabic) "الفجر" else "Fajr", solar.fajrEnd, false, Color(0xFFCBD5E1), Modifier.weight(0.85f))
        }
    }

    // 2. Morning & Evening Athkar Mode Switcher + Interactive Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0x1CFFFFFF))
            .border(1.dp, Color(0x3D38BDF8), RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (period == AthkarPeriod.MORNING) {
                    if (settings.isArabic) "☀️ أذكار الصباح ($doneItems/${ATHKAR_DECK.size})" else "☀️ Morning Athkar ($doneItems/${ATHKAR_DECK.size})"
                } else {
                    if (settings.isArabic) "🌙 أذكار المساء ($doneItems/${ATHKAR_DECK.size})" else "🌙 Evening Athkar ($doneItems/${ATHKAR_DECK.size})"
                },
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            IconButton(
                onClick = {
                    scope.launch {
                        AthkarStore.resetPeriod(context, period)
                        AthkarWidgetProvider.updateAll(context)
                    }
                },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(18.dp))
            }
        }

        // Auto / Morning / Evening chips
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Triple(AthkarMode.AUTO, if (settings.isArabic) "تلقائي" else "Auto", "⏱"),
                Triple(AthkarMode.MORNING, if (settings.isArabic) "الصباح" else "Morning", "☀️"),
                Triple(AthkarMode.EVENING, if (settings.isArabic) "المساء" else "Evening", "🌙")
            ).forEach { (m, label, icon) ->
                FilterChip(
                    selected = state.mode == m,
                    onClick = {
                        scope.launch {
                            AthkarStore.setMode(context, m)
                            AthkarWidgetProvider.updateAll(context)
                        }
                    },
                    label = { Text("$icon $label", fontSize = 11.5.sp) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Progress Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0x26FFFFFF))
        ) {
            val frac = (doneItems.toFloat() / ATHKAR_DECK.size.toFloat()).coerceIn(0f, 1f)
            if (frac > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(frac)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFF34D399), Color(0xFFD4AF37))))
                )
            }
        }

        // Interactive Active Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0x2C060B16))
                .border(1.dp, if (curCount >= activeEntry.target) Color(0xFF34D399) else Color(0x44D4AF37), RoundedCornerShape(18.dp))
                .clickable {
                    scope.launch {
                        val finished = AthkarStore.tapCurrent(context, period)
                        TasbeehFeedback.trigger(
                            context,
                            if (finished) TasbeehMilestone.STEP_33 else TasbeehMilestone.NONE,
                            vibrate = true,
                            sound = false
                        )
                        AthkarWidgetProvider.updateAll(context)
                    }
                }
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (settings.isArabic) activeEntry.titleAr else "${activeEntry.titleAr} • ${activeEntry.titleEn}",
                color = Color(0xFFFFE082),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = activeEntry.textFor(period),
                color = Color.White,
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                lineHeight = 26.sp
            )
            if (!settings.isArabic) {
                Text(
                    text = activeEntry.summaryEn,
                    color = Color(0xFF94A3B8),
                    fontSize = 11.5.sp,
                    textAlign = TextAlign.Center
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    scope.launch {
                        AthkarStore.navigate(context, period, -1)
                        AthkarWidgetProvider.updateAll(context)
                    }
                }) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = Color(0xFFCBD5E1))
                }

                Button(
                    onClick = {
                        scope.launch {
                            val finished = AthkarStore.tapCurrent(context, period)
                            TasbeehFeedback.trigger(
                                context,
                                if (finished) TasbeehMilestone.STEP_33 else TasbeehMilestone.NONE,
                                vibrate = true,
                                sound = false
                            )
                            AthkarWidgetProvider.updateAll(context)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (curCount >= activeEntry.target) Color(0xFF10B981) else Color(0xFFD4AF37),
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = if (curCount >= activeEntry.target) {
                            if (settings.isArabic) "✓ مكتمل (${activeEntry.target})" else "✓ Completed (${activeEntry.target})"
                        } else {
                            "$curCount / ${activeEntry.target}"
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(onClick = {
                    scope.launch {
                        AthkarStore.navigate(context, period, 1)
                        AthkarWidgetProvider.updateAll(context)
                    }
                }) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color(0xFFCBD5E1))
                }
            }
        }
    }

    // 3. Full Checklist of Today's Athkar
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        ATHKAR_DECK.forEachIndexed { idx, entry ->
            val cnt = state.countFor(period, entry.id)
            val done = cnt >= entry.target
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (idx == curIdx) Color(0x2AD4AF37) else Color(0x16FFFFFF))
                    .border(1.dp, if (done) Color(0x5534D399) else Color(0x22FFFFFF), RoundedCornerShape(14.dp))
                    .clickable {
                        scope.launch {
                            AthkarStore.setIndex(context, period, idx)
                            AthkarWidgetProvider.updateAll(context)
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = if (settings.isArabic) entry.titleAr else entry.titleEn,
                        color = if (done) Color(0xFF34D399) else Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = entry.textFor(period),
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (done) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(16.dp))
                    }
                    Text(
                        text = "$cnt/${entry.target}",
                        color = if (done) Color(0xFF34D399) else Color(0xFFFFE082),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SolarTile(label: String, time: String, active: Boolean, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) accent.copy(alpha = 0.22f) else Color(0x26000000))
            .border(1.dp, if (active) accent else Color(0x26FFFFFF), RoundedCornerShape(14.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = if (active) accent else Color(0xFF94A3B8), fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(time, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
    }
}
