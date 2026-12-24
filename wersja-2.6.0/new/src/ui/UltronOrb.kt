package com.locospanish.ai.ui

import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.locospanish.ai.model.VoicePhase
import com.locospanish.ai.tutor.LessonBoard
import kotlin.math.*
import kotlin.random.Random

/** Chmura czerwonego pyłu z siecią neuronów w środku. Zagniata się w spoczynku, faluje od głosu i zwija przy myśleniu. */
private class OrbModel {
    val n = 5200
    private val rnd = Random(11)
    private val dir = FloatArray(n * 3); private val depth = FloatArray(n); private val shine = FloatArray(n); private val lag = FloatArray(n)
    private val nn = 120
    private val node = FloatArray(nn * 3)
    private val edges: IntArray
    private val edgeSeed: FloatArray
    val buckets = Array(LEVELS) { FloatArray(n * 2) }; val counts = IntArray(LEVELS)
    val lines = FloatArray(nn * 3 * 4); var lineCount = 0
    val sparks = FloatArray(nn * 3 * 2); var sparkCount = 0
    private val scr = FloatArray(nn * 2)
    private var yaw = 0f; private var phi = 0f; private var th = 0f; private var beat = 0f
    private var morph = 0f; private var ripple = 0f; private var fire = .15f; private var bright = .85f; private var spin = .35f; private var scatter = 0f; private var loud = 0f
    var spinAngle = 0f; var glow = .3f

    init {
        for (i in 0 until n) { val z = rnd.nextFloat() * 2 - 1; val a = rnd.nextFloat() * TAU; val r = sqrt(1 - z * z)
            dir[3 * i] = r * cos(a); dir[3 * i + 1] = z; dir[3 * i + 2] = r * sin(a)
            depth[i] = rnd.nextFloat().pow(3) * .12f; shine[i] = rnd.nextFloat().pow(2) * .9f + .1f; lag[i] = rnd.nextFloat().pow(3) }
        for (i in 0 until nn) { val r = .2f + .6f * rnd.nextFloat().pow(.6f); val z = rnd.nextFloat() * 2 - 1; val a = rnd.nextFloat() * TAU; val q = sqrt(1 - z * z)
            node[3 * i] = r * q * cos(a); node[3 * i + 1] = r * z; node[3 * i + 2] = r * q * sin(a) }
        val e = LinkedHashSet<Int>()
        for (i in 0 until nn) (0 until nn).filter { it != i }.sortedBy { j -> (0..2).sumOf { k -> (node[3 * i + k] - node[3 * j + k]).toDouble().pow(2) } }.take(3).forEach { j -> e.add(min(i, j) * nn + max(i, j)) }
        edges = e.toIntArray(); edgeSeed = FloatArray(edges.size) { rnd.nextFloat() }
    }

    fun step(phase: VoicePhase, dt: Float, mic: Float) {
        val k = 1 - exp(-dt / .32f)
        fun ease(v: Float, t: Float) = v + (t - v) * k
        val think = phase == VoicePhase.THINKING || phase == VoicePhase.CONNECTING || phase == VoicePhase.RECONNECTING
        val speak = phase == VoicePhase.SPEAKING; val listen = phase == VoicePhase.LISTENING; val error = phase == VoicePhase.ERROR
        beat += dt * 9f
        val voice = if (speak) .35f + .65f * abs(sin(beat) * (.6f + .4f * sin(beat * .39f + 1f))) else if (listen) mic else 0f
        loud += (voice - loud) * (1 - exp(-dt / .08f))
        morph = ease(morph, if (think) .75f else if (speak) .42f else if (error) .2f else .06f)
        ripple = ease(ripple, if (listen) 1f else if (speak) .5f else 0f)
        fire = ease(fire, if (think) .75f else if (speak) .6f else if (listen) .32f else .14f)
        bright = ease(bright, if (error) .55f else if (speak || think) 1.15f else 1f)
        spin = ease(spin, if (think) 1.5f else if (speak) .8f else if (error) .15f else .45f)
        scatter = ease(scatter, if (error) 1f else 0f)
        yaw += dt * spin * .55f; phi += dt * (.35f + spin * .7f); th += dt * .26f; spinAngle += dt * spin * 22f
        glow = .25f + .35f * loud + .2f * fire
    }

