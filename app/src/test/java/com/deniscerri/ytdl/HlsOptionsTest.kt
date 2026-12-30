package com.deniscerri.ytdl

import com.deniscerri.ytdl.database.enums.DownloadType
import com.deniscerri.ytdl.util.extractors.ytdlp.HlsOptions
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HlsOptionsTest {
    private val playlist = "https://example.org/stream.M3U8?token=123#start"
    private val page = "https://example.org/watch"

    @Test fun directAndSelectedPlaylists() {
        assertTrue(HlsOptions.applies(DownloadType.video, playlist, null, ""))
        assertTrue(HlsOptions.applies(DownloadType.audio, page, playlist, ""))
        assertFalse(HlsOptions.applies(DownloadType.video, "$page?q=a.m3u8", null, ""))
        assertFalse(HlsOptions.applies(DownloadType.video, page, "https://example.org/a.mp4", ""))
    }

    @Test fun respectCustomDownloadersAndCommands() {
        assertFalse(HlsOptions.applies(DownloadType.command, playlist, null, ""))
        for (arg in listOf("--downloader native", "--external-downloader=aria2c", "--hls-prefer-native", "--verbose --downloader-args ffmpeg:-v")) {
            assertFalse(arg, HlsOptions.applies(DownloadType.video, playlist, null, arg))
        }
    }
}
