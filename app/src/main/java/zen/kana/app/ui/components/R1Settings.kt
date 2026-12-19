package zen.kana.app.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import zen.kana.app.R
import zen.kana.app.data.cache.HistoryStore
import zen.kana.app.data.r1.BackupManager
import zen.kana.app.data.r1.SettingsSearch
import zen.kana.app.data.r1.SettingsSearchEntry
import zen.kana.app.data.r1.StatsAggregator
import zen.kana.app.ui.theme.KanaAppTheme
import zen.kana.app.ui.theme.Typography
import zen.kana.app.viewmodel.MusicViewModel

/** Kunci bagian pengaturan untuk pencarian r1. */
object R1Sections {
    const val AUDIO = "audio"
    const val APPEARANCE = "appearance"
    const val LYRICS = "lyrics"
    const val ISLAND = "island"
    const val EXTRA = "extra"
    const val LASTFM = "lastfm"
    const val ABOUT = "about"
    const val DEVELOPERS = "developers"
}

/** Indeks pencarian pengaturan (judul mengikuti bahasa aktif + sinonim ID/EN). */
@Composable
fun rememberSettingsSearchIndex(): List<SettingsSearchEntry> {
    val audio = stringResource(R.string.settings_section_audio_offline)
    val appearance = stringResource(R.string.settings_section_appearance_lang)
    val lyrics = stringResource(R.string.settings_section_lyrics)
    val island = stringResource(R.string.settings_section_island)
    val extra = stringResource(R.string.r1_section_title)
    val about = stringResource(R.string.settings_section_about)
    return listOf(
        SettingsSearchEntry(R1Sections.AUDIO, stringResource(R.string.settings_audio_quality), audio, "kualitas quality bitrate opus m4a"),
        SettingsSearchEntry(R1Sections.AUDIO, stringResource(R.string.settings_equalizer), audio, "eq bass treble equaliser"),
        SettingsSearchEntry(R1Sections.AUDIO, stringResource(R.string.settings_stream_info), audio, "stream info codec"),
        SettingsSearchEntry(R1Sections.AUDIO, stringResource(R.string.settings_download_quality), audio, "unduh download offline kualitas"),
        SettingsSearchEntry(R1Sections.AUDIO, stringResource(R.string.settings_offline_folder), audio, "folder unduhan download offline"),
        SettingsSearchEntry(R1Sections.AUDIO, stringResource(R.string.settings_cache), audio, "cache tembolok hapus clear"),
        SettingsSearchEntry(R1Sections.APPEARANCE, stringResource(R.string.settings_theme), appearance, "tema theme gelap terang dark light oled"),
        SettingsSearchEntry(R1Sections.APPEARANCE, "Warna Aksen", appearance, "aksen accent warna color sampul album"),
        SettingsSearchEntry(R1Sections.APPEARANCE, "Liquid Glass", appearance, "gaya style kuro neobrutalism neobrutalisme tampilan"),
        SettingsSearchEntry(R1Sections.APPEARANCE, stringResource(R.string.settings_language), appearance, "bahasa language indonesia english"),
        SettingsSearchEntry(R1Sections.LYRICS, stringResource(R.string.settings_lyrics_trans), lyrics, "lirik lyrics terjemahan translate romanisasi"),
        SettingsSearchEntry(R1Sections.LYRICS, stringResource(R.string.settings_lyrics_target_lang), lyrics, "lirik bahasa target lyrics language"),
        SettingsSearchEntry(R1Sections.ISLAND, stringResource(R.string.settings_island_app), island, "dynamic island pill mengambang"),
        SettingsSearchEntry(R1Sections.ISLAND, stringResource(R.string.settings_island_overlay), island, "overlay island di atas aplikasi"),
        SettingsSearchEntry(R1Sections.EXTRA, stringResource(R.string.r1_sleep_title), extra, "tidur sleep timer fade jeda otomatis"),
        SettingsSearchEntry(R1Sections.EXTRA, stringResource(R.string.r1_backup_title), extra, "backup cadangan ekspor export folder"),
        SettingsSearchEntry(R1Sections.EXTRA, stringResource(R.string.r1_restore_title), extra, "restore pulihkan impor import backup"),
        SettingsSearchEntry(R1Sections.EXTRA, stringResource(R.string.r1_stats_title), extra, "statistik stats dengar lagu teratas artis"),
        SettingsSearchEntry(R1Sections.LASTFM, "Scrobble Last.fm", "Last.fm", "lastfm scrobble api key akun hubungkan connect"),
        SettingsSearchEntry(R1Sections.ABOUT, stringResource(R.string.settings_update), about, "update pembaruan versi version")
    )
}

