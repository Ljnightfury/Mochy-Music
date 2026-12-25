package com.mochyy.mochymusic.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.mochyy.mochymusic.MainActivity
import com.mochyy.mochymusic.R

/**
 * Homescreen widget offering one-tap Chill, Focus, Gym, and Sleep buttons
 * that deep-link straight into Dragon's on-device AI DJ with that mood active.
 */
class DragonMoodWidgetReceiver : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { widgetId ->
            val views = RemoteViews(context.packageName, R.layout.widget_dragon_mood)
            views.setOnClickPendingIntent(R.id.widget_header, moodIntent(context, null, 100))
            views.setOnClickPendingIntent(R.id.btn_mood_chill, moodIntent(context, "calm_peaceful", 101))
            views.setOnClickPendingIntent(R.id.btn_mood_focus, moodIntent(context, "focus_flow", 102))
            views.setOnClickPendingIntent(R.id.btn_mood_gym, moodIntent(context, "energetic_pump", 103))
            views.setOnClickPendingIntent(R.id.btn_mood_sleep, moodIntent(context, "sleep_dreamy", 104))
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    private fun moodIntent(context: Context, moodId: String?, requestCode: Int): PendingIntent {
        val uri = if (moodId != null) {
            Uri.parse("dragon://ai_dj?mood=$moodId")
        } else {
            Uri.parse("dragon://ai_dj")
        }
        val intent = Intent(Intent.ACTION_VIEW, uri, context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, requestCode, intent, flags)
    }
}
