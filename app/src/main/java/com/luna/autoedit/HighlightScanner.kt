package com.luna.autoedit

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

data class ClipSegment(val uri: Uri, val startMs: Long, val endMs: Long, val durationMs: Long, val label: String)

object HighlightScanner {
    private val keywords = listOf(
        "SAVAGE", "MANIAC", "TRIPLE KILL", "DOUBLE KILL", "MEGA KILL",
        "KILLING SPREE", "GODLIKE", "LEGENDARY", "FIRST BLOOD", "VICTORY"
    )

    fun scanGameplayHighlights(context: Context, videoUri: Uri, onProgress: (String) -> Unit): List<ClipSegment> {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val retriever = MediaMetadataRetriever()
        retriever.setDataSource(context, videoUri)
        val dur = (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 8000L).coerceAtLeast(1500L)
        val found = mutableListOf<ClipSegment>()
        var t = 0L
        while (t < dur) {
            onProgress("AI Scanning ${(t * 100 / dur).coerceAtMost(100)}%...")
            val bmp = retriever.getFrameAtTime(t * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            if (bmp != null) {
                try {
                    val res = Tasks.await(recognizer.process(InputImage.fromBitmap(bmp, 0)))
                    val hit = keywords.firstOrNull { res.text.uppercase().contains(it) }
                    if (hit != null) {
                        val s = (t - 2200L).coerceIn(0L, (dur - 1000L).coerceAtLeast(0L))
                        val e = (t + 1600L).coerceIn(s + 800L, dur)
                        if (found.isEmpty() || s > found.last().endMs - 400L) {
                            found.add(ClipSegment(videoUri, s, e, dur, hit))
                        }
                    }
                } catch (_: Exception) {
                } finally { bmp.recycle() }
            }
            t += 1800L
        }
        retriever.release()
        if (found.isEmpty()) {
            val clipLen = dur.coerceAtMost(3500L)
            val midStart = (dur / 2L).coerceAtMost((dur - clipLen).coerceAtLeast(0L))
            return listOf(
                ClipSegment(videoUri, 0L, clipLen, dur, "EARLY PLAY"),
                ClipSegment(videoUri, midStart, (midStart + clipLen).coerceAtMost(dur), dur, "TEAMFIGHT")
            )
        }
        return found
    }
}
