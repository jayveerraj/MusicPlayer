/*
 * Copyright (c) 2026 Auxio Project
 * LyricsDialog.kt is part of Music Player.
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
 
package com.jayveerraj.musicplayer.lyrics

import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearSmoothScroller
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BackportBottomSheetBehavior
import com.google.android.material.bottomsheet.BackportBottomSheetDialog
import com.google.android.material.color.MaterialColors
import com.jayveerraj.musicplayer.R
import com.jayveerraj.musicplayer.databinding.DialogLyricsBinding
import com.jayveerraj.musicplayer.metadata.Song
import com.jayveerraj.musicplayer.music.resolve
import com.jayveerraj.musicplayer.music.resolveNames
import com.jayveerraj.musicplayer.playback.PlaybackSettings
import com.jayveerraj.musicplayer.playback.PlaybackViewModel
import com.jayveerraj.musicplayer.playback.voice.VoiceClarity
import com.jayveerraj.musicplayer.ui.ViewBindingBottomSheetDialogFragment
import com.jayveerraj.musicplayer.util.collectImmediately
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Shows the lyrics of the playing song (embedded, from a .lrc file next to it, or from LRCLIB),
 * following playback when they are synced. Also lets the user adjust the text size, the timing and
 * how strongly vocals are brought forward.
 */
@AndroidEntryPoint
class LyricsDialog : ViewBindingBottomSheetDialogFragment<DialogLyricsBinding>() {
    @Inject lateinit var lyricsRepository: LyricsRepository
    @Inject lateinit var playbackSettings: PlaybackSettings
    private val playbackModel: PlaybackViewModel by activityViewModels()
    private val lyricsAdapter = LyricsAdapter {
        playbackModel.seekTo((it.timeMs - offsetMs).coerceAtLeast(0) / 100)
    }
    private var loadJob: Job? = null
    private var loadedSong: Song? = null
    private var offsetMs = 0L

    override fun onCreateBinding(inflater: LayoutInflater) = DialogLyricsBinding.inflate(inflater)

    override fun onBindingCreated(binding: DialogLyricsBinding, savedInstanceState: Bundle?) {
        super.onBindingCreated(binding, savedInstanceState)
        (dialog as BackportBottomSheetDialog).behavior.apply {
            skipCollapsed = true
            state = BackportBottomSheetBehavior.STATE_EXPANDED
        }

        val contentHeight = (resources.displayMetrics.heightPixels * 0.7f).toInt()
        binding.lyricsContent.updateLayoutParams<ViewGroup.LayoutParams> {
            height = contentHeight
        }
        binding.lyricsRecycler.apply {
            // Lets the first and last lines scroll to the center.
            updatePadding(top = contentHeight / 3, bottom = contentHeight / 3)
            itemAnimator = null
            adapter = lyricsAdapter
        }

        lyricsAdapter.textSizeSp = TEXT_SIZES_SP[playbackSettings.lyricsTextSize]
        binding.lyricsSmaller.setOnClickListener { changeTextSize(-1) }
        binding.lyricsLarger.setOnClickListener { changeTextSize(1) }
        binding.lyricsEarlier.setOnClickListener { changeOffset(OFFSET_STEP_MS) }
        binding.lyricsLater.setOnClickListener { changeOffset(-OFFSET_STEP_MS) }
        binding.lyricsOffsetControls.isVisible = false
        updateVoiceClarity()
        binding.lyricsVoice.setOnClickListener {
            playbackSettings.voiceClarity = playbackSettings.voiceClarity.next
            updateVoiceClarity()
        }

        collectImmediately(playbackModel.song, ::updateSong)
        collectImmediately(playbackModel.positionDs, ::updatePosition)
    }

    override fun onDestroyBinding(binding: DialogLyricsBinding) {
        loadJob?.cancel()
        loadedSong = null
        binding.lyricsRecycler.adapter = null
    }

    private fun updateSong(song: Song?) {
        if (song == null) {
            dismiss()
            return
        }
        if (song == loadedSong) return
        loadedSong = song

        val context = requireContext()
        offsetMs = lyricsRepository.offsetMs(song)
        requireBinding().apply {
            lyricsTitle.text = song.name.resolve(context)
            lyricsSubtitle.text = song.artists.resolveNames(context)
            lyricsEmpty.isVisible = false
            lyricsOffsetControls.isVisible = false
        }
        updateOffsetLabel()
        lyricsAdapter.submit(null)

        loadJob?.cancel()
        loadJob =
            viewLifecycleOwner.lifecycleScope.launch {
                val lyrics = lyricsRepository.load(song)
                val current = binding ?: return@launch
                lyricsAdapter.submit(lyrics)
                current.lyricsEmpty.isVisible = lyricsAdapter.itemCount == 0
                // Timing only matters for lyrics that follow playback.
                current.lyricsOffsetControls.isVisible = lyrics is Lyrics.Synced
                current.lyricsRecycler.scrollToPosition(0)
                updatePosition(playbackModel.positionDs.value)
            }
    }

