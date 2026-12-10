package com.luna.autoedit

import android.content.ContentValues
import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.google.common.collect.ImmutableList
import java.io.File

enum class EditStyle { GAMING_MONTAGE, VELOCITY_BEAT, MLBB_TACTICAL }

@OptIn(UnstableApi::class)
class AutoEditEngine(private val context: Context) {

    fun exportMontage(
        segments: List<ClipSegment>,
        musicUri: Uri?,
        style: EditStyle,
        verticalTikTok: Boolean,
        outputPath: String,
        onProgress: (Int) -> Unit,
        onDone: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val useMusicTrack = musicUri != null
        val allHaveAudio = !useMusicTrack && segments.all { hasAudioTrack(it.uri) }
        val muteClips = useMusicTrack || !allHaveAudio

        val outW = if (verticalTikTok) 720 else 1280
        val outH = if (verticalTikTok) 1280 else 720

        val editedItems = segments.mapIndexed { index, seg ->
            val clipped = MediaItem.Builder().setUri(seg.uri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(seg.startMs).setEndPositionMs(seg.endMs).build()
                ).build()

            val fx = mutableListOf<Effect>(
                Presentation.createForWidthAndHeight(outW, outH, Presentation.LAYOUT_SCALE_TO_FIT)
            )
            when (style) {
                EditStyle.GAMING_MONTAGE -> {
                    fx.add(Contrast(0.18f))
                    fx.add(HslAdjustment.Builder().adjustSaturation(20f).build())
                    if (index % 2 == 1) fx.add(ScaleAndRotateTransformation.Builder().setScale(1.12f, 1.12f).build())
                }
                EditStyle.VELOCITY_BEAT -> {
                    fx.add(Contrast(0.24f))
                    fx.add(ScaleAndRotateTransformation.Builder().setScale(1.16f, 1.16f).build())
                }
                EditStyle.MLBB_TACTICAL -> {
                    fx.add(Contrast(0.10f))
                    val bmp = TacticalOverlayFactory.createBadgeOverlay(seg.label, index, verticalTikTok)
                    val overlay = BitmapOverlay.createStaticBitmapOverlay(bmp, StaticOverlaySettings.Builder().build())
                    fx.add(OverlayEffect(listOf<androidx.media3.effect.TextureOverlay>(overlay)))
                }
            }

            val builder = EditedMediaItem.Builder(clipped)
                .setRemoveAudio(muteClips)
                .setEffects(Effects(emptyList(), fx))

            if (style == EditStyle.VELOCITY_BEAT && muteClips) {
                val spd = if (index % 2 == 0) 1.35f else 0.78f
                builder.setSpeed(object : SpeedProvider {
                    override fun getSpeed(presentationTimeUs: Long) = spd
                    override fun getNextSpeedChangeTimeUs(presentationTimeUs: Long) = C.TIME_UNSET
                })
            }
            builder.build()
        }

        val videoSeq = if (muteClips) {
            EditedMediaItemSequence.withVideoFrom(editedItems)
        } else {
            EditedMediaItemSequence.withAudioAndVideoFrom(editedItems)
        }

        val sequences = mutableListOf(videoSeq)
        if (musicUri != null) {
            val bg = EditedMediaItem.Builder(MediaItem.fromUri(musicUri)).build()
            sequences.add(EditedMediaItemSequence.withAudioFrom(listOf(bg)).buildUpon().setIsLooping(true).build())
        }

        val handler = Handler(Looper.getMainLooper())
        var active = true
        val progressHolder = ProgressHolder()

        val transformer = Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(c: Composition, r: ExportResult) {
                    active = false
                    val gallery = saveToGallery(File(outputPath))
                    onDone(gallery ?: outputPath)
                }
                override fun onError(c: Composition, r: ExportResult, e: ExportException) {
                    active = false
                    onError(e.message ?: "Export failed")
                }
            }).build()

        transformer.start(Composition.Builder(sequences).build(), outputPath)

        handler.post(object : Runnable {
            override fun run() {
                if (!active) return
                val state = transformer.getProgress(progressHolder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onProgress(progressHolder.progress)
                }
                handler.postDelayed(this, 250)
            }
        })
    }

    private fun hasAudioTrack(uri: Uri): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            (0 until extractor.trackCount).any {
                (extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME) ?: "").startsWith("audio/")
            }
        } catch (_: Exception) {
            false
        } finally {
            extractor.release()
        }
    }

    private fun saveToGallery(mp4: File): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, mp4.name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/LunaAutoEdit")
        }
        val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        context.contentResolver.openOutputStream(uri)?.use { out -> mp4.inputStream().use { it.copyTo(out) } }
        return "Movies/LunaAutoEdit/${mp4.name}"
    }
}
