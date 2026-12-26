package com.gamevault.feature.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gamevault.core.model.SteamAccountProfile
import com.gamevault.core.model.SteamOwnedGame
import com.gamevault.core.model.normalizeGameTitleKey
import com.gamevault.core.ui.components.EmptyStateView
import com.gamevault.core.ui.components.GlassCard
import com.gamevault.core.ui.components.SteamLogoIcon
import com.gamevault.core.ui.components.SteamOwnedGameCard
import java.util.Locale

private enum class AccountSort(val label: String) {
    RECENT_PLAYED("Recently Played"),
    MOST_PLAYED("Most Played"),
    TITLE("Title A–Z")
}

@Composable
fun AccountsScreen(
    isSteamConnected: Boolean,
    steamProfile: SteamAccountProfile?,
    isSteamSyncing: Boolean,
    steamOwnedGames: List<SteamOwnedGame>,
    fallbackCoversByKey: Map<String, String> = emptyMap(),
    onSteamGameClick: (SteamOwnedGame) -> Unit,
    onOpenSteamLogin: () -> Unit,
    onSyncSteam: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    gridState: LazyGridState = rememberLazyGridState()
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(AccountSort.RECENT_PLAYED) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val totalPlaytimeHours = remember(steamOwnedGames) {
        steamOwnedGames.sumOf { it.playtimeForeverMin } / 60.0
    }

    val filteredSteamGames = remember(steamOwnedGames, searchQuery, sort) {
        val q = searchQuery.trim().lowercase(Locale.US)
        val subset = if (q.isEmpty()) steamOwnedGames else {
            steamOwnedGames.filter { it.name.lowercase(Locale.US).contains(q) }
        }
        when (sort) {
            AccountSort.RECENT_PLAYED -> subset.sortedByDescending { it.lastPlayedEpochSec }
            AccountSort.MOST_PLAYED -> subset.sortedByDescending { it.playtimeForeverMin }
            AccountSort.TITLE -> subset.sortedBy { it.name.lowercase(Locale.US) }
        }
    }

    val steamBlue = Color(0xFF66C0F4)
    val steamBg = Color(0xFF1B2838)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Accounts",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        "Connected store libraries & play data",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Manage accounts in Settings")
                }
            }

            // Store selector chips (Steam active now; designed to host more stores later)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = true,
                        onClick = {},
                        label = {
                            Text(if (isSteamConnected) "Steam (${steamOwnedGames.size})" else "Steam")
                        },
                        leadingIcon = {
                            SteamLogoIcon(
                                tint = steamBlue,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = steamBg.copy(alpha = 0.88f),
                            selectedLabelColor = steamBlue
                        )
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        enabled = false,
                        onClick = {},
                        label = { Text("More stores soon") }
                    )
                }
            }

            if (isSteamConnected) {
                GlassCard(
                    shape = RoundedCornerShape(16.dp),
                    emphasized = true,
                    elevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = steamBg,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                SteamLogoIcon(tint = steamBlue, modifier = Modifier.size(20.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = steamProfile?.personaName?.ifBlank { "Steam User" } ?: "Steam Account",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${steamOwnedGames.size} games • ${String.format(Locale.US, "%.0f", totalPlaytimeHours)} hrs total",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = onSyncSteam,
                            enabled = !isSteamSyncing,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            if (isSteamSyncing) {
                                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Refresh, null, Modifier.size(15.dp))
                            }
                            Spacer(Modifier.width(5.dp))
                            Text(if (isSteamSyncing) "Syncing" else "Sync")
                        }
                    }
                }

                // Search + Sort row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search owned Steam games...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(20.dp)) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, "Clear", Modifier.size(18.dp))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    Box {
                        Surface(
                            onClick = { sortMenuExpanded = true },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.size(52.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort")
                            }
                        }
                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false }
                        ) {
                            AccountSort.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    onClick = {
                                        sort = option
                                        sortMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = 152.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            when {
                !isSteamConnected -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyStateView(
                            icon = Icons.Rounded.AccountCircle,
                            title = "No store accounts connected",
                            message = "Connect your Steam account to view all your owned games, playtime, and achievements right here.",
                            actionLabel = "Login to Steam",
                            onAction = onOpenSteamLogin
                        )
                    }
                }
                filteredSteamGames.isEmpty() -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyStateView(
                            icon = Icons.Rounded.FolderOpen,
                            title = if (isSteamSyncing) "Syncing Steam library…" else "No Steam games found",
                            message = if (searchQuery.isNotBlank()) {
                                "No owned Steam games match \"$searchQuery\"."
                            } else {
                                "Make sure your Steam profile and Game details are set to Public in Privacy Settings, then sync again."
                            },
                            actionLabel = if (!isSteamSyncing && searchQuery.isBlank()) "Sync Library" else null,
                            onAction = if (!isSteamSyncing && searchQuery.isBlank()) onSyncSteam else null
                        )
                    }
                }
                else -> {
                    items(filteredSteamGames, key = { "acct_steam_${it.appId}" }) { steamGame ->
                        SteamOwnedGameCard(
                            steamGame = steamGame,
                            fallbackVerticalCoverUrl = fallbackCoversByKey[normalizeGameTitleKey(steamGame.name)],
                            onClick = { onSteamGameClick(steamGame) }
                        )
                    }
                }
            }
        }
    }
}