    private fun changeTextSize(by: Int) {
        val size = (playbackSettings.lyricsTextSize + by).coerceIn(0, TEXT_SIZES_SP.lastIndex)
        playbackSettings.lyricsTextSize = size
        lyricsAdapter.textSizeSp = TEXT_SIZES_SP[size]
    }

    private fun changeOffset(by: Long) {
        val song = loadedSong ?: return
        offsetMs = (offsetMs + by).coerceIn(-MAX_OFFSET_MS, MAX_OFFSET_MS)
        lyricsRepository.setOffsetMs(song, offsetMs)
        updateOffsetLabel()
        lyricsAdapter.resetPosition()
        updatePosition(playbackModel.positionDs.value)
    }

    private fun updateOffsetLabel() {
        val seconds = String.format(Locale.getDefault(), "%+.1f", offsetMs / 1000.0)
        requireBinding().lyricsOffset.text = getString(R.string.fmt_lyrics_offset, seconds)
    }

    private fun updateVoiceClarity() {
        val level =
            when (playbackSettings.voiceClarity) {
                VoiceClarity.OFF -> R.string.set_voice_clarity_off
                VoiceClarity.LIGHT -> R.string.set_voice_clarity_light
                VoiceClarity.STRONG -> R.string.set_voice_clarity_strong
            }
        requireBinding().lyricsVoice.text = getString(R.string.fmt_voice_clarity, getString(level))
    }

    private fun updatePosition(positionDs: Long) {
        val index = lyricsAdapter.updatePosition(positionDs * 100 + offsetMs)
        if (index < 0) return
        val recycler = binding?.lyricsRecycler ?: return
        // Don't fight the user while they are scrolling through the lyrics.
        if (recycler.scrollState == RecyclerView.SCROLL_STATE_DRAGGING) return
        recycler.layoutManager?.startSmoothScroll(
            CenterScroller(recycler.context).apply { targetPosition = index },
        )
    }

    companion object {
        const val TAG = "LyricsDialog"
        private const val OFFSET_STEP_MS = 500L
        private const val MAX_OFFSET_MS = 30_000L
        // Indexed by PlaybackSettings.lyricsTextSize, 22sp is the original size.
        private val TEXT_SIZES_SP = floatArrayOf(16f, 19f, 22f, 25f, 28f, 32f)
    }
}

private class CenterScroller(context: Context) : LinearSmoothScroller(context) {
    override fun calculateDtToFit(
        viewStart: Int,
        viewEnd: Int,
        boxStart: Int,
        boxEnd: Int,
        snapPreference: Int,
    ) = (boxStart + (boxEnd - boxStart) / 2) - (viewStart + (viewEnd - viewStart) / 2)
}

private class LyricsAdapter(private val onSeek: (Lyrics.Line) -> Unit) :
    RecyclerView.Adapter<LyricsAdapter.ViewHolder>() {
    private var synced: List<Lyrics.Line>? = null
    private var lines: List<String> = emptyList()
    private var current = -1

    var textSizeSp = 22f
        @SuppressLint("NotifyDataSetChanged")
        set(value) {
            if (field == value) return
            field = value
            notifyDataSetChanged()
        }

    /** Forgets the active line, so the next [updatePosition] call always reports it. */
    fun resetPosition() {
        val old = current
        current = -1
        if (old >= 0) notifyItemChanged(old)
    }

    @SuppressLint("NotifyDataSetChanged")
    fun submit(lyrics: Lyrics?) {
        synced = (lyrics as? Lyrics.Synced)?.lines
        lines =
            when (lyrics) {
                is Lyrics.Synced -> lyrics.lines.map { it.text.ifEmpty { "♪" } }
                is Lyrics.Plain -> lyrics.lines
                null -> emptyList()
            }
        current = -1
        notifyDataSetChanged()
    }

    /** Returns the newly active line, or -1 if the active line did not change. */
    fun updatePosition(positionMs: Long): Int {
        val synced = synced ?: return -1
        val index = synced.indexOfLast { it.timeMs <= positionMs }
        if (index == current) return -1
        val old = current
        current = index
        if (old >= 0) notifyItemChanged(old)
        if (index >= 0) notifyItemChanged(index)
        return index
    }

    override fun getItemCount() = lines.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(
            LayoutInflater.from(parent.context).inflate(R.layout.item_lyric_line, parent, false)
                as TextView,
        )

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val view = holder.text
        view.text = lines[position]
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
        val syncedLines = synced
        if (syncedLines == null) {
            view.alpha = 1f
            view.setTextColor(
                MaterialColors.getColor(view, com.google.android.material.R.attr.colorOnSurface),
            )
            view.setOnClickListener(null)
            view.isClickable = false
            return
        }
        val active = position == current
        view.alpha = if (active) 1f else 0.5f
        view.setTextColor(
            MaterialColors.getColor(
                view,
                if (active) androidx.appcompat.R.attr.colorPrimary
                else com.google.android.material.R.attr.colorOnSurface,
            ),
        )
        view.setOnClickListener {
            syncedLines.getOrNull(holder.bindingAdapterPosition)?.let(onSeek)
        }
    }

    class ViewHolder(val text: TextView) : RecyclerView.ViewHolder(text)
}
