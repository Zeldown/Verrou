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

	override fun onEnabled(context: Context, intent: Intent) {
		Verrou.of(context).store.launchUpdate { it.copy(adminActive = true) }
	}

	override fun onDisabled(context: Context, intent: Intent) {
		val verrou = Verrou.of(context)
		if (SystemClock.elapsedRealtime() - verrou.adminRemovedAt > 10_000L) {
			Notifications(context).alertAdmin()
		}
		verrou.store.launchUpdate { state -> state.copy(adminActive = false, journal = verrou.journal.append(state.journal, JournalType.ADMIN_OFF, null)) }
	}
}