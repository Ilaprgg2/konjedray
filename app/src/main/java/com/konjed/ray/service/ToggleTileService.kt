package com.konjed.ray.service

import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.konjed.ray.MainActivity
import com.konjed.ray.core.Status
import com.konjed.ray.core.VpnState
import com.konjed.ray.data.Repository

/** Quick Settings tile to connect / disconnect from the notification shade. */
class ToggleTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val on = VpnState.status.value == Status.Connected || VpnState.status.value == Status.Blocked
        tile.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= 29) tile.subtitle = if (on) Repository.selected?.name else null
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        if (VpnState.status.value == Status.Connected || VpnState.status.value == Status.Blocked) {
            RayVpnService.stop(this)
        } else if (VpnService.prepare(this) != null) {
            // needs the VPN permission dialog: open the app
            val i = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE))
            } else {
                @Suppress("DEPRECATION") startActivityAndCollapse(i)
            }
        } else {
            RayVpnService.start(this)
        }
        qsTile?.let { it.state = Tile.STATE_UNAVAILABLE; it.updateTile() }
    }
}
