package com.makmirza.addon.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.data.AddonSettings
import com.makmirza.addon.engines.OtaReleaseInfo
import com.makmirza.addon.engines.OtaUpdateManager
import com.makmirza.addon.renderers.ThuluthFontLoader
import com.makmirza.addon.workers.WidgetRefreshWorker
import kotlinx.coroutines.launch

private fun readFontCreditLine(context: Context): String? {
    val candidates = listOf("fonts/Cortoba-GPL.txt", "fonts/OFL.txt")
    for (asset in candidates) {
        try {
            val line = context.assets.open(asset).bufferedReader().use { reader ->
                reader.lineSequence()
                    .map { it.trim() }
                    .firstOrNull {
                        it.startsWith("Copyright", ignoreCase = true) ||
                            it.contains("GNU GENERAL PUBLIC LICENSE", ignoreCase = true) ||
                            it.contains("Cortoba", ignoreCase = true) ||
                            it.contains("Hijazi", ignoreCase = true)
                    }
            }
            if (!line.isNullOrBlank()) return line.take(90)
        } catch (_: Throwable) { }
    }
    return null
}

@Composable
fun AboutTab(settings: AddonSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    val pm = remember(context) { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    var batteryExempt by remember { mutableStateOf(pm?.isIgnoringBatteryOptimizations(context.packageName) == true) }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                batteryExempt = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val currentVersionName = remember(context) { OtaUpdateManager.currentVersionName(context) }
    val currentVersionCode = remember(context) { OtaUpdateManager.currentVersionCode(context) }
    val fontHeaderLine = remember(context) { readFontCreditLine(context) }
    val personalPackActive = remember(context) { ThuluthFontLoader.isPersonalPackActive(context) }

    var otaInput by remember(settings.otaManifestUrl) { mutableStateOf(settings.otaManifestUrl) }
    var autoCheck by remember(context) { mutableStateOf(OtaUpdateManager.isAutoCheckEnabled(context)) }
    var checking by remember { mutableStateOf(false) }
    var otaStatus by remember { mutableStateOf<String?>(null) }
    var foundRelease by remember {
        mutableStateOf(OtaUpdateManager.getPendingRelease(context, currentVersionCode))
    }

    LaunchedEffect(Unit) {
        OtaUpdateManager.syncPeriodicWork(context, autoCheck)
    }

    // 1. Always-Visible App Controls (Language, Refresh All, Live Second Hand & Battery Exemption)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0x1CFFFFFF))
            .border(1.dp, Color(0x4438BDF8), RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (settings.isArabic) "التحكم السريع والنظام" else "Quick Controls & System",
            color = Color(0xFF7DD3FC),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    scope.launch {
                        AddonPrefsRepository.setLanguage(context, !settings.isArabic)
                        WidgetRefreshWorker.refreshAllWidgets(context)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (settings.isArabic) "English" else "العربية", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = {
                    ThuluthFontLoader.invalidateCache()
                    WidgetRefreshWorker.triggerImmediate(context)
                    Toast.makeText(context, if (settings.isArabic) "تم تحديث جميع الويدجت" else "All widgets refreshed", Toast.LENGTH_SHORT).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A5F), contentColor = Color(0xFF7DD3FC)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (settings.isArabic) "تحديث الويدجت" else "Refresh All", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = if (settings.isArabic) "عقرب الثواني الحي على الشاشة" else "Live Watch Second Hand",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (settings.isArabic) "حركة نظامية سلسة بدون استهلاك بطارية" else "Native zero-battery system hand animation",
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp
                )
            }
            Switch(
                checked = settings.watchLiveSecondsEnabled,
                onCheckedChange = { enabled ->
                    scope.launch {
                        AddonPrefsRepository.setWatchLiveSeconds(context, enabled)
                        WidgetRefreshWorker.refreshAllWidgets(context)
                    }
                }
            )
        }

        HorizontalDivider(color = Color(0x22FFFFFF))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    Icons.Rounded.BatteryChargingFull,
                    contentDescription = null,
                    tint = if (batteryExempt) Color(0xFF34D399) else Color(0xFFFBBF24),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (settings.isArabic) "استثناء قيود البطارية" else "Battery Optimization",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = if (batteryExempt) {
                    if (settings.isArabic) "✓ غير مقيّد" else "✓ Unrestricted"
                } else {
                    if (settings.isArabic) "مقيّد" else "Restricted"
                },
                color = if (batteryExempt) Color(0xFF34D399) else Color(0xFFFBBF24),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (!batteryExempt) {
            Button(
                onClick = {
                    try {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        context.startActivity(intent)
                    } catch (_: Throwable) {
                        try { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } catch (_: Throwable) { }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981), contentColor = Color.Black),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (settings.isArabic) "استثناء التطبيق من قيود البطارية" else "Exclude from Battery Restrictions",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    // 2. Luxury Developer Signature Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(listOf(Color(0x301B2B4B), Color(0x260D1528), Color(0x32060A14)))
            )
            .border(1.3.dp, Color(0x66D4AF37), RoundedCornerShape(26.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0x55D4AF37), Color(0x220D1528))))
                .border(1.5.dp, Color(0xFFD4AF37), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Verified, contentDescription = null, tint = Color(0xFFFFE082), modifier = Modifier.size(30.dp))
        }

        Text("makmirzaAddons", color = Color(0xFFFFE082), fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Text("v$currentVersionName (Build $currentVersionCode)", color = Color(0xFF38BDF8), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)

        HorizontalDivider(color = Color(0x33D4AF37), modifier = Modifier.padding(vertical = 6.dp))

        Text("By Dr. Mohammad Amin K Mirza", color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text("Makkah, Saudi Arabia", color = Color(0xFFCBD5E1), fontSize = 13.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text("د. محمد أمين مرزا", color = Color(0xFFFFE699), fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text("مكة المكرمة - المملكة العربية السعودية", color = Color(0xFFCBD5E1), fontSize = 13.sp, textAlign = TextAlign.Center)
    }

    // 3. Expanded Bilingual About & Features Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0x18FFFFFF))
            .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = if (settings.isArabic) "عن التطبيق — ١٢ إضافة زجاجية فاخرة" else "About makmirzaAddons — 12 Frosted-Glass Widgets",
            color = Color(0xFFD4AF37),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = if (settings.isArabic) {
                "حزمة إضافات زجاجية متكاملة لشاشة أندرويد الرئيسية (مع دعم العرض المزدوج للشاشات القابلة للطي) تجمع بين السرعة والأناقة والخصوصية التامة دون إعلانات أو تتبع:\n" +
                    "• الوقت والطقس والتاريخ: الساعة السويسرية الكرونوميتر (٤ معادن للإطار و٥ ألوان للمينا وعقرب ثوانٍ حي ونافذتي التاريخ الهجري والميلادي)، والطقس المتحرك ثلاثي الأبعاد (أمطار وثلوج وعواصف وغيوم حية داخل التطبيق وعلى الويدجت) مع أطوار القمر وجودة الهواء لـ ١٠ مدن، ومحوّل التاريخ الهجري والميلادي.\n" +
                    "• القرآن والعبادة اليومية: متابع ختمة القرآن (ختمة ١ و ٢) بالقراءات العشر المتواترة (حفص عن عاصم افتراضياً) مع تقسيم الختمة على الأيام و٤ تذكيرات لطيفة يومياً ومتابعة الحفظ خطوة بخطوة؛ ومواقيت الصلاة بـ ١٢ هيئة عالمية مع عدّ الإقامة وكتم الصوت التلقائي ١٥ دقيقة وتذكير الضحى وبوصلة القبلة مع زر المعايرة وتحديث الموقع؛ والمسبحة الذكية بشاشة سوداء OLED والعدّ بأزرار الصوت؛ وأذكار الصباح والمساء التفاعلية؛ وشريط أثلاث الليل والتهجد والضحى؛ وبطاقة الآية والحكمة اليومية بالخط العربي.\n" +
                    "• الإجازات والصحة والأداء والإحصائيات: إجازات المدارس والحكومة السعودية (الغربية وعموم المملكة مع تحديث وزارة التعليم)، وكبسولة المناسبات الإسلامية، وحلقة الصيام الذكية مع متابعة شرب الماء والمكملات اليومية، وعدادات أداء الجهاز الفولاذية لتنظيف المؤقت والذاكرة بلمسة مع الكشاف، بالإضافة إلى الإحصائيات التحفيزية (اليوم، الأسبوع، الشهر) والنسخ الاحتياطي والاستعادة وتحديثات التطبيق (OTA)."
            } else {
                "A curated suite of 12 frosted-glass Android home-screen widgets (with dual-pane layout support at width >= 600dp) crafted for offline speed, zero ads, and zero tracking:\n" +
                    "• Horology & Sky: Swiss Chronometer watch (4 classical bezels, 5 luxury dials, live native second hand & twin Hijri/Gregorian windows), Animated 3D Weather (live rain, snow, storms & drifting clouds) with lunar phases across 10 cities, and an offline Hijri–Gregorian Date Converter.\n" +
                    "• Quran & Worship: Dual Quran Khatmah planner (Khatmah 1 & 2) with all 10 Qira'at / 20 Riwayat (Hafs 'an Asim default), 4 gentle daily reminders & step-by-step Hifz; Prayer Times across 12 authorities with 4-phase Iqamah flow, 15m auto-vibrate, Duha alert & Qiblah compass with Calibration; Smart Tasbeeh OLED ring & volume-key counting; interactive Morning & Evening Athkar; Night Thirds & Tahajjud Strip; and Daily Arabic Calligraphy Ayah & Wisdom Pod.\n" +
                    "• Countdowns, Wellness, Telemetry & Analytics: Saudi School & Gov Holidays (Gharbiah & Whole KSA with MOE sync), Islamic Occasions Pod, Fasting Chrono-Ring synced with Hydration (+250 ml) & Supplements, Brushed-Steel Telemetry Dials with silent tap-to-clean Storage/RAM & Torch, plus Day/Week/Month Analytics, JSON Backup/Restore & OTA Updates."
            },
            color = Color(0xFFE2E8F0),
            fontSize = 12.sp,
            lineHeight = 18.5.sp
        )

        HorizontalDivider(color = Color(0x22FFFFFF), modifier = Modifier.padding(vertical = 2.dp))

        val fontCredit = if (settings.isArabic) {
            "ترخيص الخط: خط حجازي (Hijazi) المدمج مرخّص بموجب Cortoba-GPL" +
                (fontHeaderLine?.let { " ($it)" } ?: ".") +
                if (personalPackActive) " • حزمة خط الثلث الشخصية مفعّلة على هذا الجهاز." else ""
        } else {
            "Typography Credit: Bundled Hijazi Arabic font licensed under Cortoba-GPL" +
                (fontHeaderLine?.let { " — $it" } ?: ".") +
                if (personalPackActive) " • Personal Thuluth Font Pack active on this device." else ""
        }
        Text(
            text = fontCredit,
            color = Color(0xFF94A3B8),
            fontSize = 11.sp,
            lineHeight = 16.sp
        )
    }

    // 4. Full OTA Update Card (Manual Check + Automatic Background Check + Direct APK Download & Install)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0x18FFFFFF))
            .border(1.dp, Color(0x3D38BDF8), RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(20.dp))
            Text(
                text = if (settings.isArabic) "التحديثات الهوائية (تلقائي ويدوي)" else "OTA Updates (Automatic & Manual)",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = if (settings.isArabic) "فحص تلقائي يومي للإصدارات الجديدة" else "Automatic Daily Release Check",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (settings.isArabic) "يبحث تلقائياً في الخلفية أو يمكنك الفحص اليدوي فوراً" else "Checks automatically every 24h, or check manually anytime",
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp
                )
            }
            Switch(
                checked = autoCheck,
                onCheckedChange = { enabled ->
                    autoCheck = enabled
                    OtaUpdateManager.setAutoCheckEnabled(context, enabled)
                }
            )
        }

        OutlinedTextField(
            value = otaInput,
            onValueChange = { otaInput = it },
            label = { Text(if (settings.isArabic) "رابط ملف ota.json أو رابط APK المباشر" else "OTA Manifest JSON or Direct APK URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    scope.launch {
                        AddonPrefsRepository.setOtaManifestUrl(context, otaInput)
                        Toast.makeText(context, if (settings.isArabic) "تم حفظ رابط التحديث" else "OTA link saved", Toast.LENGTH_SHORT).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0x28FFFFFF), contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(0.38f)
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (settings.isArabic) "حفظ" else "Save", fontSize = 12.sp)
            }

            Button(
                onClick = {
                    val url = otaInput.trim()
                    if (url.isBlank()) return@Button
                    if (url.endsWith(".apk", ignoreCase = true)) {
                        val directRel = OtaReleaseInfo(
                            versionCode = currentVersionCode + 1L,
                            versionName = "latest",
                            apkUrl = url,
                            notesEn = "Direct APK download",
                            notesAr = "تحميل مباشر لملف التحديث APK"
                        )
                        OtaUpdateManager.triggerApkDownloadAndInstall(context, directRel, settings.isArabic) { st ->
                            otaStatus = st
                        }
                        return@Button
                    }
                    scope.launch {
                        AddonPrefsRepository.setOtaManifestUrl(context, url)
                        checking = true
                        otaStatus = null
                        val info = OtaUpdateManager.fetchManifest(url)
                        checking = false
                        if (info == null) {
                            otaStatus = if (settings.isArabic) "تعذّر الوصول لملف ota.json (تأكد من الرابط ونشر الإصدار)"
                                        else "Could not reach ota.json (check URL and published release)"
                        } else if (info.versionCode > currentVersionCode) {
                            foundRelease = info
                            OtaUpdateManager.savePendingRelease(context, info)
                            otaStatus = if (settings.isArabic) "✨ يتوفر إصدار جديد: v${info.versionName} (الحالي v$currentVersionName)"
                                        else "✨ New release available: v${info.versionName} (current v$currentVersionName)"
                        } else {
                            foundRelease = null
                            OtaUpdateManager.savePendingRelease(context, null)
                            otaStatus = if (settings.isArabic) "✓ تطبيقك محدّث إلى آخر إصدار (v$currentVersionName)"
                                        else "✓ You are on the latest version (v$currentVersionName)"
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(0.62f)
            ) {
                if (checking) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.Black)
                } else {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (settings.isArabic) "فحص يدوي الآن" else "Check Update Now", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        otaStatus?.let { msg ->
            Text(msg, color = if (foundRelease != null) Color(0xFF34D399) else Color(0xFFCBD5E1), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }

        foundRelease?.let { rel ->
            val detailNotes = rel.localizedNotes(settings.isArabic)
            if (detailNotes.isNotBlank()) {
                Text(detailNotes, color = Color(0xFFE2E8F0), fontSize = 11.5.sp, lineHeight = 16.5.sp)
            }
            if (rel.apkUrl.isNotBlank()) {
                Button(
                    onClick = {
                        OtaUpdateManager.triggerApkDownloadAndInstall(context, rel, settings.isArabic) { st ->
                            otaStatus = st
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981), contentColor = Color.Black),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (settings.isArabic) "تحميل وتثبيت الإصدار v${rel.versionName}" else "Download & Install v${rel.versionName}",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