    private fun warp(px: Float, py: Float, pz: Float, f: Float, t: Float, out: FloatArray) {
        var x = px; var y = py; var z = pz
        if (t > .001f) {
            val a = t * (2.2f * y + 1.1f * sin(f + 1.8f * x)); val ca = cos(a); val sa = sin(a)
            val x2 = x * ca + z * sa; z = -x * sa + z * ca; x = x2
            val b = t * (1.2f * sin(f + 1.4f * y) + .7f * x); val cb = cos(b); val sb = sin(b)
            val x3 = x * cb - y * sb; y = x * sb + y * cb; x = x3
            x += t * .34f * sin(1.3f * y + f); z += t * .34f * sin(1.2f * x + f * 2f + .5f)
        }
        val cy = cos(yaw); val sy = sin(yaw); val rx = x * cy + z * sy; val rz = -x * sy + z * cy
        out[0] = rx; out[1] = y * CP - rz * SP; out[2] = y * SP + rz * CP
    }
    private val tmp = FloatArray(3)

    fun build(cx: Float, cy: Float, radius: Float) {
        counts.fill(0)
        val rip = ripple * (.25f + 1.6f * loud)
        for (i in 0 until n) {
            val bx = dir[3 * i]; val by = dir[3 * i + 1]; val bz = dir[3 * i + 2]
            var nz = .10f * sin(2.1f * bx + 1.3f * by + th * 3f) * cos(1.7f * bz - th * 6f) + .07f * sin(3.3f * by - 2.2f * bz + th * 8f + 1f) +
                .11f * (1 - .6f * morph) * sin(2.6f * bx - 1.9f * bz + 2f * th) * (1 - by * by) + .05f * sin(4.1f * bz + 2.7f * bx - th * 9f)
            nz += rip * (.05f * sin(6f * by + 4f * bx + beat) + .035f * sin(8f * bz - 5f * by - beat * 1.3f))
            var r = .86f * (1 + nz + .07f * loud) * (1 - depth[i])
            if (scatter > .01f) r *= 1 + scatter * .3f * sin(9f * bx + 7f * by + phi * 2f) * lag[i]
            warp(bx * r, by * r, bz * r, phi - lag[i] * (.12f + .5f * morph), morph, tmp)
            val p = 3.4f / (3.4f - tmp[2])
            // światło z lewej góry i karmazynowa krawędź po stronie cienia
            val len = max(.001f, sqrt(tmp[0] * tmp[0] + tmp[1] * tmp[1] + tmp[2] * tmp[2]))
            val lit = (-.55f * tmp[0] - .5f * tmp[1] + .5f * tmp[2]) / len
            val edge = 1 - abs(tmp[2]) / len
            val w = (.10f + .62f * max(0f, lit) + .55f * edge * edge * edge) * (.45f + .55f * shine[i]) * bright * (1 + .5f * loud)
            val b = (w * LEVELS).toInt().coerceIn(0, LEVELS - 1)
            val c = counts[b]; buckets[b][2 * c] = cx + tmp[0] * radius * p; buckets[b][2 * c + 1] = cy + tmp[1] * radius * p; counts[b] = c + 1
        }
        for (i in 0 until nn) { warp(node[3 * i], node[3 * i + 1], node[3 * i + 2], phi, morph * .8f, tmp); val p = 3.4f / (3.4f - tmp[2])
            scr[2 * i] = cx + tmp[0] * radius * p; scr[2 * i + 1] = cy + tmp[1] * radius * p }
        lineCount = 0; sparkCount = 0
        for (e in edges.indices) {
            val a = edges[e] / nn; val b = edges[e] % nn; val s = edgeSeed[e]
            val o = lineCount * 4; if (o + 4 > lines.size) break
            lines[o] = scr[2 * a]; lines[o + 1] = scr[2 * a + 1]; lines[o + 2] = scr[2 * b]; lines[o + 3] = scr[2 * b + 1]; lineCount++
            if (s < fire) { val u = ((phi * (.5f + s) + s * 17f) % 1f + 1f) % 1f; val q = sparkCount * 2
                sparks[q] = lines[o] + (lines[o + 2] - lines[o]) * u; sparks[q + 1] = lines[o + 1] + (lines[o + 3] - lines[o + 1]) * u; sparkCount++ }
        }
    }
    companion object { const val LEVELS = 6; const val TAU = 6.2831855f; val CP = cos(.32f); val SP = sin(.32f) }
}

