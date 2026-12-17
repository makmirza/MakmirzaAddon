package com.makmirza.addon.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.makmirza.addon.R
import com.makmirza.addon.data.AddonPrefsRepository
import com.makmirza.addon.data.WisdomStore
import com.makmirza.addon.renderers.ThuluthWisdomRenderer
import com.makmirza.addon.ui.MainActivity
import kotlinx.coroutines.runBlocking

class WisdomWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAll(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val act = intent.action ?: return
        if (act !in listOf(ACTION_PREV, ACTION_NEXT, ACTION_BOOKMARK)) return
        runBlocking {
            when (act) {
                ACTION_PREV -> WisdomStore.navigate(context, -1)
                ACTION_NEXT -> WisdomStore.navigate(context, 1)
                ACTION_BOOKMARK -> {
                    val cur = WisdomStore.getSnapshot(context).current()
                    WisdomStore.toggleBookmark(context, cur.id)
                }
            }
        }
        updateAll(context)
    }

    companion object {
        const val ACTION_PREV = "com.makmirza.addon.WISDOM_PREV"
        const val ACTION_NEXT = "com.makmirza.addon.WISDOM_NEXT"
        const val ACTION_BOOKMARK = "com.makmirza.addon.WISDOM_BOOKMARK"

        private fun broadcastPi(context: Context, action: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, WisdomWidgetProvider::class.java).apply { this.action = action }
            return PendingIntent.getBroadcast(
                context, reqCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun updateAll(
            context: Context,
            manager: AppWidgetManager = AppWidgetManager.getInstance(context),
            ids: IntArray = manager.getAppWidgetIds(ComponentName(context, WisdomWidgetProvider::class.java))
        ) {
            if (ids.isEmpty()) return
            val settings = runBlocking { AddonPrefsRepository.getSnapshot(context) }
            val state = runBlocking { WisdomStore.getSnapshot(context) }
            val entry = state.current()
            val bookmarked = state.isBookmarked(entry.id)

            val bmp = ThuluthWisdomRenderer.renderCalligraphy(context, entry, settings.isArabic)
            val glassBg = when (settings.glassLevel) {
                0 -> R.drawable.bg_prayer_3d_box_clear
                2 -> R.drawable.bg_prayer_3d_box_deep
                else -> R.drawable.bg_prayer_3d_box_smoked
            }

            val openIntent = PendingIntent.getActivity(
                context, 122,
                Intent(context, MainActivity::class.java).apply {
                    action = "com.makmirza.addon.OPEN_WISDOM"
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("tab", 9)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val bmLabel = if (bookmarked) {
                if (settings.isArabic) "★ محفوظة في المفضلة" else "★ Bookmarked"
            } else {
                if (settings.isArabic) "☆ حفظ في المفضلة" else "☆ Bookmark"
            }

            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_wisdom).apply {
                    setInt(R.id.widget_wisdom_root, "setBackgroundResource", glassBg)
                    setImageViewBitmap(R.id.iv_wisdom_calligraphy, bmp)
                    setTextViewText(R.id.btn_wisdom_bookmark, bmLabel)

                    setOnClickPendingIntent(R.id.widget_wisdom_root, openIntent)
                    setOnClickPendingIntent(R.id.iv_wisdom_calligraphy, openIntent)
                    setOnClickPendingIntent(R.id.btn_wisdom_prev, broadcastPi(context, ACTION_PREV, 330))
                    setOnClickPendingIntent(R.id.btn_wisdom_bookmark, broadcastPi(context, ACTION_BOOKMARK, 331))
                    setOnClickPendingIntent(R.id.btn_wisdom_next, broadcastPi(context, ACTION_NEXT, 332))
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
