package erl.bilico.feature.video

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import erl.bilico.platform.platformNeedsSurfaceViewGuard
import erl.bilico.ui.LocalNavEntry

/**
 * Android SurfaceView（HDR 或省电渲染）靠在窗口上挖洞露出底下的视频层，
 * 放进离屏图层后洞只挖在图层里，画面会消失，转场期间与弹窗模糊需标记保护；
 * 同时单独标记真 HDR 播放，以便退出时正确恢复窗口默认色域。
 * iOS 使用 AVPlayerLayer 合成，无挖洞限制。
 */
@Composable
internal fun RegisterSurfaceViewEntry(surfaceView: Boolean, hdrVideo: Boolean = surfaceView) {
    if (!platformNeedsSurfaceViewGuard) return
    val navEntry = LocalNavEntry.current
    DisposableEffect(navEntry, surfaceView, hdrVideo) {
        if (surfaceView) navEntry?.hasSurfaceView = true
        if (hdrVideo) navEntry?.hasHdrSurface = true
        onDispose {
            if (surfaceView) navEntry?.hasSurfaceView = false
            if (hdrVideo) navEntry?.hasHdrSurface = false
        }
    }
}
