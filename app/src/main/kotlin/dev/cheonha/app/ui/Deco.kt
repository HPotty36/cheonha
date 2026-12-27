package dev.cheonha.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.cheonha.app.update.UpdateState
import dev.cheonha.app.update.Updater
import dev.cheonha.core.World

/** 화면 한쪽에 세로로 흐리게 까는 큰 글자. 빈 곳을 채우되 읽는 데 걸리지 않게 아주 옅다. */
@Composable
fun Watermark(text: String, modifier: Modifier = Modifier, size: Int = 92) {
    val color = P.ink.copy(alpha = if (P.dark) 0.09f else 0.06f)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        for (ch in text) {
            Text(ch.toString(), style = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = size.sp, lineHeight = (size * 1.08f).sp), color = color)
        }
    }
}

/** 도시와 길만 그린 작은 지도. colorOf 가 null 을 주면 주인 없는 도시로 그린다. */
@Composable
fun MiniMap(modifier: Modifier, faint: Boolean = false, colorOf: (Int) -> Color?) {
    val p = P
    Canvas(modifier) {
        val s = minOf(size.width / 100f, size.height / 112f)
        fun at(x: Int, y: Int) = Offset(size.width / 2f + (x - 47f) * s, size.height / 2f + (y - 53f) * s)
        val defs = World.cityDefs
        val a = if (faint) 0.5f else 1f
        for (d in defs) {
            val c = colorOf(d.id) ?: continue
            drawCircle(c.copy(alpha = 0.13f * a), s * 7.5f, at(d.x, d.y))
        }
        for ((x, y, water) in World.roads) {
            val same = colorOf(x)?.takeIf { it == colorOf(y) }
            drawLine(
                same?.copy(alpha = 0.6f * a) ?: (if (water) p.water else p.line).copy(alpha = a),
                at(defs[x].x, defs[x].y), at(defs[y].x, defs[y].y), strokeWidth = (if (same != null) 2f else 1f).dp.toPx(),
            )
        }
        for (d in defs) {
            val c = colorOf(d.id)
            drawCircle((c ?: p.sub).copy(alpha = if (c == null) 0.5f * a else a), (if (c == null) 2f else 3.2f).dp.toPx(), at(d.x, d.y))
        }
    }
}

/** 새 버전이 있을 때와 받는 동안만 보이는 한 줄. always 면 상태가 없어도 지금 버전을 보여 준다. */
@Composable
fun UpdateLine(updater: Updater, modifier: Modifier = Modifier, always: Boolean = false) {
    val p = P
    val s = updater.state
    if (!always && (s == UpdateState.Idle || s == UpdateState.Checking || s == UpdateState.Latest)) return
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            when (s) {
                is UpdateState.Available -> { Tx("새 버전 ${s.version}", T.bodyB); Tx("지금 ${updater.current} · %.1fMB".format(s.size / 1048576f), T.label, p.sub) }
                is UpdateState.Downloading -> { Tx("${s.version} 내려받는 중 ${s.percent}%", T.bodyB); Spacer(Modifier.height(6.dp)); Meter(s.percent / 100f, p.ink, Modifier.width(160.dp)) }
                is UpdateState.Installing -> { Tx("${s.version} 설치 준비 중", T.bodyB); Tx("설치 확인 창에서 업데이트를 누르십시오. 창이 뜨지 않으면 '다시 시도'를 누르십시오.", T.label, p.sub) }
                is UpdateState.NeedPermission -> { Tx("${s.version} 설치 허용 필요", T.bodyB); Tx("설정에서 이 앱의 '앱 설치 허용'을 켠 뒤 돌아와 업데이트를 누르십시오. 처음 한 번만 하면 됩니다.", T.label, p.sub) }
                is UpdateState.Failed -> { Tx("업데이트", T.bodyB); Tx(s.message, T.label, p.bad) }
                UpdateState.Checking -> { Tx("업데이트", T.bodyB); Tx("새 버전 확인 중", T.label, p.sub) }
                UpdateState.Latest -> { Tx("업데이트", T.bodyB); Tx("${updater.current} · 최신 버전입니다.", T.label, p.sub) }
                UpdateState.Idle -> { Tx("업데이트", T.bodyB); Tx("지금 버전 ${updater.current}", T.label, p.sub) }
            }
        }
        Spacer(Modifier.width(10.dp))
        when (s) {
            is UpdateState.Available -> Btn("업데이트", primary = true) { updater.install() }
            is UpdateState.NeedPermission -> Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
                Btn("설정 열기", primary = true) { updater.openPermission() }
                Btn("업데이트") { updater.install() }
            }
            is UpdateState.Installing -> Btn("다시 시도") { updater.install() }
            is UpdateState.Downloading, UpdateState.Checking -> {}
            is UpdateState.Failed -> Btn("다시 시도") { updater.retry() }
            else -> if (always) Btn("새 버전 확인") { updater.check(manual = true) }
        }
    }
}
