package zen.kana.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import zen.kana.app.R
import zen.kana.app.data.update.UpdateInfo
import zen.kana.app.ui.theme.KanaAppTheme
import zen.kana.app.ui.theme.Typography

/**
 * Dialog update tampilan besar bergaya "Software Update":
 * judul + subjudul versi di tengah, bagian "Yang baru" dengan banner,
 * catatan rilis yang bisa di-scroll, lalu tombol lebar bertumpuk
 * "Unduh Sekarang" / "Ingatkan Nanti" dipisahkan garis.
 */
@Composable
fun UpdateDialog(
    updateInfo: UpdateInfo,
    onDownloadClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = KanaAppTheme.colors
    val scrollState = rememberScrollState()
    val notes = cleanNotes(updateInfo.releaseNotes)
    val appIcon = rememberAppIconBitmap()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(28.dp))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(28.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Update Tersedia",
                    style = Typography.titleLarge.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Kana Music ${updateInfo.versionName} siap diunduh.",
                    style = Typography.bodyMedium.copy(fontSize = 15.sp),
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
            HorizontalDivider(color = colors.border)
            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
            ) {
                Text(
                    text = "Yang baru",
                    style = Typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.textSecondary
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Banner versi: gradasi aksen tema + ikon aplikasi.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(colors.accent, colors.accent.copy(alpha = 0.45f), colors.card)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        // Ikon aplikasi dimuat sebagai bitmap: ic_launcher adalah
                        // adaptive-icon XML yang tidak didukung painterResource
                        // (melempar exception dan meng-crash dialog di r5/r6).
                        if (appIcon != null) {
                            Image(
                                bitmap = appIcon,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        } else {
                            Image(
                                painter = painterResource(R.drawable.ic_launcher_foreground),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Kana Music ${updateInfo.versionName}",
                            style = Typography.titleMedium.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White
                        )
                        Text(
                            text = "diperbarui oleh ThatsmeSul",
                            style = Typography.bodySmall.copy(fontSize = 12.sp),
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }

                if (notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = notes,
                        style = Typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 22.sp),
                        color = colors.textPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(scrollState)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }

            HorizontalDivider(color = colors.border)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDownloadClick()
                        onDismiss()
                    }
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Unduh Sekarang",
                    style = Typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
            }
            HorizontalDivider(color = colors.border)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onDismiss() }
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Ingatkan Nanti",
                    style = Typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium),
                    color = colors.textSecondary
                )
            }
        }
    }
}

/**
 * Muat ikon aplikasi (adaptive icon) sebagai bitmap lewat PackageManager.
 * Mengembalikan null bila gagal dalam kondisi apa pun — dialog update tidak
 * boleh crash hanya karena ikon.
 */
@Composable
private fun rememberAppIconBitmap(): ImageBitmap? {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            val drawable = context.packageManager.getApplicationIcon(context.packageName)
            drawable.toBitmap(width = 192, height = 192).asImageBitmap()
        }.getOrNull()
    }
}

/** Bersihkan penanda markdown sederhana dari catatan rilis GitHub. */
private fun cleanNotes(raw: String): String =
    raw.lines()
        .map { line ->
            line.trim()
                .removePrefix("##").removePrefix("#").trim()
                .replace("**", "")
                .replace("`", "")
        }
        .joinToString("\n")
        .trim()
