package com.luna.autoedit

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteOrder
import kotlin.math.sqrt

object BeatDetector {
    fun detectBeatDropsMs(context: Context, audioUri: Uri, maxBeats: Int = 16): List<Long> {
        val extractor = MediaExtractor()
        extractor.setDataSource(context, audioUri, null)
        var track = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            if ((f.getString(MediaFormat.KEY_MIME) ?: "").startsWith("audio/")) {
                track = i; format = f; break
            }
        }
        if (track < 0 || format == null) {
            extractor.release()
            return listOf(0L, 2000L, 4000L, 6000L)
        }
        extractor.selectTrack(track)
        val codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
        codec.configure(format, null, null, 0)
        codec.start()

        val energies = mutableListOf<Pair<Long, Double>>()
        val info = MediaCodec.BufferInfo()
        var inDone = false
        var outDone = false
        while (!outDone) {
            if (!inDone) {
                val idx = codec.dequeueInputBuffer(5000)
                if (idx >= 0) {
                    val sz = extractor.readSampleData(codec.getInputBuffer(idx)!!, 0)
                    if (sz < 0 || extractor.sampleTime > 45_000_000L) {
                        codec.queueInputBuffer(idx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inDone = true
                    } else {
                        codec.queueInputBuffer(idx, 0, sz, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            val outIdx = codec.dequeueOutputBuffer(info, 5000)
            if (outIdx >= 0) {
                val buf = codec.getOutputBuffer(outIdx)
                if (buf != null && info.size > 0) {
                    buf.position(info.offset); buf.limit(info.offset + info.size)
                    val shorts = buf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                    var sum = 0.0
                    val n = shorts.remaining()
                    for (i in 0 until n) { val s = shorts.get().toDouble(); sum += s * s }
                    if (n > 0) energies.add(info.presentationTimeUs / 1000L to sqrt(sum / n))
                }
                codec.releaseOutputBuffer(outIdx, false)
                if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outDone = true
            }
        }
        codec.stop(); codec.release(); extractor.release()
        if (energies.isEmpty()) return listOf(0L, 2000L, 4000L, 6000L)
        val avg = energies.map { it.second }.average()
        val beats = mutableListOf(0L)
        for (i in 1 until energies.size - 1) {
            val (t, e) = energies[i]
            if (e > avg * 1.4 && e >= energies[i - 1].second && e >= energies[i + 1].second && t - beats.last() >= 550L) {
                beats.add(t)
                if (beats.size >= maxBeats) break
            }
        }
        return if (beats.size < 3) listOf(0L, 1800L, 3600L, 5400L) else beats
    }
}
