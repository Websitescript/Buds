package com.falah.buds

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews

class CardWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        Widgets.refresh(c)
    }
}

class PillWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        Widgets.refresh(c)
    }
}

class ActionReceiver : BroadcastReceiver() {
    companion object { const val NOISE = "com.falah.buds.NOISE"; const val STOP_RING = "com.falah.buds.STOP_RING" }
    override fun onReceive(c: Context, i: Intent) {
        when (i.action) {
            NOISE -> {
                val n = runCatching { Noise.valueOf(i.getStringExtra("mode") ?: "") }.getOrNull() ?: return
                val pr = goAsync()
                EarbudsRepo.setNoise(n) { pr.finish() }
            }
            STOP_RING -> FindPhone.stop(c)
        }
    }
}

object Widgets {
    private fun pct(x: Int) = if (x < 0) "--" else "$x"
    private fun open(c: Context) = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun refresh(c: Context) {
        val m = AppWidgetManager.getInstance(c)
        val s = EarbudsRepo.state.value
        m.getAppWidgetIds(ComponentName(c, CardWidget::class.java)).takeIf { it.isNotEmpty() }?.let { m.updateAppWidget(it, card(c, s)) }
        m.getAppWidgetIds(ComponentName(c, PillWidget::class.java)).takeIf { it.isNotEmpty() }?.let { m.updateAppWidget(it, pill(c, s)) }
    }

    private fun icon(n: Noise) = when (n) {
        Noise.ANC -> R.drawable.ic_anc; Noise.ADAPTIVE -> R.drawable.ic_adapt
        Noise.TRANSPARENCY -> R.drawable.ic_trans; Noise.OFF -> R.drawable.ic_off
    }

    private fun card(c: Context, s: State): RemoteViews {
        val rv = RemoteViews(c.packageName, R.layout.widget_card)
        rv.setTextViewText(R.id.w_name, s.name)
        rv.setTextViewText(R.id.w_bat, "Case ${pct(s.case)}   L ${pct(s.left)}   R ${pct(s.right)}")
        rv.setInt(R.id.w_dot, "setBackgroundResource", if (s.connected) R.drawable.dot_on else R.drawable.dot_off)
        rv.setOnClickPendingIntent(R.id.w_root, open(c))
        val slots = listOf(
            Triple(R.id.m0, R.id.i0, R.id.l0), Triple(R.id.m1, R.id.i1, R.id.l1),
            Triple(R.id.m2, R.id.i2, R.id.l2), Triple(R.id.m3, R.id.i3, R.id.l3))
        listOf(Noise.ANC, Noise.ADAPTIVE, Noise.TRANSPARENCY, Noise.OFF).forEachIndexed { k, n ->
            val (box, img, lbl) = slots[k]
            rv.setViewVisibility(box, if (n in s.brand.modes) View.VISIBLE else View.GONE)
            rv.setImageViewResource(img, icon(n))
            rv.setInt(img, "setBackgroundResource", if (s.noise == n) R.drawable.circle_on else R.drawable.circle_off)
            rv.setTextViewText(lbl, n.short)
            val pi = PendingIntent.getBroadcast(c, n.ordinal,
                Intent(c, ActionReceiver::class.java).setAction(ActionReceiver.NOISE).putExtra("mode", n.name),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            rv.setOnClickPendingIntent(box, pi)
        }
        return rv
    }

    private fun pill(c: Context, s: State): RemoteViews {
        val rv = RemoteViews(c.packageName, R.layout.widget_pill)
        rv.setTextViewText(R.id.p_name, s.name)
        rv.setTextViewText(R.id.p_bat, "L ${pct(s.left)}  R ${pct(s.right)}")
        rv.setOnClickPendingIntent(R.id.p_root, open(c))
        return rv
    }
}
