/*
 * Copyright (c) 2025 Auxio Project
 * NamedTabStrategy.kt is part of Music Player.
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
 
package com.jayveerraj.musicplayer.home.tabs

import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator.TabConfigurationStrategy
import com.jayveerraj.musicplayer.R
import com.jayveerraj.musicplayer.music.MusicType

/** Names the home tabs, where the first tab is always the home feed followed by [homeTabs]. */
class NamedTabStrategy(private val homeTabs: List<MusicType>) : TabConfigurationStrategy {
    override fun onConfigureTab(tab: TabLayout.Tab, position: Int) {
        tab.setText(if (position == 0) R.string.lbl_home else homeTabs[position - 1].nameRes)
    }
}