/** Kolom pencarian pengaturan + hasil; ketuk hasil untuk lompat ke bagian. */
@Composable
fun SettingsSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    entries: List<SettingsSearchEntry>,
    onJumpToSection: (String) -> Unit
) {
    val colors = KanaAppTheme.colors
    val results = remember(query, entries) { SettingsSearch.search(entries, query) }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text(stringResource(R.string.r1_search_hint), color = colors.textMuted) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = colors.textMuted) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = stringResource(R.string.r1_search_clear),
                            tint = colors.textMuted
                        )
                    }
                }
            },
            shape = RoundedCornerShape(
                if (colors.interfaceStyle == zen.kana.app.data.settings.InterfaceStyle.NEOBRUTALISM) 8.dp else 16.dp
            )
        )
        if (query.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            if (results.isEmpty()) {
                Text(
                    text = stringResource(R.string.r1_search_empty),
                    style = Typography.bodyMedium,
                    color = colors.textMuted,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                ) {
                    results.take(8).forEach { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onJumpToSection(entry.sectionKey) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    style = Typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = entry.sectionTitle,
                                    style = Typography.bodySmall,
                                    color = colors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Isi bagian Fitur Tambahan (r1): sleep timer, backup/restore, statistik. */
@Composable
fun R1ExtraSection(viewModel: MusicViewModel?) {
    val context = LocalContext.current
    val colors = KanaAppTheme.colors
    val scope = rememberCoroutineScope()
    var showStats by remember { mutableStateOf(false) }

    val backupFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            scope.launch {
                val name = withContext(Dispatchers.IO) { BackupManager.writeBackupToFolder(context, uri) }
                Toast.makeText(
                    context,
                    context.getString(if (name != null) R.string.r1_backup_done else R.string.r1_backup_failed),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    val restoreFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) { BackupManager.restoreFromFile(context, uri) }
                Toast.makeText(
                    context,
                    context.getString(if (ok) R.string.r1_restore_done else R.string.r1_restore_failed),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    Column {
        // Sleep timer (fade-out di menit terakhir dikerjakan ViewModel)
        val sleepFlow = viewModel?.sleepTimerMinutes
            ?: remember { kotlinx.coroutines.flow.MutableStateFlow<Int?>(null) }
        val sleepMinutes by sleepFlow.collectAsState()
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(colors.surface),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Bedtime, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.r1_sleep_title),
                    style = Typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
                Text(
                    text = sleepMinutes?.let { stringResource(R.string.r1_sleep_active, it) }
                        ?: stringResource(R.string.r1_sleep_desc),
                    style = Typography.bodySmall,
                    color = colors.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (viewModel != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(15, 30, 45, 60).forEach { mins ->
                    val selected = sleepMinutes == mins
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) colors.accent else colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(50))
                            .clickable { viewModel.setSleepTimer(mins) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.r1_sleep_minutes, mins),
                            style = Typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) androidx.compose.ui.graphics.Color.White else colors.textPrimary
                        )
                    }
                }
                if (sleepMinutes != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(50))
                            .clickable { viewModel.cancelSleepTimer() }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.r1_sleep_off),
                            style = Typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        R1ActionRow(
            icon = Icons.Outlined.Backup,
            title = stringResource(R.string.r1_backup_title),
            subtitle = stringResource(R.string.r1_backup_desc),
            onClick = { backupFolderLauncher.launch(null) }
        )
        R1ActionRow(
            icon = Icons.Outlined.Restore,
            title = stringResource(R.string.r1_restore_title),
            subtitle = stringResource(R.string.r1_restore_desc),
            onClick = { restoreFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
        )
        R1ActionRow(
            icon = Icons.Outlined.BarChart,
            title = stringResource(R.string.r1_stats_title),
            subtitle = stringResource(R.string.r1_stats_desc),
            onClick = { showStats = true }
        )
    }

    if (showStats) {
        R1StatsDialog(onDismiss = { showStats = false })
    }
}

@Composable
private fun R1ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = KanaAppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(colors.surface),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = Typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            Text(
                text = subtitle,
                style = Typography.bodySmall,
                color = colors.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Layar ringkas statistik dengar lokal (data HistoryStore yang sudah ada). */
@Composable
fun R1StatsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val colors = KanaAppTheme.colors
    val historyStore = remember { HistoryStore.getInstance(context) }
    val playStats by historyStore.playStats.collectAsState()
    val summary = remember(playStats) {
        StatsAggregator.summarize(
            playStats.values.map {
                StatsAggregator.StatsRow(it.track.title, it.track.artist, it.plays, it.listenedMs)
            }
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        },
        title = { Text(stringResource(R.string.r1_stats_title)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (summary.totalPlays == 0) {
                    Text(stringResource(R.string.r1_stats_empty), color = colors.textMuted)
                } else {
                    Text(
                        text = "${stringResource(R.string.r1_stats_total_time)}: " +
                            StatsAggregator.formatListened(summary.totalListenedMs),
                        style = Typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "${stringResource(R.string.r1_stats_total_plays)}: ${summary.totalPlays}",
                        style = Typography.bodyMedium,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.r1_stats_top_tracks),
                        style = Typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    summary.topTracks.forEachIndexed { index, (title, artist, plays) ->
                        Text(
                            text = "${index + 1}. $title — $artist · " +
                                stringResource(R.string.r1_stats_plays_count, plays),
                            style = Typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.r1_stats_top_artists),
                        style = Typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    summary.topArtists.forEachIndexed { index, (artist, plays) ->
                        Text(
                            text = "${index + 1}. $artist · " +
                                stringResource(R.string.r1_stats_plays_count, plays),
                            style = Typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    )
}
