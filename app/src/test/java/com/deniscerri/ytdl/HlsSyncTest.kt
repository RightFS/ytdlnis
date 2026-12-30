package com.deniscerri.ytdl

import com.deniscerri.ytdl.util.extractors.ytdlp.HlsOptions
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.RandomAccessFile

class HlsSyncTest {
    @get:Rule val directory = TemporaryFolder()

    private fun ffmpeg(vararg args: String): String {
        val process = ProcessBuilder("ffmpeg", "-nostdin", "-hide_banner", *args)
            .directory(directory.root).redirectErrorStream(true).start()
        val log = process.inputStream.bufferedReader().use { it.readText() }
        assertEquals(log, 0, process.waitFor())
        return log
    }

    @Test fun truncatedSegmentDoesNotShiftLaterAudio() {
        // Local FFmpeg integration test. No network, device or external media required.
        assumeTrue(runCatching { ffmpeg("-encoders").contains("libx264") }.getOrDefault(false))
        ffmpeg(
            "-f", "lavfi", "-i", "color=black:size=320x180:rate=25,drawbox=color=white:t=fill:enable='gte(t,9)'",
            "-f", "lavfi", "-i", "sine=frequency=600:sample_rate=48000,volume=0:enable='lt(t,9)'",
            "-t", "12", "-c:v", "libx264", "-g", "50", "-sc_threshold", "0", "-c:a", "aac",
            "-f", "hls", "-hls_list_size", "0", "-hls_time", "2", "sample.m3u8"
        )
        RandomAccessFile(directory.root.resolve("sample2.ts"), "rw").use {
            it.setLength(it.length() * 62 / 100)
        }
        val input = HlsOptions.INPUT.split(" ").toTypedArray()
        ffmpeg(*input, "-i", "sample.m3u8", "-c", "copy", "copy.mp4")
        ffmpeg(*input, "-i", "copy.mp4", *HlsOptions.RECODE_SYNC.split(" ").toTypedArray(), "out.mkv")
        val log = ffmpeg(
            "-i", "out.mkv", "-vf", "blackdetect=d=0.2", "-af", "silencedetect=n=-45dB:d=0.2",
            "-f", "null", "-"
        )
        // Both markers occur well after the truncated segment. Allow two frames for codec delay.
        fun marker(key: String) = log.substringAfter("$key:").trimStart().substringBefore(' ').toDouble()
        val video = marker("black_end")
        assertEquals(9.0, video, 0.08)
        assertEquals(video, marker("silence_end"), 0.08)
    }
}
