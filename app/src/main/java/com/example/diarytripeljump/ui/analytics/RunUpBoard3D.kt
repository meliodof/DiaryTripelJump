package com.example.diarytripeljump.ui.analytics

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import com.example.diarytripeljump.data.RunUpShot
import com.example.diarytripeljump.data.formatNumber
import com.example.diarytripeljump.ui.components.V3
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * «Попадания на разбеге» в 3D: вырезанный кусок дорожки с бруском и пластилиновым валиком, всё полупрозрачное,
 * как из стекла, но объёмное: видна толщина дорожки, брусок и пластилин — бруски, уходящие внутрь дорожки,
 * у всех граней светлые рёбра. Попытки — тепловые отпечатки стопы: чем чаще носок приходился на это место,
 * тем теплее отпечаток (синий → зелёный → жёлтый → красный). Текстуры строятся процедурно (шум), перспектива —
 * проективное наложение текстуры на участки плоскости (Matrix.setPolyToPoly), без сторонних библиотек и файлов.
 *
 * Мир в метрах: x — поперёк дорожки, y — вверх, z — по ходу разбега. Брусок: z от 0 до 0,20; линия заступа —
 * z = 0,20; пластилин — от 0,20 до 0,30. Носок отпечатка стоит там, куда пришлась нога: заступ на N стоп — на N стоп
 * за линией заступа, недоступ на N стоп — на N стоп до начала бруска. Поперёк дорожки место попадания не вводится,
 * поэтому все отпечатки — по центру дорожки, без разброса.
 */
/** Длина «стопы» разбега в метрах: в дневнике отклонение вводится в стопах спортсмена. */
private const val FOOT = 0.30f
private const val BOARD_HALF = 0.61f
private const val LINE = 0.05f
private const val SLAB_HALF = 0.80f
private const val TARTAN = 0.013f
private const val BASE = 0.11f
private const val PLAST_Y = 0.007f
private const val NEAR = 0.05f

/** Глубина бруска и пластилина внутрь дорожки: в стекле они видны как бруски. */
private const val BOARD_DEPTH = 0.10f

/** Отпечаток стопы: длина шиповки и ширина подошвы, носок — в месте попадания. */
private const val PRINT_L = 0.27f
private const val PRINT_W = 0.10f
/** Где на дорожке носок толчковой ноги при отклонении [feet] стоп. */
fun toeZ(feet: Double): Float = when {
    feet > 0 -> 0.20f + feet.toFloat() * FOOT
    feet < 0 -> feet.toFloat() * FOOT
    else -> 0.13f
}

/** Цвет тепловой карты, как в футболе: синий — редко, зелёный, жёлтый, красный — чаще всего. */
fun heatColor(d: Float): Color {
    val stops = listOf(0f to Color(0xFF2E7DFF), 0.35f to Color(0xFF22C55E), 0.65f to Color(0xFFFACC15), 1f to Color(0xFFEF4444))
    val v = d.coerceIn(0f, 1f)
    val i = stops.indexOfLast { it.first <= v }.coerceIn(0, stops.size - 2)
    val (a, ca) = stops[i]
    val (b, cb) = stops[i + 1]
    return androidx.compose.ui.graphics.lerp(ca, cb, ((v - a) / (b - a)).coerceIn(0f, 1f))
}

/**
 * Ступень шкалы: сколько попаданий в одно место ([from]–[to]) и её цвет по тепловой шкале ([level] от 0 до 1).
 * Подпись — число или диапазон: «3» или «4–6».
 */
data class HeatBin(val from: Int, val to: Int, val level: Float) {
    val label: String get() = if (from == to) "$from" else "$from–$to"
    val color: Color get() = heatColor(level)
}

/**
 * Шкала цветов в попаданиях: зависит от того, сколько попыток в самом частом месте за выбранный охват ([maxCount]).
 * До 6 — своя ступень на каждое число (1, 2, 3…), больше — 5 ступеней диапазонами (1–4, 5–8…).
 * Самая редкая ступень — синяя, самая частая — красная.
 */
