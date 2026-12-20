package dev.verrou.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import dev.verrou.Verrou

public class LockAllTileService : TileService() {

	override fun onStartListening() {
		super.onStartListening()
		this.qsTile?.let {
			it.state = Tile.STATE_INACTIVE
			it.updateTile()
		}
	}

	override fun onClick() {
		super.onClick()
		Verrou.of(this).relockAll()
		this.qsTile?.let {
			it.state = Tile.STATE_ACTIVE
			it.updateTile()
		}
	}
}