private val RAMP = intArrayOf(0x8C4A0608.toInt(), 0xB0800C0E.toInt(), 0xC8BE1612.toInt(), 0xDCFF3422.toInt(), 0xF0FF7A55.toInt(), 0xFFFFD2BE.toInt())

@Composable fun UltronOrb(phase: VoicePhase, height: Dp) {
    val model = remember { OrbModel() }
    val live = rememberUpdatedState(phase)
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) withFrameNanos { now ->
            // około 30 klatek na sekundę wystarcza i oszczędza baterię
            if (now - last >= 30_000_000L) { val dt = if (last == 0L) .033f else ((now - last) / 1e9f).coerceAtMost(.1f); last = now
                model.step(live.value, dt, LessonBoard.micLevel); frame = now }
        }
    }
    val dust = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) } }
    Canvas(Modifier.fillMaxWidth().height(height)) {
        if (frame < 0) return@Canvas
        val c = Offset(size.width / 2, size.height / 2); val radius = size.minDimension * .37f; val px = density
        model.build(c.x, c.y, radius)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFF2A1F).copy(alpha = model.glow * .55f), Color(0xFF7A0A08).copy(alpha = .22f), Color.Transparent), c, radius * 1.9f), radius * 1.9f, c)
        val ring = Color(0xFFFF4A38)
        drawCircle(ring.copy(alpha = .16f), radius * 1.24f, c, style = Stroke(px))
        for (k in 0 until 3) drawArc(ring.copy(alpha = .5f), model.spinAngle * (if (k == 1) -1 else 1) + k * 130f, if (k == 1) 26f else 44f, false,
            Offset(c.x - radius * (1.24f + .07f * k), c.y - radius * (1.24f + .07f * k)), androidx.compose.ui.geometry.Size(radius * 2 * (1.24f + .07f * k), radius * 2 * (1.24f + .07f * k)), style = Stroke(1.6f * px))
        for (k in 0 until 24) { val a = k * 15 * PI.toFloat() / 180; val r1 = radius * 1.30f; val r2 = radius * if (k % 6 == 0) 1.38f else 1.33f
            drawLine(ring.copy(alpha = .35f), Offset(c.x + r1 * cos(a), c.y + r1 * sin(a)), Offset(c.x + r2 * cos(a), c.y + r2 * sin(a)), px) }
        drawIntoCanvas { canvas ->
            val n = canvas.nativeCanvas
            dust.strokeWidth = .8f * px; dust.color = 0x66FF3A28; n.drawLines(model.lines, 0, model.lineCount * 4, dust)
            for (b in 0 until OrbModel.LEVELS) { dust.color = RAMP[b]; dust.strokeWidth = (if (b > 3) 1.7f else 1.3f) * px; n.drawPoints(model.buckets[b], 0, model.counts[b] * 2, dust) }
            dust.color = 0x55FF8A50; dust.strokeWidth = 7f * px; n.drawPoints(model.sparks, 0, model.sparkCount * 2, dust)
            dust.color = 0xFFFFE6C8.toInt(); dust.strokeWidth = 2.4f * px; n.drawPoints(model.sparks, 0, model.sparkCount * 2, dust)
        }
    }
}
