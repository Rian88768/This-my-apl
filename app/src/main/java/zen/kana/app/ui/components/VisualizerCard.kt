package zen.kana.app.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import zen.kana.app.R
import zen.kana.app.data.settings.InterfaceStyle
import zen.kana.app.service.PlaybackService
import zen.kana.app.ui.theme.KanaAppTheme
import zen.kana.app.ui.theme.NeoVividGreen
import zen.kana.app.ui.theme.NeoVividPink
import zen.kana.app.ui.theme.NeoVividYellow
import zen.kana.app.ui.theme.Typography
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.pow

private const val BAR_COUNT = 28

/**
 * Visualizer musik nyata (r1): FFT sungguhan dari android.media.audiofx.Visualizer
 * pada audio session pemutar Kana sendiri (fallback session 0/output mix sekali
 * bila attach gagal). Izin mikrofon hanya diminta saat kartu ini dibuka;
 * tidak ada audio yang direkam/disimpan.
 */
@Composable
fun VisualizerCard(isPlaying: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val colors = KanaAppTheme.colors
    val isNeo = colors.interfaceStyle == InterfaceStyle.NEOBRUTALISM

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDenied by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        permissionDenied = !granted
    }

    var levels by remember { mutableStateOf(FloatArray(BAR_COUNT)) }
    var unavailable by remember { mutableStateOf(false) }
    var foreground by remember { mutableStateOf(true) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            foreground = event != Lifecycle.Event.ON_PAUSE && event != Lifecycle.Event.ON_STOP
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(hasPermission, foreground) {
        if (!hasPermission || !foreground) {
            onDispose { }
        } else {
            var visualizer: Visualizer? = null
            val smoothed = FloatArray(BAR_COUNT)
            fun attach(sessionId: Int): Visualizer? = runCatching {
                Visualizer(sessionId).apply {
                    captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(1024)
                    setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(v: Visualizer?, waveform: ByteArray?, samplingRate: Int) {}
                        override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, samplingRate: Int) {
                            if (fft == null) return
                            val bars = fftToBars(fft, samplingRate)
                            for (i in 0 until BAR_COUNT) {
                                smoothed[i] = if (bars[i] > smoothed[i]) bars[i]
                                else smoothed[i] * 0.82f + bars[i] * 0.18f
                            }
                            levels = smoothed.copyOf()
                        }
                    }, Visualizer.getMaxCaptureRate() / 2, false, true)
                    enabled = true
                }
            }.getOrNull()

            val sessionId = PlaybackService.currentAudioSessionId
            visualizer = attach(sessionId) ?: if (sessionId != 0) attach(0) else null
            unavailable = visualizer == null
            onDispose {
                runCatching { visualizer?.enabled = false }
                runCatching { visualizer?.release() }
            }
        }
    }

    val shape = RoundedCornerShape(if (isNeo) 8.dp else 20.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.card)
            .border(if (isNeo) 2.5.dp else 1.dp, colors.border, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = stringResource(R.string.r1_visualizer_title),
            style = Typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))
        when {
            !hasPermission -> {
                Text(
                    text = stringResource(R.string.r1_visualizer_permission),
                    style = Typography.bodySmall,
                    color = colors.textMuted
                )
                if (permissionDenied) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.r1_visualizer_denied),
                        style = Typography.bodySmall,
                        color = colors.textMuted
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(if (isNeo) 8.dp else 50.dp))
                        .background(colors.accent)
                        .then(if (isNeo) Modifier.border(2.dp, colors.border, RoundedCornerShape(8.dp)) else Modifier)
                        .clickable { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.r1_visualizer_allow),
                        style = Typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
            unavailable -> Text(
                text = stringResource(R.string.r1_visualizer_unavailable),
                style = Typography.bodySmall,
                color = colors.textMuted
            )
            else -> {
                val accent = colors.accent
                val ink = colors.border
                Canvas(modifier = Modifier.fillMaxWidth().height(110.dp)) {
                    val gap = 3.dp.toPx()
                    val barWidth = (size.width - gap * (BAR_COUNT - 1)) / BAR_COUNT
                    val neoPalette = listOf(NeoVividYellow, NeoVividPink, NeoVividGreen, accent)
                    for (i in 0 until BAR_COUNT) {
                        val level = levels.getOrElse(i) { 0f }.coerceIn(0f, 1f)
                        val barHeight = (level * size.height).coerceAtLeast(3.dp.toPx())
                        val x = i * (barWidth + gap)
                        val y = size.height - barHeight
                        if (isNeo) {
                            drawRect(
                                color = neoPalette[i % neoPalette.size],
                                topLeft = Offset(x, y),
                                size = Size(barWidth, barHeight)
                            )
                            drawRect(
                                color = ink,
                                topLeft = Offset(x, y),
                                size = Size(barWidth, barHeight),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
                            )
                        } else {
                            drawRoundRect(
                                color = accent.copy(alpha = 0.45f + 0.55f * level),
                                topLeft = Offset(x, y),
                                size = Size(barWidth, barHeight),
                                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                            )
                        }
                    }
                }
                if (!isPlaying) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.r1_visualizer_idle),
                        style = Typography.bodySmall,
                        color = colors.textMuted
                    )
                }
            }
        }
    }
}

/** FFT byte array Android -> 28 bar log 40Hz–16kHz ternormalisasi 0..1. */
internal fun fftToBars(fft: ByteArray, samplingRateMilliHz: Int): FloatArray {
    val bars = FloatArray(BAR_COUNT)
    val n = fft.size
    if (n < 4) return bars
    val sampleRate = if (samplingRateMilliHz > 0) samplingRateMilliHz / 1000f else 44100f
    val binHz = sampleRate / n
    val minLog = log10(40f)
    val maxLog = log10(16000f)
    for (bar in 0 until BAR_COUNT) {
        val f0 = 10f.pow(minLog + (maxLog - minLog) * bar / BAR_COUNT)
        val f1 = 10f.pow(minLog + (maxLog - minLog) * (bar + 1) / BAR_COUNT)
        val bin0 = (f0 / binHz).toInt().coerceIn(1, n / 2 - 1)
        val bin1 = (f1 / binHz).toInt().coerceIn(bin0 + 1, n / 2)
        var peak = 0f
        for (bin in bin0 until bin1) {
            val re = fft[bin * 2].toFloat()
            val im = fft[bin * 2 + 1].toFloat()
            val mag = hypot(re, im)
            if (mag > peak) peak = mag
        }
        // Skala dB kasar: magnitude FFT byte maks ~181.
        val db = 20f * log10((peak / 181f).coerceAtLeast(0.0001f))
        bars[bar] = ((db + 55f) / 55f).coerceIn(0f, 1f)
    }
    return bars
}
