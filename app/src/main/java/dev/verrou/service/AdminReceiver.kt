package dev.verrou.service

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import dev.verrou.R
import dev.verrou.Verrou
import dev.verrou.data.JournalType
import dev.verrou.util.Notifications

public class AdminReceiver : DeviceAdminReceiver() {

	override fun onDisableRequested(context: Context, intent: Intent): CharSequence = context.getString(R.string.admin_disable_warning)

	override fun onDisabled(context: Context, intent: Intent) {
		Notifications(context).alertAdmin()
		Verrou.of(context).journal.record(JournalType.ADMIN_OFF)
	}
}