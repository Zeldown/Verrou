package dev.verrou.service

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.verrou.Verrou

public class NotificationStateReceiver : BroadcastReceiver() {

	override fun onReceive(context: Context, intent: Intent) {
		if (intent.action != NotificationManager.ACTION_APP_BLOCK_STATE_CHANGED && intent.action != NotificationManager.ACTION_NOTIFICATION_CHANNEL_BLOCK_STATE_CHANGED) {
			return
		}
		Verrou.of(context).checkAlerts()
	}
}