package dev.verrou.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.verrou.Verrou

public class NotificationStateReceiver : BroadcastReceiver() {

	override fun onReceive(context: Context, intent: Intent) {
		Verrou.of(context).checkAlerts()
	}
}