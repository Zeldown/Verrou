package dev.verrou.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.verrou.Verrou

public class BootReceiver : BroadcastReceiver() {

	override fun onReceive(context: Context, intent: Intent) {
		if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
			Verrou.of(context).noteAccessibilityOff(context)
			FallbackService.start(context)
		}
	}
}