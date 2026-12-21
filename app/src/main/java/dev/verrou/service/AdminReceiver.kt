package dev.verrou.service

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import dev.verrou.R
import dev.verrou.Verrou
import dev.verrou.data.JournalType
import dev.verrou.util.Notifications

public class AdminReceiver : DeviceAdminReceiver() {

	override fun onDisableRequested(context: Context, intent: Intent): CharSequence = context.getString(R.string.admin_disable_warning)

	override fun onDisabled(context: Context, intent: Intent) {
		val verrou = Verrou.of(context)
		if (SystemClock.elapsedRealtime() - verrou.adminRemovedAt > 10_000L) {
			Notifications(context).alertAdmin()
		}
		verrou.journal.record(JournalType.ADMIN_OFF)
	}
}