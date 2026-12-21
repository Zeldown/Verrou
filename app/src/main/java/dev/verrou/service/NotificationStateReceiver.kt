package dev.verrou.service

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.verrou.Verrou
import dev.verrou.data.JournalType

public class NotificationStateReceiver : BroadcastReceiver() {

	override fun onReceive(context: Context, intent: Intent) {
		if (!intent.getBooleanExtra(NotificationManager.EXTRA_BLOCKED_STATE, false)) {
			return
		}
		val channel = intent.getStringExtra(NotificationManager.EXTRA_NOTIFICATION_CHANNEL_ID)
		if (intent.action == NotificationManager.ACTION_NOTIFICATION_CHANNEL_BLOCK_STATE_CHANGED && channel != "alerts") {
			return
		}
		Verrou.of(context).journal.record(JournalType.NOTIFICATIONS_OFF)
	}
}