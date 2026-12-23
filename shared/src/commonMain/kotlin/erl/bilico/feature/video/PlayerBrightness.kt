package erl.bilico.feature.video

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import erl.bilico.platform.writeScreenBrightness

/**
 * 根节点全局兜底：栈顶一旦不再是活跃播放页（含开始侧滑返回预览、退回首页、被其他页面盖住、
 * 收进融合球、进入画中画），立即归还系统亮度，防止任何情况下影响整个 App 亮度。
 */
@Composable
internal fun PlayerWindowBrightnessEffect(active: Boolean) {
    var wasActive by remember { mutableStateOf(false) }
    LaunchedEffect(active) {
        if (wasActive && !active) {
            writeScreenBrightness(-1f)
        }
        wasActive = active
    }
}
