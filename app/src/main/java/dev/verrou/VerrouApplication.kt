package dev.verrou

import android.app.Application
import dev.verrou.util.Notifications

public class VerrouApplication : Application() {

	public lateinit var verrou: Verrou
		private set

	override fun onCreate() {
		super.onCreate()
		this.verrou = Verrou(this)
		Notifications(this).createChannels()
	}
}