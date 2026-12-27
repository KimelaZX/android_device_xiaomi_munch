/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.display

import android.app.PendingIntent
import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class SaturationTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val saturation = SaturationUtils.get(this)
        qsTile?.apply {
            state = if (saturation == SaturationUtils.DEFAULT) {
                Tile.STATE_INACTIVE
            } else {
                Tile.STATE_ACTIVE
            }
            subtitle = "$saturation%"
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, SaturationActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivityAndCollapse(
            PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE),
        )
    }
}
