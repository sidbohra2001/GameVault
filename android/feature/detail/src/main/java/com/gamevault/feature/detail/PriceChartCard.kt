package com.gamevault.feature.detail

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gamevault.core.model.CurrencyRate
import com.gamevault.core.model.GamePriceInfo
import com.gamevault.core.model.PriceHistoryPoint
import com.gamevault.core.model.StoreDeal
import com.gamevault.core.ui.components.GlassCard
import com.gamevault.core.ui.components.isAmoledDark
import com.gamevault.core.ui.components.statusSuccessColor
import com.gamevault.core.ui.components.statusWarningColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PriceChartCard(
    priceInfo: GamePriceInfo?,
    isLoading: Boolean,
    diagnosticMessage: String? = null,
    currencyRate: CurrencyRate = CurrencyRate(),
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val dark = isAmoledDark()
    val successColor = statusSuccessColor()
    val warningColor = statusWarningColor()

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
        emphasized = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalOffer,
                        contentDescription = null,
                        tint = successColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "PC Pricing & History Graph",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (priceInfo != null && priceInfo.hasActiveDeals && priceInfo.bestSavingsPercent > 0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = successColor.copy(alpha = if (dark) 0.22f else 0.14f)
                    ) {
                        Text(
                            text = "-${priceInfo.bestSavingsPercent}%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = successColor,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (isLoading && priceInfo == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Checking live Steam & PC deals…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                return@Column
            }

            val info = priceInfo ?: run {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = diagnosticMessage?.takeIf { it.isNotBlank() }
                            ?: "Unable to find prices for PC",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (onRetry != null) {
                        AssistChip(
                            onClick = onRetry,
                            label = { Text("Retry") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                }
                return@Column
            }

            // CheapShark USD conversion notice placed right at the top for immediate clarity
            val hasCheapSharkData = !info.isFreeToPlay && (info.deals.isNotEmpty() || info.cheapestEverPrice != null)
            if (hasCheapSharkData) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (dark) 0.55f else 0.72f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (currencyRate.code == "USD") {
                                "*Multi-store deals & history from CheapShark (USD)."
                            } else {
                                "*Prices marked * are CheapShark USD converted to ${currencyRate.code}."
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Server-native regional Steam price banner (straight from Valve's API, not converted USD!)
            info.steamRegionalPrice?.let { steam ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.18f else 0.10f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Verified,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (steam.isFree) {
                                        "Official Steam • Free to Play"
                                    } else {
                                        "Official Steam (${steam.currencyCode})"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = if (steam.isFree) {
                                    "Confirmed free-to-play on Steam"
                                } else {
                                    "Exact regional price from Valve server"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = steam.finalFormatted,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (steam.isFree || steam.discountPercent > 0) successColor else MaterialTheme.colorScheme.onSurface
                            )
                            if (!steam.isFree && steam.discountPercent > 0) {
                                Text(
                                    text = "${steam.initialFormatted} (-${steam.discountPercent}%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 3 KPI tiles: Current Best | Retail (always prefer exact Steam Retail!) | Lowest
            val steam = info.steamRegionalPrice
            val steamOnly = !info.hasActiveDeals && steam != null
            val hasSteamRetail = steam != null && !info.isFreeToPlay && steam.initialFormatted.isNotBlank()
            val isFree = info.isFreeToPlay
            val steamUsdEquivalent = when {
                steam == null || isFree -> null
                steam.currencyCode.equals("USD", ignoreCase = true) -> steam.finalPrice
                steam.currencyCode.equals(currencyRate.code, ignoreCase = true) -> {
                    val rate = currencyRate.rateFromUsd.takeIf { it > 0.0 } ?: 1.0
                    steam.finalPrice / rate
                }
                else -> null
            }
            val steamRetailUsdEquivalent = when {
                steam == null || isFree -> null
                steam.currencyCode.equals("USD", ignoreCase = true) -> steam.initialPrice
                steam.currencyCode.equals(currencyRate.code, ignoreCase = true) -> {
                    val rate = currencyRate.rateFromUsd.takeIf { it > 0.0 } ?: 1.0
                    steam.initialPrice / rate
                }
                else -> null
            }
            val steamBeatsBestDeal = steam != null && steamUsdEquivalent != null &&
                (!info.hasActiveDeals || steamUsdEquivalent < info.currentBestPrice - 0.01)
            val steamBeatsCheapestEver = steam != null && steamUsdEquivalent != null &&
                (info.cheapestEverPrice == null || steamUsdEquivalent < (info.cheapestEverPrice ?: Double.MAX_VALUE) - 0.01)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PriceKpiTile(
                    label = when {
                        isFree -> "Price"
                        steamBeatsBestDeal || steamOnly -> "Steam Price"
                        info.hasActiveDeals -> "Best Deal*"
                        else -> "No Active Deal"
                    },
                    value = when {
                        isFree -> "Free"
                        steamBeatsBestDeal || steamOnly -> steam.finalFormatted
                        info.hasActiveDeals -> currencyRate.format(info.currentBestPrice)
                        else -> "—"
                    },
                    accent = successColor,
                    modifier = Modifier.weight(1f)
                )
                PriceKpiTile(
                    label = when {
                        isFree -> "Edition"
                        hasSteamRetail -> "Steam Retail"
                        else -> "Retail*"
                    },
                    value = when {
                        isFree -> "Free to Play"
                        hasSteamRetail -> steam.initialFormatted
                        else -> currencyRate.format(info.retailPrice)
                    },
                    accent = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                val lowSub = info.cheapestEverDateEpochSec?.let { epoch ->
                    SimpleDateFormat("MMM yyyy", Locale.US).format(Date(epoch * 1000L))
                }
                PriceKpiTile(
                    label = when {
                        isFree -> "All-Time Low"
                        steamBeatsCheapestEver -> "Low (Steam)"
                        lowSub != null -> "Low ($lowSub)*"
                        else -> "All-Time Low*"
                    },
                    value = when {
                        isFree -> "Free"
                        steamBeatsCheapestEver -> steam.finalFormatted
                        else -> info.cheapestEverPrice?.let(currencyRate::format) ?: "—"
                    },
                    accent = if (steamBeatsCheapestEver) successColor else warningColor,
                    modifier = Modifier.weight(1f)
                )
            }

            // Real chronological price history line graph (plots recorded Room DB snapshots + CheapShark low)
            val points = if (isFree && info.deals.isEmpty()) emptyList() else buildChronologicalPoints(info)
            if (points.isNotEmpty()) {
                val retailRefUsd = (steamRetailUsdEquivalent ?: info.retailPrice).takeIf { it > 0.0 && !isFree }
                Text(
                    text = if (points.size >= 2) {
                        "Price History (${points.size} points)"
                    } else {
                        "Price Baseline"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PriceHistoryLineChart(
                    points = points,
                    retailPriceUsd = retailRefUsd,
                    currencyRate = currencyRate,
                    steamPriceBeatsUsLow = steamBeatsCheapestEver,
                    lineColor = MaterialTheme.colorScheme.primary,
                    lowColor = warningColor,
                    latestColor = successColor,
                    gridColor = MaterialTheme.colorScheme.outlineVariant
                )
            }

            // Store-by-Store Bar Comparison (or clear message when no deals are live)
            if (info.deals.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "Live Store Comparison (${info.deals.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (steamBeatsBestDeal && steam != null) {
                    Text(
                        text = "Official Steam (${steam.finalFormatted}) is currently lower than converted US store deals below.",
                        style = MaterialTheme.typography.labelMedium,
                        color = successColor
                    )
                }
                val maxBar = info.retailPrice.coerceAtLeast(info.deals.maxOf { it.price }).coerceAtLeast(1.0)
                info.deals.take(8).forEach { deal ->
                    StoreDealBarRow(
                        deal = deal,
                        maxPrice = maxBar,
                        currencyRate = currencyRate,
                        barColor = if (deal.savingsPercent > 0) successColor else MaterialTheme.colorScheme.primary,
                        onClick = {
                            if (deal.dealUrl.isNotBlank()) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(deal.dealUrl)))
                                }
                            }
                        }
                    )
                }
            } else if (info.isFreeToPlay) {
                Text(
                    text = "Free to play on Steam (optional in-game purchases may apply).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (info.steamRegionalPrice != null) {
                Text(
                    text = "Showing official Steam regional price.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = "No active multi-store deals right now — showing recorded all-time low & history above.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Attribution + optional direct SteamDB full timeline link
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        info.isFreeToPlay -> "Pricing from official Steam Store"
                        info.deals.isEmpty() && info.cheapestEverPrice == null -> "Pricing from official Steam Store"
                        !info.steamAppId.isNullOrBlank() -> "Full price timeline available on SteamDB"
                        else -> ""
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (!info.steamAppId.isNullOrBlank()) {
                    AssistChip(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://steamdb.info/app/${info.steamAppId}/")
                                    )
                                )
                            }
                        },
                        label = { Text("SteamDB") },
                        trailingIcon = {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(14.dp))
                        }
                    )
                }
            }
        }
    }
}

private fun buildChronologicalPoints(info: GamePriceInfo): List<PriceHistoryPoint> {
    if (info.localHistory.isNotEmpty()) return info.localHistory.sortedBy { it.recordedAtMs }
    val fallback = mutableListOf<PriceHistoryPoint>()
    val low = info.cheapestEverPrice
    val lowEpoch = info.cheapestEverDateEpochSec
    if (low != null && lowEpoch != null && lowEpoch > 0L) {
        fallback.add(PriceHistoryPoint(low, lowEpoch * 1000L, "cheapshark_low"))
    }
    if (info.hasActiveDeals) {
        fallback.add(PriceHistoryPoint(info.currentBestPrice, info.fetchedAtMs, "live_snapshot"))
    }
    return fallback.sortedBy { it.recordedAtMs }
}

@Composable
private fun PriceKpiTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isAmoledDark()) 0.7f else 0.85f))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PriceHistoryLineChart(
    points: List<PriceHistoryPoint>,
    retailPriceUsd: Double?,
    currencyRate: CurrencyRate,
    steamPriceBeatsUsLow: Boolean = false,
    lineColor: Color,
    lowColor: Color,
    latestColor: Color,
    gridColor: Color
) {
    val rawMax = points.maxOfOrNull { it.priceUsd } ?: 1.0
    val rawMin = points.minOfOrNull { it.priceUsd } ?: 0.0
    val includeRetail = retailPriceUsd != null && retailPriceUsd > 0.0 && retailPriceUsd >= rawMax * 0.99
    val combinedMax = if (includeRetail) maxOf(rawMax, retailPriceUsd) else rawMax
    val rawSpan = (combinedMax - rawMin).takeIf { it > 0.5 } ?: (combinedMax * 0.4).coerceAtLeast(1.0)
    // Pad Y-axis slightly so points aren't glued to floor/ceiling edges
    val axisMin = (rawMin - rawSpan * 0.15).coerceAtLeast(0.0)
    val axisMax = (combinedMax + rawSpan * 0.10).coerceAtLeast(axisMin + 1.0)
    val axisMid = (axisMin + axisMax) / 2.0
    val axisSpan = (axisMax - axisMin).coerceAtLeast(1.0)

    val axisDateFmt = remember { SimpleDateFormat("MMM yy", Locale.US) }
    val fullDateFmt = remember { SimpleDateFormat("d MMM yyyy", Locale.US) }
    var selectedIdx by remember(points) { mutableStateOf<Int?>(null) }

    val hasLowDot = points.indices.any { it != points.lastIndex && points[it].source == "cheapshark_low" }
    val hasMidDot = points.indices.any { it != points.lastIndex && points[it].source != "cheapshark_low" }
    val latestIsLowest = points.last().priceUsd <= rawMin + 0.01 && points.size >= 2
    val lowDotIsHigherThanMin = points.any { it.source == "cheapshark_low" && it.priceUsd > rawMin + 0.01 }
    val lowLegendLabel = if (steamPriceBeatsUsLow || lowDotIsHigherThanMin) "US Store Low*" else "All-Time Low"

    val activeIdx = selectedIdx?.coerceIn(0, points.lastIndex) ?: points.lastIndex
    val activePoint = points[activeIdx]
    val activeLabel = when {
        activeIdx == points.lastIndex && latestIsLowest -> "Latest (Lowest)"
        activeIdx == points.lastIndex -> "Latest"
        activePoint.source == "cheapshark_low" -> lowLegendLabel
        else -> "Snapshot"
    }
    val activeDotColor = when {
        activeIdx == points.lastIndex -> latestColor
        activePoint.source == "cheapshark_low" -> lowColor
        else -> lineColor
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Selected point readout pill
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = activeDotColor.copy(alpha = if (isAmoledDark()) 0.18f else 0.12f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(activeDotColor)
                    )
                    Text(
                        text = "$activeLabel • ${fullDateFmt.format(Date(activePoint.recordedAtMs))}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = currencyRate.format(activePoint.priceUsd),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = activeDotColor
                )
            }
        }

        // Y-axis + Canvas plot area
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .width(58.dp)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = currencyRate.format(axisMax),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = currencyRate.format(axisMid),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = currencyRate.format(axisMin),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .padding(horizontal = 6.dp, vertical = 10.dp)
                        .pointerInput(points) {
                            detectTapGestures { offset ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                selectedIdx = if (points.size <= 1) {
                                    0
                                } else {
                                    points.indices.minByOrNull { idx ->
                                        val px = (idx.toFloat() / (points.size - 1).toFloat()) * (w - 16f) + 8f
                                        kotlin.math.abs(offset.x - px)
                                    }
                                }
                            }
                        }
                ) {
                    val w = size.width
                    val h = size.height
                    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)

                    // Horizontal gridlines (max, mid, min)
                    listOf(0.0f, 0.5f, 1.0f).forEach { frac ->
                        val y = h * frac
                        drawLine(
                            color = gridColor.copy(alpha = 0.6f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.5f,
                            pathEffect = if (frac == 1.0f) null else dash
                        )
                    }

                    fun yFor(price: Double): Float {
                        val ratio = ((price - axisMin) / axisSpan).toFloat().coerceIn(0f, 1f)
                        return h - (ratio * h)
                    }

                    // Dashed Retail reference line
                    if (includeRetail) {
                        val ry = yFor(retailPriceUsd)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, ry),
                            end = Offset(w, ry),
                            strokeWidth = 2.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f), 0f)
                        )
                    }

                    val coords = if (points.size == 1) {
                        listOf(Offset(w * 0.5f, yFor(points[0].priceUsd)))
                    } else {
                        points.mapIndexed { idx, p ->
                            val x = (idx.toFloat() / (points.size - 1).toFloat()) * (w - 16f) + 8f
                            Offset(x, yFor(p.priceUsd))
                        }
                    }

                    if (points.size == 1) {
                        val y = coords.first().y
                        drawLine(
                            color = lineColor.copy(alpha = 0.45f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 3f,
                            pathEffect = dash
                        )
                    } else {
                        val linePath = Path().apply {
                            moveTo(coords.first().x, coords.first().y)
                            for (i in 1 until coords.size) {
                                lineTo(coords[i].x, coords[i].y)
                            }
                        }
                        val fillPath = Path().apply {
                            moveTo(coords.first().x, h)
                            coords.forEach { lineTo(it.x, it.y) }
                            lineTo(coords.last().x, h)
                            close()
                        }
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent)
                            )
                        )
                        drawPath(
                            path = linePath,
                            color = lineColor,
                            style = Stroke(width = 5f, cap = StrokeCap.Round)
                        )
                    }

                    // Selected point vertical guide
                    selectedIdx?.coerceIn(0, coords.lastIndex)?.let { sel ->
                        val sx = coords[sel].x
                        drawLine(
                            color = activeDotColor.copy(alpha = 0.55f),
                            start = Offset(sx, 0f),
                            end = Offset(sx, h),
                            strokeWidth = 2f,
                            pathEffect = dash
                        )
                    }

                    coords.forEachIndexed { idx, pt ->
                        val dotColor = when {
                            idx == coords.lastIndex -> latestColor
                            points.getOrNull(idx)?.source == "cheapshark_low" -> lowColor
                            else -> lineColor
                        }
                        val isSelected = idx == activeIdx
                        if (isSelected) {
                            drawCircle(color = dotColor.copy(alpha = 0.28f), radius = 16f, center = pt)
                        }
                        drawCircle(color = dotColor, radius = if (isSelected) 9.5f else 7.5f, center = pt)
                        drawCircle(color = Color.White, radius = if (isSelected) 4f else 3f, center = pt)
                    }
                }
            }
        }

        // X-axis dates aligned under plot area
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 66.dp, end = 6.dp),
            horizontalArrangement = if (points.size == 1) Arrangement.Center else Arrangement.SpaceBetween
        ) {
            Text(
                text = axisDateFmt.format(Date(points.first().recordedAtMs)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (points.size >= 3) {
                Text(
                    text = axisDateFmt.format(Date(points[points.size / 2].recordedAtMs)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (points.size >= 2) {
                Text(
                    text = axisDateFmt.format(Date(points.last().recordedAtMs)),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = latestColor
                )
            }
        }

        // Legend + interaction hint
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 66.dp, top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (hasLowDot) ChartLegendDot(lowLegendLabel, lowColor)
            if (hasMidDot) ChartLegendDot("Snapshot", lineColor)
            ChartLegendDot(if (latestIsLowest) "Latest (Lowest)" else "Latest", latestColor)
            if (includeRetail) ChartLegendDash("Retail", gridColor)
        }
        Text(
            text = if (points.size >= 2) {
                "Tap any dot to inspect date & price."
            } else {
                "First snapshot saved — future visits add trend points."
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 66.dp)
        )
    }
}

@Composable
private fun ChartLegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ChartLegendDash(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .width(12.dp)
                .height(2.dp)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StoreDealBarRow(
    deal: StoreDeal,
    maxPrice: Double,
    currencyRate: CurrencyRate,
    barColor: Color,
    onClick: () -> Unit
) {
    val frac = (deal.price / maxPrice).toFloat().coerceIn(0.08f, 1f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp, horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(barColor)
                )
                Text(
                    text = deal.storeName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (deal.savingsPercent > 0) {
                    Text(
                        text = "-${deal.savingsPercent}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = barColor
                    )
                }
                Text(
                    text = currencyRate.format(deal.price),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "Open deal",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(frac)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(barColor)
            )
        }
    }
}
