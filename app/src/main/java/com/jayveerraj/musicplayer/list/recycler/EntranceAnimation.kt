/*
 * Copyright (c) 2026 Auxio Project
 * EntranceAnimation.kt is part of Music Player.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
 
package com.jayveerraj.musicplayer.list.recycler

import android.animation.ValueAnimator
import android.os.Build
import android.os.Bundle
import android.view.animation.AnimationUtils
import androidx.recyclerview.widget.RecyclerView
import com.jayveerraj.musicplayer.R

/**
 * Plays a light, staggered entrance animation the first time a list is populated. Keep one instance
 * per fragment so that returning to the list or recreating it does not replay it.
 */
class EntranceAnimation {
    private var pending = true

    /** Skip the animation for fragments restored from a saved state, such as after rotation. */
    fun restore(savedInstanceState: Bundle?) {
        if (savedInstanceState != null) {
            pending = false
        }
    }

    /** Schedule the animation on [recycler] if this is the first time it has items to show. */
    fun onUpdate(recycler: RecyclerView, hasItems: Boolean) {
        if (!pending || !hasItems) {
            return
        }
        pending = false
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ValueAnimator.areAnimatorsEnabled()
        ) {
            return
        }
        recycler.layoutAnimation =
            AnimationUtils.loadLayoutAnimation(recycler.context, R.anim.layout_animation_fall_down)
        recycler.scheduleLayoutAnimation()
    }
}