fun heatBins(maxCount: Int): List<HeatBin> {
    if (maxCount <= 0) return emptyList()
    if (maxCount == 1) return listOf(HeatBin(1, 1, 1f))
    if (maxCount <= 6) return (1..maxCount).map { HeatBin(it, it, (it - 1f) / (maxCount - 1)) }
    val k = 5
    val bounds = (0..k).map { 1 + Math.round((maxCount - 1) * it / k.toDouble()).toInt() }   // 1 … maxCount
    return (0 until k).map { i ->
        val from = if (i == 0) 1 else bounds[i] + 1
        val to = if (i == k - 1) maxCount else bounds[i + 1]
        HeatBin(from, max(from, to), i / (k - 1f))
    }.distinctBy { it.from }
}

/** Ступень шкалы для места, куда попадали [count] раз. */
fun List<HeatBin>.binFor(count: Int): HeatBin = firstOrNull { count in it.from..it.to } ?: last()

/** Сколько попыток пришлось на каждое место (отклонение в стопах). Поперёк дорожки разброса нет. */
fun placeCounts(feet: List<Double>): Map<Double, Int> = feet.groupingBy { it }.eachCount()
// ------------------------------------------------------------------ процедурные текстуры

private fun hash(x: Int, y: Int, s: Int): Float {
    var h = x * 374761393 + y * 668265263 + s * 982451653
    h = (h xor (h ushr 13)) * 1274126177
    h = h xor (h ushr 16)
    return (h and 0x7fffffff) / 2147483647f
}

/** Значение шума с периодом [px] × [py] клеток решётки — текстуры-плитки стыкуются без шва. */
private fun vnoise(x: Float, y: Float, px: Int, py: Int, s: Int): Float {
    val xi = floor(x).toInt(); val yi = floor(y).toInt()
    val fx = x - xi; val fy = y - yi
    fun h(a: Int, b: Int) = hash(Math.floorMod(a, px), Math.floorMod(b, py), s)
    val u = fx * fx * (3 - 2 * fx); val v = fy * fy * (3 - 2 * fy)
    val a = h(xi, yi) + (h(xi + 1, yi) - h(xi, yi)) * u
    val b = h(xi, yi + 1) + (h(xi + 1, yi + 1) - h(xi, yi + 1)) * u
    return a + (b - a) * v
}

private fun fbm(x: Float, y: Float, px: Int, py: Int, s: Int, octaves: Int = 4): Float {
    var sum = 0f; var amp = 0.5f; var f = 1f; var norm = 0f
    for (o in 0 until octaves) {
        sum += amp * vnoise(x * f, y * f, px * f.toInt(), py * f.toInt(), s + o * 17)
        norm += amp; amp *= 0.5f; f *= 2f
    }
    return sum / norm
}

