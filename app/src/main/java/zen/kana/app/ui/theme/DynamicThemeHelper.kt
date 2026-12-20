package zen.kana.app.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Dynamic theme helper that extracts ambient dominant colors from album artwork
 * using AndroidX Palette with fast 32x32 downsampling and in-memory LRU caching.
 */
object DynamicThemeHelper {
    private val colorCache = LruCache<String, Color>(64)

    fun getCachedColor(imageUrl: String?): Color? {
        if (imageUrl.isNullOrBlank()) return null
        return colorCache.get(imageUrl)
    }

    fun extractDominantColorFast(imageUrl: String?): Color? = getCachedColor(imageUrl)

    suspend fun extractDominantColor(context: Context, imageUrl: String?): Color? = withContext(Dispatchers.IO) {
        if (imageUrl.isNullOrBlank()) return@withContext null

        colorCache.get(imageUrl)?.let { return@withContext it }

        try {
            val loader = context.imageLoader
            /* Color extraction only: tiny decode, and skip the shared image memory cache*/
            /* so a full-quality artwork request is never evicted by these 32x32 probes.*/
            val request = ImageRequest.Builder(context)
                .data(imageUrl)
                .size(32, 32)
                .allowHardware(false)
                .memoryCachePolicy(CachePolicy.DISABLED)
                .build()

            val result = loader.execute(request)
            if (result is SuccessResult) {
                val softwareBitmap = result.drawable.toBitmap(
                    width = 32,
                    height = 32,
                    config = Bitmap.Config.ARGB_8888
                )

                val palette = Palette.from(softwareBitmap)
                    .maximumColorCount(16)
                    .generate()

                val swatch = palette.darkVibrantSwatch
                    ?: palette.dominantSwatch
                    ?: palette.vibrantSwatch
                    ?: palette.mutedSwatch

                val extractedColor = swatch?.let { Color(it.rgb) } ?: return@withContext null
                colorCache.put(imageUrl, extractedColor)
                return@withContext extractedColor
            }
        } catch (_: Exception) {}

        null
    }
}

/**
 * Composable helper that remembers and animates the dominant album artwork color,
 * providing a smooth 450ms crossfade between track transitions.
 */
@Composable
fun rememberDynamicDominantColor(
    imageUrl: String?,
    defaultColor: Color = DarkCard
): Color {
    val context = LocalContext.current
    /* Keyed on imageUrl so a fast track skip never shows the previous artwork's color*/
    /* for a frame before the new color resolves.*/
    var dominantColor by remember(imageUrl) {
        mutableStateOf(DynamicThemeHelper.getCachedColor(imageUrl) ?: defaultColor)
    }

    LaunchedEffect(imageUrl) {
        val cached = DynamicThemeHelper.getCachedColor(imageUrl)
        if (cached != null) {
            dominantColor = cached
        }
        if (!imageUrl.isNullOrBlank()) {
            dominantColor = DynamicThemeHelper.extractDominantColor(context, imageUrl) ?: defaultColor
        } else {
            dominantColor = defaultColor
        }
    }

    val animatedColor by animateColorAsState(
        targetValue = dominantColor,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "dynamic_ambient_color"
    )

    return animatedColor
}

/**
 * Sesuaikan warna dominan sampul menjadi warna aksen yang tetap terbaca:
 * di tema gelap warna dicerahkan, di tema terang digelapkan, dan saturasi
 * dinaikkan secukupnya agar sampul pucat/nyaris hitam-putih tidak menghasilkan
 * aksen yang hilang di background. Hue asli sampul dipertahankan.
 */
fun adjustAccentForTheme(color: Color, isDark: Boolean): Color {
    val r = color.red; val g = color.green; val b = color.blue
    val max = maxOf(r, g, b); val min = minOf(r, g, b)
    val delta = max - min
    var lightness = (max + min) / 2f
    var saturation = when {
        delta == 0f -> 0f
        lightness > 0.5f -> delta / (2f - max - min)
        else -> delta / (max + min)
    }
    val hue = when {
        delta == 0f -> 0f
        max == r -> ((g - b) / delta) % 6f
        max == g -> (b - r) / delta + 2f
        else -> (r - g) / delta + 4f
    }.let { if (it < 0f) it + 6f else it } * 60f

    // Sampul nyaris monokrom: beri sedikit saturasi agar aksen tetap hidup,
    // tapi jangan mengarang warna mencolok dari sampul hitam-putih.
    saturation = if (saturation < 0.12f) saturation.coerceAtLeast(0.10f)
        else saturation.coerceIn(0.45f, 0.92f)
    lightness = if (isDark) lightness.coerceIn(0.58f, 0.74f)
        else lightness.coerceIn(0.30f, 0.44f)

    val c = (1f - kotlin.math.abs(2f * lightness - 1f)) * saturation
    val x = c * (1f - kotlin.math.abs((hue / 60f) % 2f - 1f))
    val m = lightness - c / 2f
    val (rr, gg, bb) = when {
        hue < 60f -> Triple(c, x, 0f)
        hue < 120f -> Triple(x, c, 0f)
        hue < 180f -> Triple(0f, c, x)
        hue < 240f -> Triple(0f, x, c)
        hue < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(rr + m, gg + m, bb + m)
}

/**
 * Warna aksen global (r6): mengikuti sampul [artworkUrl] saat [enabled],
 * selain itu [fallbackAccent] (aksen manual pengguna). Transisi halus 450ms
 * mengikuti animasi ambient yang sudah ada. Ekstraksi gagal / tidak ada lagu
 * juga kembali ke [fallbackAccent].
 */
@Composable
fun rememberDynamicAccentColor(
    artworkUrl: String?,
    enabled: Boolean,
    fallbackAccent: Color,
    isDark: Boolean
): Color {
    val context = LocalContext.current
    var target by remember(artworkUrl, enabled, isDark) {
        mutableStateOf(
            if (enabled) DynamicThemeHelper.getCachedColor(artworkUrl)
                ?.let { adjustAccentForTheme(it, isDark) } ?: fallbackAccent
            else fallbackAccent
        )
    }
    LaunchedEffect(artworkUrl, enabled, isDark, fallbackAccent) {
        target = if (!enabled || artworkUrl.isNullOrBlank()) {
            fallbackAccent
        } else {
            DynamicThemeHelper.extractDominantColor(context, artworkUrl)
                ?.let { adjustAccentForTheme(it, isDark) } ?: fallbackAccent
        }
    }
    val animated by animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "dynamic_accent_color"
    )
    return animated
}
