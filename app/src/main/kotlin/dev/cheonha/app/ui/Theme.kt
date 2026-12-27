package dev.cheonha.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.cheonha.app.R

class Palette(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val raised: Color,
    val ink: Color,
    val sub: Color,
    val line: Color,
    val good: Color,
    val warn: Color,
    val bad: Color,
    val water: Color,
)

private val Light = Palette(
    false, Color(0xFFF6F5F2), Color(0xFFFFFFFF), Color(0xFFEFEDE8), Color(0xFF1B1B1B), Color(0xFF75726B),
    Color(0xFFE2DFD8), Color(0xFF2E7D4F), Color(0xFFB7791F), Color(0xFFC0392B), Color(0xFF7FA9C9),
)
private val Dark = Palette(
    true, Color(0xFF000000), Color(0xFF111111), Color(0xFF1C1C1C), Color(0xFFF2F1EE), Color(0xFF8E8B85),
    Color(0xFF2A2A2A), Color(0xFF5BBF85), Color(0xFFE0A84A), Color(0xFFEF6A5B), Color(0xFF4F7FA3),
)

val LocalPalette = staticCompositionLocalOf { Light }
val P: Palette @Composable get() = LocalPalette.current

/** 세력 색. 시나리오 데이터의 색 번호와 짝이다. */
val FactionColors = listOf(
    Color(0xFF6A6A78), Color(0xFF2F5DA8), Color(0xFFC9A227), Color(0xFFB05FA0), Color(0xFF3F9B8E),
    Color(0xFFC8372D), Color(0xFF3E8E41), Color(0xFF7FA6C9), Color(0xFFA9825A), Color(0xFF6C7BD0),
    Color(0xFFD17A9B), Color(0xFF8A5A2B), Color(0xFFD9822B), Color(0xFF7B5EA7), Color(0xFF4FA3B5),
    Color(0xFF9AA33A), Color(0xFFC06C54), Color(0xFF4B6B8A), Color(0xFF6B8F5E), Color(0xFFB58BC9),
)

fun factionColor(i: Int): Color = FactionColors[i.mod(FactionColors.size)]

val Pretendard = FontFamily(
    Font(R.font.pretendard_regular, FontWeight.Normal),
    Font(R.font.pretendard_semibold, FontWeight.SemiBold),
    Font(R.font.pretendard_bold, FontWeight.Bold),
)

private fun style(size: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Pretendard, fontSize = size.sp, fontWeight = weight, fontFeatureSettings = "tnum", lineHeight = (size * 1.4f).sp)

object T {
    val display = style(30, FontWeight.Bold)
    val title = style(20, FontWeight.Bold)
    val head = style(16, FontWeight.SemiBold)
    val body = style(15)
    val bodyB = style(15, FontWeight.SemiBold)
    val small = style(13)
    val label = style(12)
}

@Composable
fun CheonhaTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val p = if (dark) Dark else Light
    val scheme = if (dark) darkColorScheme(primary = p.ink, onPrimary = p.bg, background = p.bg, surface = p.surface, onSurface = p.ink, surfaceVariant = p.raised, outline = p.line)
    else lightColorScheme(primary = p.ink, onPrimary = p.bg, background = p.bg, surface = p.surface, onSurface = p.ink, surfaceVariant = p.raised, outline = p.line)
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