private fun argb(a: Float, r: Float, g: Float, b: Float): Int {
    fun c(v: Float) = (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
    return (c(a) shl 24) or (c(r) shl 16) or (c(g) shl 8) or c(b)
}

private fun bitmap(w: Int, h: Int, px: IntArray): Bitmap =
    Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { setPixels(px, 0, w, 0, 0, w, h); setHasMipMap(true) }

/** Набор текстур сцены; строится один раз в фоне (доли секунды) и живёт до конца процесса. */
class BoardTextures(val tartan: Bitmap, val board: Bitmap, val plasticine: Bitmap, val ring: Bitmap, val foot: Bitmap) {
    companion object {
        @Volatile private var cached: BoardTextures? = null
        val ready: BoardTextures? get() = cached

        fun get(): BoardTextures = cached ?: synchronized(this) { cached ?: build().also { cached = it } }

        private fun build(): BoardTextures {
            // тартан: полиуретан с вкраплениями крошки EPDM, рельеф освещён сбоку (плитка 512 px = 0,5 м, 1 px ≈ 1 мм)
            val n = 512
            val height = FloatArray(n * n)
            for (y in 0 until n) for (x in 0 until n) {
                height[y * n + x] = 0.55f * hash(x / 2, y / 2, 3) + 0.3f * fbm(x / 6f, y / 6f, 86, 86, 5, 2) + 0.15f * hash(x, y, 4)
            }
            val tartan = IntArray(n * n)
            for (y in 0 until n) for (x in 0 until n) {
                val h = height[y * n + x]
                val slope = h - height[y * n + (x + n - 1) % n] + 0.6f * (h - height[((y + n - 1) % n) * n + x])
                val light = 0.93f + 0.55f * slope
                val tone = 0.92f + 0.14f * fbm(x / 96f, y / 96f, 5, 5, 1, 3)
                val g = hash(x / 2, y / 2, 7)
                val k = light * tone * when {
                    g < 0.05f -> 0.62f
                    g > 0.975f -> 1.18f
                    else -> 1f
                }
                tartan[y * n + x] = argb(1f, 0.64f * k, 0.22f * k, 0.16f * k)
            }
            // брусок: белая краска по дереву, волокна вдоль бруска, лёгкая затёртость и потемневшие кромки
            val bw = 1024; val bh = 168
            val board = IntArray(bw * bh)
            for (y in 0 until bh) for (x in 0 until bw) {
                val grain = 0.982f + 0.018f * sin(y * 0.55f + 9f * fbm(x / 160f, y / 18f, 7, 10, 31, 3))
                val wear = fbm(x / 70f, y / 30f, 15, 6, 33, 4)
                val dust = 0.04f * fbm(x / 12f, y / 12f, 86, 14, 37, 3)
                var k = grain * (0.965f - 0.05f * max(0f, wear - 0.6f) * 4f) - dust
                val edge = min(min(x, bw - 1 - x), min(y, bh - 1 - y))
                if (edge < 6) k *= 0.80f + 0.03f * edge
                board[y * bw + x] = argb(1f, 0.94f * k, 0.93f * k, 0.89f * k)
            }
            // пластилин: светло-серая масса с мягкими неровностями и следами выравнивания шпателем
            val pw = 1024; val ph = 86
            val plast = IntArray(pw * ph)
            for (y in 0 until ph) for (x in 0 until pw) {
                val lump = fbm(x / 50f, y / 20f, 21, 5, 41)
                val smear = fbm(x / 8f, y / 60f, 128, 2, 43, 2)
                val k = 0.84f + 0.12f * lump - 0.06f * smear
                plast[y * pw + x] = argb(1f, 0.82f * k, 0.82f * k, 0.78f * k)
            }
            // кольцо: выбранное место и попытки на старте
            val gs = 96
            val ring = IntArray(gs * gs)
            for (y in 0 until gs) for (x in 0 until gs) {
                val d = hypot(x - gs / 2f + 0.5f, y - gs / 2f + 0.5f) / (gs / 2f)
                ring[y * gs + x] = argb((1f - abs(d - 0.88f) / 0.06f).coerceIn(0f, 1f), 1f, 1f, 1f)
            }
            // отпечаток стопы (носок вверху): ровный симметричный контур подошвы — скруглённый носок, плавное сужение
            // к своду и скруглённая пятка; теплее всего под подушечкой; цвет задаётся шкалой попаданий
            val fw = 128; val fh = 320
            val foot = IntArray(fw * fh)
            fun ease(a: Float, b: Float, t: Float): Float { val s = t.coerceIn(0f, 1f); return a + (b - a) * s * s * (3 - 2 * s) }
            fun cap(r: Float, d: Float): Float = r * kotlin.math.sqrt((1 - (d * d)).coerceAtLeast(0f))
            for (y in 0 until fh) for (x in 0 until fw) {
                val u = (x + 0.5f) / fw; val v = (y + 0.5f) / fh
                val hw = when {
                    v < 0.25f -> cap(0.44f, (0.25f - v) / 0.25f)
                    v < 0.50f -> 0.44f
                    v < 0.74f -> ease(0.44f, 0.32f, (v - 0.50f) / 0.24f)
                    v < 0.88f -> ease(0.32f, 0.37f, (v - 0.74f) / 0.14f)
                    else -> cap(0.37f, (v - 0.88f) / 0.12f)
                }
                // сглаженный край шириной в пару пикселей — без лесенки и перекоса
                val inside = ((hw - abs(u - 0.5f)) / 0.025f).coerceIn(0f, 1f)
                val ball = exp(-((v - 0.38f) / 0.18f).let { it * it })
                val a = inside * (0.45f + 0.5f * ball)
                foot[y * fw + x] = argb(a, 1f, 1f, 1f)
            }
            return BoardTextures(bitmap(n, n, tartan), bitmap(bw, bh, board), bitmap(pw, ph, plast), bitmap(gs, gs, ring), bitmap(fw, fh, foot))
        }
    }
}

// ------------------------------------------------------------------ камера

/** Камера, вращающаяся вокруг точки [target]: поворот [yaw], наклон [pitch] (градусы), расстояние [dist]. */
private class OrbitCamera(yaw: Float, pitch: Float, val dist: Float, val target: V3, val cx: Float, val cy: Float, val f: Float) {
    private val cyw = cos(yaw * PI / 180).toFloat(); private val syw = sin(yaw * PI / 180).toFloat()
    private val cp = cos(pitch * PI / 180).toFloat(); private val sp = sin(pitch * PI / 180).toFloat()

    fun view(p: V3): V3 {
        val x = p.x - target.x; val y = p.y - target.y; val z = p.z - target.z
        val x1 = x * cyw - z * syw; val z1 = x * syw + z * cyw
        return V3(x1, y * cp + z1 * sp, -y * sp + z1 * cp + dist)
    }

    fun project(p: V3): androidx.compose.ui.geometry.Offset? {
        val v = view(p)
        if (v.z < NEAR) return null
        return androidx.compose.ui.geometry.Offset(cx + v.x * f / v.z, cy - v.y * f / v.z)
    }
}

// ------------------------------------------------------------------ отрисовка

private class Painter(val nc: android.graphics.Canvas, val cam: OrbitCamera) {
    private val m = Matrix()
    private val path = android.graphics.Path()
    private val src = FloatArray(8)
    private val dst = FloatArray(8)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    /** Проецирует четырёхугольник; false — часть за камерой. Края расширены на [grow] px, чтобы не было щелей. */
    private fun quad(a: V3, b: V3, c: V3, d: V3, grow: Float = 0.6f): Boolean {
        val pts = listOf(a, b, c, d).map { cam.project(it) ?: return false }
        val mx = pts.sumOf { it.x.toDouble() }.toFloat() / 4; val my = pts.sumOf { it.y.toDouble() }.toFloat() / 4
        path.reset()
        pts.forEachIndexed { i, p ->
            dst[i * 2] = p.x; dst[i * 2 + 1] = p.y
            val l = max(1e-3f, hypot(p.x - mx, p.y - my))
            val ex = p.x + (p.x - mx) / l * grow; val ey = p.y + (p.y - my) / l * grow
            if (i == 0) path.moveTo(ex, ey) else path.lineTo(ex, ey)
        }
        path.close()
        return true
    }

    /**
     * Текстурированная горизонтальная плоскость y = [y] от (x0, z0) до (x1, z1), разбитая на nx × nz участков.
     * [u] и [v] переводят мировые координаты в пиксели текстуры; [alpha] — прозрачность. Участки рисуются в один
     * слой (saveLayer), чтобы на стыках полупрозрачных участков не было светлых швов.
     */
    fun plane(x0: Float, z0: Float, x1: Float, z1: Float, y: Float, shader: BitmapShader, nx: Int, nz: Int,
              u: (Float) -> Float, v: (Float) -> Float, alpha: Int = 255) {
        val layer = if (alpha < 255) nc.saveLayerAlpha(null, alpha) else -1
        paint.shader = shader; paint.alpha = 255; paint.colorFilter = null
        for (i in 0 until nx) for (j in 0 until nz) {
            val ax = x0 + (x1 - x0) * i / nx; val bx = x0 + (x1 - x0) * (i + 1) / nx
            val az = z0 + (z1 - z0) * j / nz; val bz = z0 + (z1 - z0) * (j + 1) / nz
            if (!quad(V3(ax, y, az), V3(bx, y, az), V3(bx, y, bz), V3(ax, y, bz))) continue
            src[0] = u(ax); src[1] = v(az); src[2] = u(bx); src[3] = v(az); src[4] = u(bx); src[5] = v(bz); src[6] = u(ax); src[7] = v(bz)
            m.setPolyToPoly(src, 0, dst, 0, 4)
            shader.setLocalMatrix(m)
            nc.drawPath(path, paint)
        }
        paint.shader = null
        if (layer >= 0) nc.restoreToCount(layer)
    }

    /** Ребро объёма: отрезок от [a] до [b] цвета [color]. */
    fun line(a: V3, b: V3, color: Int, width: Float) {
        val pa = cam.project(a) ?: return; val pb = cam.project(b) ?: return
        paint.shader = null; paint.colorFilter = null; paint.color = color
        paint.style = Paint.Style.STROKE; paint.strokeWidth = width
        nc.drawLine(pa.x, pa.y, pb.x, pb.y, paint)
        paint.style = Paint.Style.FILL
    }

    fun flat(a: V3, b: V3, c: V3, d: V3, color: Int, grow: Float = 0.6f) {
        if (!quad(a, b, c, d, grow)) return
        paint.shader = null; paint.colorFilter = null; paint.color = color
        nc.drawPath(path, paint)
    }

    /** Горизонтальный прямоугольник цвета [color] на высоте [y]. */
    fun rect(x0: Float, z0: Float, x1: Float, z1: Float, y: Float, color: Int, grow: Float = 0.6f) =
        flat(V3(x0, y, z0), V3(x1, y, z0), V3(x1, y, z1), V3(x0, y, z1), color, grow)

    /** Картинка [bmp] на поверхности: прямоугольник с центром (x, z), размером w × l метров, верх картинки — к +z. */
    fun decal(bmp: Bitmap, x: Float, z: Float, y: Float, w: Float, l: Float, tint: Int? = null, alpha: Int = 255) {
        if (!quad(V3(x - w / 2, y, z + l / 2), V3(x + w / 2, y, z + l / 2), V3(x + w / 2, y, z - l / 2), V3(x - w / 2, y, z - l / 2), 0f)) return
        src[0] = 0f; src[1] = 0f; src[2] = bmp.width.toFloat(); src[3] = 0f
        src[4] = bmp.width.toFloat(); src[5] = bmp.height.toFloat(); src[6] = 0f; src[7] = bmp.height.toFloat()
        m.setPolyToPoly(src, 0, dst, 0, 4)
        val sh = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).also { it.setLocalMatrix(m) }
        paint.shader = sh; paint.alpha = alpha
        paint.colorFilter = tint?.let { PorterDuffColorFilter(it, PorterDuff.Mode.SRC_IN) }
        nc.drawPath(path, paint)
        paint.shader = null; paint.colorFilter = null; paint.alpha = 255
    }
}

