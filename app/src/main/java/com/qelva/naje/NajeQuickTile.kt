package com.qelva.naje

import android.os.Build
import android.service.quicksettings.Tile as QsTile
import android.service.quicksettings.TileService

/** Quick Settings tile: opens a new text chat. API 34+ collapses via PendingIntent. */
class NajeQuickTile : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        val localized = L10n.wrap(this)
        tile.label = localized.getString(R.string.sys_tile_label)
        tile.state = QsTile.STATE_INACTIVE
        tile.updateTile()
    }

    override fun onClick() {
        val launch = SystemEntry.viewIntent(this, "naje://chat?new=1", "chat")
        if (Build.VERSION.SDK_INT >= 34) {
            val pending = android.app.PendingIntent.getActivity(
                this,
                41,
                launch,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(launch)
        }
    }
}