@Composable
fun Tx(text: String, style: TextStyle = T.body, color: Color = P.ink, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) {
    Text(text, modifier = modifier, style = style, color = color, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

@Composable
fun Btn(text: String, modifier: Modifier = Modifier, primary: Boolean = false, enabled: Boolean = true, compact: Boolean = false, onClick: () -> Unit) {
    val p = P
    val bg = when { !enabled -> p.raised; primary -> p.ink; else -> p.surface }
    val fg = when { !enabled -> p.sub; primary -> p.bg; else -> p.ink }
    Box(
        modifier
            .heightIn(min = 46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .then(if (primary || !enabled) Modifier else Modifier.border(1.dp, p.line, RoundedCornerShape(12.dp)))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = if (compact) 4.dp else 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Tx(text, T.bodyB, fg, maxLines = 1) }
}

@Composable
fun Chip(text: String, selected: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val p = P
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) p.ink else p.surface)
            .then(if (selected) Modifier else Modifier.border(1.dp, p.line, RoundedCornerShape(50)))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) { Tx(text, T.small, if (selected) p.bg else if (enabled) p.ink else p.sub, maxLines = 1) }
}

@Composable
fun Dot(color: Color, size: Int = 10) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(color))
}

@Composable
fun Meter(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(modifier.heightIn(min = 3.dp, max = 6.dp).clip(RoundedCornerShape(3.dp)).background(P.raised)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(6.dp).clip(RoundedCornerShape(3.dp)).background(color))
    }
}

@Composable
fun Divider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(P.line))
}

@Composable
fun Toggle(checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = P
    Switch(
        checked, onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = p.bg, checkedTrackColor = p.ink, checkedBorderColor = p.ink,
            uncheckedThumbColor = p.sub, uncheckedTrackColor = p.raised, uncheckedBorderColor = p.sub,
        ),
    )
}

/** 값과 이름을 위아래로 둔 한 칸 */
@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = P.ink, note: String = "", meter: Float = -1f) {
    Column(modifier) {
        Tx(label, T.label, P.sub, maxLines = 1)
        Row(verticalAlignment = Alignment.Bottom) {
            Tx(value, T.bodyB, valueColor, maxLines = 1)
            if (note.isNotEmpty()) {
                Spacer(Modifier.width(4.dp))
                Tx(note, T.label, P.sub, maxLines = 1)
            }
        }
        if (meter >= 0f) Meter(meter, if (valueColor == P.ink) P.sub else valueColor, Modifier.padding(top = 3.dp, end = 14.dp).fillMaxWidth().height(3.dp))
    }
}

/** 화면 아래에서 올라오는 시트. 바깥을 누르면 닫힌다. */
@Composable
fun Sheet(visible: Boolean, onClose: () -> Unit, title: String, onBack: (() -> Unit)? = null, closable: Boolean = true, content: @Composable () -> Unit) {
    val p = P
    BackHandler(enabled = visible) { if (onBack != null) onBack() else onClose() }
    AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (p.dark) 0.6f else 0.35f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        )
    }
    AnimatedVisibility(visible, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            val maxH = (LocalConfiguration.current.screenHeightDp * 0.82f).dp
            Column(
                Modifier.fillMaxWidth().heightIn(max = maxH)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(p.surface)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .navigationBarsPadding()
                    .padding(top = 8.dp),
            ) {
                Box(Modifier.align(Alignment.CenterHorizontally).width(36.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(p.line))
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onBack != null) {
                            Tx("‹", T.title, p.sub, Modifier.clip(CircleShape).clickable(onClick = onBack).padding(horizontal = 10.dp))
                        }
                        Tx(title, T.head)
                    }
                    if (closable) Tx("닫기", T.small, p.sub, Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClose).padding(8.dp))
                }
                content()
            }
        }
    }
}

/** 되돌릴 수 없는 일을 하기 전에 한 번 묻는다. message 가 비어 있으면 닫혀 있다. */
@Composable
fun ConfirmSheet(message: String, yes: String, onYes: () -> Unit, onNo: () -> Unit) {
    Sheet(message.isNotEmpty(), onClose = onNo, title = "확인") {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
            Tx(message, T.body)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn("취소", Modifier.weight(1f), onClick = onNo)
                Btn(yes, Modifier.weight(1f), primary = true, onClick = onYes)
            }
        }
    }
}

fun stars(n: Int): String = "★".repeat(n) + "☆".repeat((5 - n).coerceAtLeast(0))