/** Прямоугольный объём сцены: границы и цвет стекла (RGB), сквозь грани видно то, что внутри и за ним. */
private class GlassBox(val x0: Float, val x1: Float, val y0: Float, val y1: Float, val z0: Float, val z1: Float, val r: Float, val g: Float, val b: Float) {
    val center = V3((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2)

    /** Грани: вершины, центр и освещённость (верх светлее, стороны — по повороту к свету). */
    fun faces(): List<Triple<List<V3>, V3, Float>> = listOf(
        Triple(listOf(V3(x0, y0, z0), V3(x1, y0, z0), V3(x1, y0, z1), V3(x0, y0, z1)), V3(center.x, y0, center.z), 0.45f),
        Triple(listOf(V3(x0, y0, z0), V3(x1, y0, z0), V3(x1, y1, z0), V3(x0, y1, z0)), V3(center.x, center.y, z0), 0.80f),
        Triple(listOf(V3(x0, y0, z1), V3(x1, y0, z1), V3(x1, y1, z1), V3(x0, y1, z1)), V3(center.x, center.y, z1), 0.60f),
        Triple(listOf(V3(x0, y0, z0), V3(x0, y0, z1), V3(x0, y1, z1), V3(x0, y1, z0)), V3(x0, center.y, center.z), 0.92f),
        Triple(listOf(V3(x1, y0, z0), V3(x1, y0, z1), V3(x1, y1, z1), V3(x1, y1, z0)), V3(x1, center.y, center.z), 0.65f)
    )

    fun edges(): List<Pair<V3, V3>> {
        val c = listOf(
            V3(x0, y0, z0), V3(x1, y0, z0), V3(x1, y0, z1), V3(x0, y0, z1),
            V3(x0, y1, z0), V3(x1, y1, z0), V3(x1, y1, z1), V3(x0, y1, z1)
        )
        return listOf(0 to 1, 1 to 2, 2 to 3, 3 to 0, 4 to 5, 5 to 6, 6 to 7, 7 to 4, 0 to 4, 1 to 5, 2 to 6, 3 to 7).map { (a, b) -> c[a] to c[b] }
    }
}

/**
 * 3D-вид попаданий на разбеге: кусок дорожки с бруском и пластилином — прозрачные, но объёмные, как из стекла.
 * Попытки — тепловые отпечатки стопы: носок там, куда пришлась нога (вдоль дорожки — ровно по введённым стопам,
 * поперёк — по центру, без разброса), цвет — от синего (редко) до красного (чаще всего в этом месте).
 * Палец вращает сцену, щипок приближает, двойное нажатие возвращает вид, нажатие на отпечаток выбирает
 * последнюю попытку в этом месте.
 */
@Composable
fun RunUpBoard3D(
    placed: List<Pair<RunUpShot, Int>>,
    median: Double,
    span: Double,
    picked: RunUpShot?,
    onPick: (RunUpShot?) -> Unit,
    start: Color,
    modifier: Modifier = Modifier
) {
    val tex by produceState(BoardTextures.ready) { if (value == null) value = withContext(Dispatchers.Default) { BoardTextures.get() } }
    // кусок дорожки: от недоступа на span стоп (с местом под пятку) до заступа на span стоп
    val zA = remember(span) { toeZ(-span) - PRINT_L - 0.12f }
    val zB = remember(span) { toeZ(span) + 0.22f }
    val home = remember(span) { 0.7f + 0.95f * (zB - zA) }
    var yaw by remember { mutableFloatStateOf(-30f) }
    var pitch by remember { mutableFloatStateOf(38f) }
    var dist by remember(span) { mutableFloatStateOf(home) }
    val target = remember(span) { V3(0f, -0.05f, (zA + zB) / 2) }
    fun camera(size: Size) = OrbitCamera(yaw, pitch, dist, target, size.width / 2, size.height * 0.42f, size.width * 1.05f)
    val shots = remember(placed) { placed.map { it.first } }
    val counts = remember(shots) { placeCounts(shots.map { it.feet }) }
    val bins = remember(counts) { heatBins(counts.values.maxOrNull() ?: 0) }
    // нажатие выбирает место (стопы), а из попыток в этом месте — самую свежую
    val spots = remember(shots) { shots.groupBy { it.feet }.mapValues { (_, list) -> list.maxBy { it.date } } }
    fun printCenter(feet: Double) = V3(0f, 0f, toeZ(feet) - PRINT_L / 2)

    Box(modifier) {
        Canvas(
            Modifier.fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        yaw = (yaw + pan.x * 0.25f).coerceIn(-85f, 85f)
                        pitch = (pitch + pan.y * 0.15f).coerceIn(8f, 85f)
                        dist = (dist / zoom).coerceIn(home * 0.35f, home * 2f)
                    }
                }
                .pointerInput(spots, yaw, pitch, dist) {
                    detectTapGestures(onDoubleTap = { yaw = -30f; pitch = 38f; dist = home }) { tap ->
                        val cam = camera(Size(size.width.toFloat(), size.height.toFloat()))
                        // ближайший носок или середина отпечатка
                        val best = spots.values.mapNotNull { s ->
                            listOfNotNull(cam.project(V3(0f, 0f, toeZ(s.feet) - 0.05f)), cam.project(printCenter(s.feet)))
                                .minOfOrNull { hypot(it.x - tap.x, it.y - tap.y) }?.let { s to it }
                        }.minByOrNull { it.second }
                        onPick(best?.takeIf { it.second < 36f * density }?.first)
                    }
                }
        ) {
            // фон: нейтральная студийная подложка, она просвечивает сквозь стекло
            drawRect(Brush.verticalGradient(listOf(Color(0xFF34373B), Color(0xFF1B1C1F))))
            val t = tex ?: return@Canvas
            val cam = camera(size)
            drawIntoCanvas { canvas ->
                val p = Painter(canvas.nativeCanvas, cam)
                fun rep(b: Bitmap) = BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
                fun clamp(b: Bitmap) = BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                val bottom = -TARTAN - BASE
                val slab = GlassBox(-SLAB_HALF, SLAB_HALF, bottom, 0f, zA, zB, 0.72f, 0.27f, 0.21f)
                val board = GlassBox(-BOARD_HALF, BOARD_HALF, -BOARD_DEPTH, 0.001f, 0f, 0.20f, 0.95f, 0.95f, 0.92f)
                val plast = GlassBox(-BOARD_HALF, BOARD_HALF, -BOARD_DEPTH, PLAST_Y, 0.20f, 0.30f, 0.80f, 0.80f, 0.76f)

                // мягкая тень под стеклянной плитой
                for (i in 5 downTo 1) {
                    val g = 0.035f * i
                    p.rect(-SLAB_HALF - g, zA - g, SLAB_HALF + g, zB + g, bottom - 0.002f, 0x0E000000, 0f)
                }
                // грань дальше центра своего объёма — задняя: рисуется раньше и бледнее
                fun drawFaces(box: GlassBox, back: Boolean, alpha: Float) {
                    val cz = cam.view(box.center).z
                    box.faces().filter { (_, c, _) -> (cam.view(c).z > cz) == back }
                        .sortedByDescending { (_, c, _) -> cam.view(c).z }
                        .forEach { (pts, _, shade) ->
                            p.flat(pts[0], pts[1], pts[2], pts[3], argb(alpha, box.r * shade, box.g * shade, box.b * shade), 0.3f)
                        }
                }
                fun drawEdges(box: GlassBox, color: Int, width: Float) = box.edges().forEach { (a, b) -> p.line(a, b, color, width) }

                // 1) задние грани плиты, 2) бруски внутри стекла, 3) передние грани плиты
                drawFaces(slab, back = true, alpha = 0.16f)
                for (box in listOf(board, plast).sortedByDescending { cam.view(it.center).z }) {
                    drawFaces(box, back = true, alpha = 0.22f)
                    drawFaces(box, back = false, alpha = 0.30f)
                    drawEdges(box, 0x88FFFFFF.toInt(), 1.0f * density)
                }
                drawFaces(slab, back = false, alpha = 0.22f)
                // 4) верх: полупрозрачный тартан, разметка, брусок и пластилин
                p.plane(-SLAB_HALF, zA, SLAB_HALF, zB, 0f, rep(t.tartan), 4, 14, { it * 1024f }, { -it * 1024f }, 105)
                for (sx in listOf(-1f, 1f)) {
                    val a = BOARD_HALF * sx; val b = (BOARD_HALF + LINE) * sx
                    p.rect(min(a, b), zA, max(a, b), zB, 0.0005f, 0x99EDEDE8.toInt())
                }
                p.plane(-BOARD_HALF, 0f, BOARD_HALF, 0.20f, 0.001f, clamp(t.board), 4, 1,
                    { (it + BOARD_HALF) / (2 * BOARD_HALF) * t.board.width }, { (0.20f - it) / 0.20f * t.board.height }, 135)
                p.plane(-BOARD_HALF, 0.20f, BOARD_HALF, 0.30f, PLAST_Y, clamp(t.plasticine), 4, 1,
                    { (it + BOARD_HALF) / (2 * BOARD_HALF) * t.plasticine.width }, { (it - 0.20f) / 0.10f * t.plasticine.height }, 135)
                // 5) рёбра стекла: светлые, чтобы объём читался
                drawEdges(slab, 0xAAFFFFFF.toInt(), 1.3f * density)
                p.line(V3(-BOARD_HALF, PLAST_Y, 0.20f), V3(BOARD_HALF, PLAST_Y, 0.20f), 0xDDFFFFFF.toInt(), 1.6f * density)
                // меловые отметки через стопу вдоль правой линии
                var f = -span
                while (f <= span + 1e-9) {
                    val z = toeZ(f)
                    if (z in zA..zB) p.rect(BOARD_HALF + LINE + 0.01f, z - 0.004f, BOARD_HALF + LINE + 0.09f, z + 0.004f, 0.0006f, 0xE6F4F4F0.toInt())
                    f += 1.0
                }
                // 6) тепловые отпечатки стопы: цвет — ступень шкалы по числу попаданий; сверху — самые частые места
                counts.entries.sortedBy { it.value }.forEach { (feet, n) ->
                    val c = printCenter(feet)
                    p.decal(t.foot, c.x, c.z, PLAST_Y + 0.0015f, PRINT_W, PRINT_L, bins.binFor(n).color.toArgb(), 235)
                }
                // места попыток на старте и выбранное место — кольцо вокруг носка
                spots.values.filter { s -> shots.any { it.feet == s.feet && it.competition } }.forEach { s ->
                    p.decal(t.ring, 0f, toeZ(s.feet) - 0.08f, PLAST_Y + 0.002f, 0.16f, 0.16f, start.toArgb(), 220)
                }
                picked?.let { s -> p.decal(t.ring, 0f, toeZ(s.feet) - PRINT_L / 2, PLAST_Y + 0.0025f, 0.20f, 0.34f, android.graphics.Color.WHITE, 255) }
            }
            // свет сверху-слева и мягкая виньетка
            drawRect(Brush.radialGradient(listOf(Color(0x1AFFF4E0), Color.Transparent), center = androidx.compose.ui.geometry.Offset(size.width * 0.3f, size.height * 0.2f), radius = size.maxDimension * 0.8f))
            drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.32f)), center = center, radius = size.maxDimension * 0.75f))
            // подписи: брусок, пластилин и отметки в стопах вдоль дорожки
            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas
                val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.WHITE; textSize = 11.5f * density
                    setShadowLayer(4f, 0f, 1f, 0xCC000000.toInt())
                }
                fun label(s: String, at: V3, align: Paint.Align = Paint.Align.CENTER) {
                    cam.project(at)?.let { text.textAlign = align; nc.drawText(s, it.x, it.y, text) }
                }
                label("брусок", V3(-SLAB_HALF - 0.04f, 0f, 0.10f), Paint.Align.RIGHT)
                label("пластилин", V3(-SLAB_HALF - 0.04f, 0f, 0.27f), Paint.Align.RIGHT)
                var f = -span
                while (f <= span + 1e-9) {
                    if (f != 0.0 && toeZ(f) in zA..zB) {
                        label((if (f > 0) "+" else "−") + formatNumber(abs(f)), V3(SLAB_HALF + 0.04f, 0f, toeZ(f)), Paint.Align.LEFT)
                    }
                    f += 1.0
                }
                // число попаданий — только на выбранном нажатием отпечатке: под подушечкой стопы, крупно
                val count = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.WHITE; textSize = 15f * density; isFakeBoldText = true
                    textAlign = Paint.Align.CENTER
                    setShadowLayer(5f, 0f, 1f, 0xE6000000.toInt())
                }
                picked?.let { s ->
                    val n = counts[s.feet] ?: return@let
                    cam.project(V3(0f, PLAST_Y, toeZ(s.feet) - 0.09f))?.let { nc.drawText("$n", it.x, it.y + count.textSize * 0.35f, count) }
                }
            }
        }
        if (tex == null) {
            Text("Готовим сцену…", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.align(Alignment.Center))
        }
    }
}