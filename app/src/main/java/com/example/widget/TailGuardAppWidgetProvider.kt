package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.example.R
import com.example.TailGuardApplication
import com.example.data.VpnPosture
import com.example.service.OrchestratorState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 1x1 Home Screen Rapid Toggle Widget (`AppWidgetProvider`).
 * Tapping anywhere on the widget toggles Tailscale VPN (or releases an active 5G Kill Switch lockdown)
 * with zero periodic background wakeup drain (`updatePeriodMillis = 0`).
 */
class TailGuardAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val app = context.applicationContext as? TailGuardApplication
        val state = app?.container?.controller?.state?.value ?: OrchestratorState()
        for (widgetId in appWidgetIds) {
            appWidgetManager.updateAppWidget(widgetId, buildRemoteViews(context, state))
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_WIDGET_RAPID_TOGGLE) {
            val pendingResult = goAsync()
            val app = context.applicationContext as? TailGuardApplication
            CoroutineScope(Dispatchers.Default).launch {
                try {
                    app?.container?.controller?.rapidToggleVpn(sourceLabel = "1x1 Home Widget")
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_WIDGET_RAPID_TOGGLE = "com.example.action.WIDGET_RAPID_TOGGLE"

        fun updateAllWidgets(context: Context, state: OrchestratorState) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)

                val toggleComponent = ComponentName(context, TailGuardAppWidgetProvider::class.java)
                val toggleIds = manager.getAppWidgetIds(toggleComponent)
                if (toggleIds.isNotEmpty()) {
                    val toggleViews = buildRemoteViews(context, state)
                    for (id in toggleIds) {
                        manager.updateAppWidget(id, toggleViews)
                    }
                }

                val statusComponent = ComponentName(context, TailGuardStatusWidgetProvider::class.java)
                val statusIds = manager.getAppWidgetIds(statusComponent)
                if (statusIds.isNotEmpty()) {
                    val statusViews = TailGuardStatusWidgetProvider.buildRemoteViews(context, state)
                    for (id in statusIds) {
                        manager.updateAppWidget(id, statusViews)
                    }
                }
            }
        }

        internal data class WidgetVisuals(
            val statusLabel: String,
            val accentColor: Int,
            val iconRes: Int
        )

        internal fun resolveWidgetVisuals(context: Context, state: OrchestratorState): WidgetVisuals {
            return when (state.posture) {
                VpnPosture.VPN_ACTIVE,
                VpnPosture.TAILSCALE_ACTIVE -> WidgetVisuals(
                    statusLabel = context.getString(R.string.widget_status_on),
                    accentColor = Color.parseColor("#38BDF8"),
                    iconRes = R.drawable.ic_tailguard_mesh
                )
                VpnPosture.UNSTABLE_LATCHED -> WidgetVisuals(
                    statusLabel = context.getString(R.string.widget_status_latched),
                    accentColor = Color.parseColor("#FFB74D"),
                    iconRes = R.drawable.ic_shield_lockdown
                )
                VpnPosture.PREEMPTIVE_SHIELD,
                VpnPosture.KILL_SWITCH_LOCKDOWN -> WidgetVisuals(
                    statusLabel = context.getString(R.string.widget_status_lock),
                    accentColor = Color.parseColor("#00E5FF"),
                    iconRes = R.drawable.ic_shield_lockdown
                )
                VpnPosture.HANDSHAKE_PENDING -> WidgetVisuals(
                    statusLabel = "SYNC...",
                    accentColor = Color.parseColor("#7DD3FC"),
                    iconRes = R.drawable.ic_tailguard_mesh
                )
                VpnPosture.TRUSTED_BYPASS -> WidgetVisuals(
                    statusLabel = context.getString(R.string.widget_status_safe),
                    accentColor = Color.parseColor("#10B981"),
                    iconRes = R.drawable.ic_tailguard_mesh
                )
                VpnPosture.UNPROTECTED -> WidgetVisuals(
                    statusLabel = context.getString(R.string.widget_status_off),
                    accentColor = Color.parseColor("#64748B"),
                    iconRes = R.drawable.ic_tailguard_mesh
                )
            }
        }

        internal fun applyVisualState(
            context: Context,
            views: RemoteViews,
            state: OrchestratorState
        ) {
            val visuals = resolveWidgetVisuals(context, state)
            views.setImageViewResource(R.id.widget_mesh_icon, visuals.iconRes)
            views.setInt(R.id.widget_mesh_icon, "setColorFilter", visuals.accentColor)
            views.setInt(R.id.widget_status_dot, "setColorFilter", visuals.accentColor)
            views.setTextViewText(R.id.widget_status_text, visuals.statusLabel)
        }

        private fun buildRemoteViews(context: Context, state: OrchestratorState): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_tailguard_toggle)

            val toggleIntent = Intent(context, TailGuardAppWidgetProvider::class.java).apply {
                action = ACTION_WIDGET_RAPID_TOGGLE
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                501,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            applyVisualState(context, views, state)
            return views
        }
    }
}
