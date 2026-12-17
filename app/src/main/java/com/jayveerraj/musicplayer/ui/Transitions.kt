/*
 * Copyright (c) 2026 Auxio Project
 * Transitions.kt is part of Music Player.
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
 
package com.jayveerraj.musicplayer.ui

import androidx.fragment.app.Fragment
import com.google.android.material.transition.MaterialFadeThrough
import com.google.android.material.transition.MaterialSharedAxis

private const val NAVIGATION_TRANSITION_DURATION_MS = 300L

fun sharedAxisX(forward: Boolean): MaterialSharedAxis =
    MaterialSharedAxis(MaterialSharedAxis.X, forward).apply {
        duration = NAVIGATION_TRANSITION_DURATION_MS
    }

fun fadeThrough(): MaterialFadeThrough =
    MaterialFadeThrough().apply { duration = NAVIGATION_TRANSITION_DURATION_MS }

/** Use horizontal shared axis transitions for moving deeper into or back out of a hierarchy. */
fun Fragment.setSharedAxisXTransitions() {
    enterTransition = sharedAxisX(true)
    returnTransition = sharedAxisX(false)
    exitTransition = sharedAxisX(true)
    reenterTransition = sharedAxisX(false)
}

/** Use fade through transitions for moving between unrelated top-level destinations. */
fun Fragment.setFadeThroughTransitions() {
    enterTransition = fadeThrough()
    returnTransition = fadeThrough()
    exitTransition = fadeThrough()
    reenterTransition = fadeThrough()
}
