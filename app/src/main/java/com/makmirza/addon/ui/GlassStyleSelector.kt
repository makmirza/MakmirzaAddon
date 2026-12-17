package com.makmirza.addon.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.data.AddonSettings
import com.makmirza.addon.workers.WidgetRefreshWorker
import kotlinx.coroutines.launch

@Composable
fun GlassStyleSelector(settings: AddonSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val labels = if (settings.isArabic) {
        listOf("زجاج شفاف", "زجاج دخاني", "زجاج داكن")
    } else {
        listOf("Clear Glass", "Smoked Glass", "Deep Glass")
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = if (settings.isArabic) "شفافية الزجاج لجميع الويدجت" else "Glass Transparency (All 5 Widgets)",
            color = Color(0xFF94A3B8),
            fontSize = 12.sp
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            labels.forEachIndexed { idx, label ->
                FilterChip(
                    selected = settings.glassLevel == idx,
                    onClick = {
                        scope.launch {
                            AddonPrefsRepository.setGlassLevel(context, idx)
                            WidgetRefreshWorker.refreshAllWidgets(context)
                        }
                    },
                    label = { Text(label, fontSize = 11.5.sp) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
