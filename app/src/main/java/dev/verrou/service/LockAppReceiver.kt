package dev.verrou.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.verrou.Verrou
import dev.verrou.data.JournalType
import dev.verrou.util.Notifications

public class LockAppReceiver : BroadcastReceiver() {

	override fun onReceive(context: Context, intent: Intent) {
		val packageName = intent.getStringExtra(LockAppReceiver.EXTRA_PACKAGE) ?: return
		val verrou = Verrou.of(context)
		verrou.store.launchUpdate { state -> state.copy(locked = state.locked + packageName, hiddenNotifications = state.hiddenNotifications + packageName, journal = verrou.journal.append(state.journal, JournalType.APP_LOCKED, packageName)) }
		Notifications(context).cancel(packageName.hashCode())
	}

	public companion object {
		public const val EXTRA_PACKAGE: String = "dev.verrou.extra.PACKAGE"
	}
}