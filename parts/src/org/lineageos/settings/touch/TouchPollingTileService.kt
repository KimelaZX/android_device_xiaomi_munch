/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.touch

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class TouchPollingTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        if (TouchFeatureUtils.isTouchPollingSupported(this)) {
            TouchFeatureUtils.setTouchPolling(this, !TouchFeatureUtils.isTouchPollingEnabled(this))
        }
        updateTile()
    }

    private fun updateTile() {
        qsTile?.apply {
            state = when {
                !TouchFeatureUtils.isTouchPollingSupported(this@TouchPollingTileService) ->
                    Tile.STATE_UNAVAILABLE
                TouchFeatureUtils.isTouchPollingEnabled(this@TouchPollingTileService) ->
                    Tile.STATE_ACTIVE
                else -> Tile.STATE_INACTIVE
            }
            updateTile()
        }
    }
}
