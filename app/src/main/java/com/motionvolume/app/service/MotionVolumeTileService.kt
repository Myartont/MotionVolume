package com.motionvolume.app.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.motionvolume.app.data.MotionVolumeStore
import com.motionvolume.app.model.MotionPhase

/**
 * One-tap Quick Settings tile so the user can toggle MotionVolume from the
 * notification shade without opening the app.
 */
class MotionVolumeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        MotionVolumeStore.init(this)
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        MotionVolumeStore.init(this)
        val running = MotionVolumeStore.serviceState.value.isRunning
        if (running) {
            MotionVolumeService.stop(this)
        } else {
            MotionVolumeService.start(this)
        }
        updateTile(expectedRunning = !running)
    }

    private fun updateTile(expectedRunning: Boolean? = null) {
        val tile = qsTile ?: return
        val state = MotionVolumeStore.serviceState.value
        val active = expectedRunning ?: (state.isRunning && !state.isPaused)

        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "Motion Vol"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                !active -> "Off"
                state.phase == MotionPhase.WAITING_FOR_HEADPHONES -> "Waiting"
                state.phase == MotionPhase.MOVING -> "Moving • ${state.effectiveVolumePercent}%"
                state.phase == MotionPhase.SLOWING -> "Slowing • ${state.effectiveVolumePercent}%"
                else -> "Ready • ${state.effectiveVolumePercent}%"
            }
        }
        tile.updateTile()
    }
}
