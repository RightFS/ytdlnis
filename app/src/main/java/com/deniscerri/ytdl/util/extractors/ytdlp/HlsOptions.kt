package com.deniscerri.ytdl.util.extractors.ytdlp

import com.deniscerri.ytdl.database.enums.DownloadType

internal object HlsOptions {
    fun applies(type: DownloadType, url: String, selectedUrl: String?, extraCommands: String): Boolean {
        if (type == DownloadType.command || type == DownloadType.gallery) return false
        if (downloaderOverride.containsMatchIn(extraCommands)) return false
        return listOfNotNull(url, selectedUrl).any {
            it.substringBefore('?').substringBefore('#').endsWith(".m3u8", ignoreCase = true)
        }
    }

    private val downloaderOverride = Regex(
        """(?:^|\s)--(?:(?:external-)?downloader(?:-args)?|hls-prefer-(?:native|ffmpeg))(?:=|\s|$)"""
    )

    // FFmpegFD uses stream copy. Keep partially usable packets and existing PTS.
    const val INPUT = "-fflags +genpts -err_detect ignore_err"
    const val VIDEO_SYNC = "-fps_mode:v vfr"
    // Only for re-encoding: filtering a copied audio track makes FFmpeg abort.
    const val RECODE_SYNC = "$VIDEO_SYNC -af aresample=async=1"
}
