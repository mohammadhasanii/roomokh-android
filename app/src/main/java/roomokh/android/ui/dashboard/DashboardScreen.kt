package roomokh.android.ui.dashboard

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import roomokh.android.R
import roomokh.android.core.Insights
import roomokh.android.data.model.ContractTime
import roomokh.android.data.model.ServiceDashboard
import roomokh.android.data.model.ServiceStatus
import roomokh.android.speedtest.SpeedResult
import roomokh.android.ui.common.UiText
import roomokh.android.ui.components.MessageBanner
import roomokh.android.ui.speed.formatMbps
import roomokh.android.ui.speed.formatWhen
import roomokh.android.ui.theme.Accent
import roomokh.android.ui.theme.Danger
import roomokh.android.ui.theme.Ink
import roomokh.android.ui.theme.InkMuted
import roomokh.android.ui.theme.Outline
import roomokh.android.ui.theme.StatusBar
import roomokh.android.ui.theme.Success
import roomokh.android.ui.theme.Surface
import roomokh.android.ui.theme.SurfaceMuted
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.roundToInt

private const val MISSING = "\u2014"

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    lastSpeed: SpeedResult?,
    onSpeedTest: (planMbps: Int?) -> Unit,
    onSignedOut: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.signedOut) {
        if (state.signedOut) onSignedOut()
    }

    DashboardContent(
        state = state,
        onRefresh = viewModel::refresh,
        onLogout = viewModel::logout,
        lastSpeed = lastSpeed,
        onSpeedTest = { onSpeedTest(state.data?.planMbps) },
    )
}

@Composable
private fun DashboardContent(
    state: DashboardUiState,
    onRefresh: () -> Unit,
    onLogout: () -> Unit,
    lastSpeed: SpeedResult?,
    onSpeedTest: () -> Unit,
) {
    var confirmLogout by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().navigationBarsPadding()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Header(state, onRefresh, onLogout = { confirmLogout = true })

            state.error?.let { error ->
                Column(horizontalAlignment = Alignment.End) {
                    MessageBanner(message = error, isError = true)
                    TextButton(onClick = onRefresh) { Text(stringResource(R.string.action_retry), color = Accent) }
                }
            }

            val data = state.data
            if (data != null) {
                QuotaCard(data, state, onRefresh)
                ContractCard(data)
                TrafficTiles(data)
            } else if (state.isLoading) {
                Box(Modifier.fillMaxWidth().padding(top = 96.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Accent)
                }
            }

            SpeedCard(lastSpeed, onSpeedTest)

            Footer()
        }

        // Floats over the content so nothing shifts when it goes away.
        if (state.showLoginSuccess) {
            MessageBanner(
                message = UiText.Res(R.string.success_title),
                isError = false,
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
            )
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text(stringResource(R.string.logout_title)) },
            text = { Text(stringResource(R.string.logout_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    onLogout()
                }) { Text(stringResource(R.string.action_logout), color = Accent) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) {
                    Text(stringResource(R.string.action_cancel), color = Ink)
                }
            },
        )
    }
}

@Composable
private fun Header(state: DashboardUiState, onRefresh: () -> Unit, onLogout: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BrandMark()
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val username = state.data?.username ?: MISSING
            val description = stringResource(R.string.username_value, username)
            Text(
                text = username,
                style = MaterialTheme.typography.labelMedium,
                color = InkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { contentDescription = description },
            )
        }
        state.data?.let { StatusChip(it.status) }
        IconButton(onClick = onRefresh, enabled = !state.isLoading) {
            if (state.isLoading && state.data != null) {
                CircularProgressIndicator(Modifier.size(20.dp), color = Accent, strokeWidth = 2.dp)
            } else {
                Icon(Icons.Filled.Refresh, stringResource(R.string.action_refresh), tint = Ink)
            }
        }
        IconButton(onClick = onLogout) {
            Icon(Icons.AutoMirrored.Filled.ExitToApp, stringResource(R.string.action_logout), tint = InkMuted)
        }
    }
}

/** The startup screen's mark on its ink green, at header size. */
@Composable
private fun BrandMark() {
    Box(
        Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(StatusBar),
        contentAlignment = Alignment.Center,
    ) {
        // The drawable has wide adaptive icon margins, so it is drawn larger than the tile.
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.requiredSize(52.dp),
        )
    }
}

/** Source code link and installed version, on one quiet line. */
@Composable
private fun Footer() {
    val context = LocalContext.current
    val version = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
    }
    val noBrowser = stringResource(R.string.no_browser)
    val address = stringResource(R.string.github_address)

    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://$address")))
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(context, noBrowser, Toast.LENGTH_SHORT).show()
            }
        }) {
            Icon(painterResource(R.drawable.ic_github), stringResource(R.string.github_description), tint = InkMuted)
        }
        Text(
            stringResource(R.string.version_label, version ?: MISSING),
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
            color = InkMuted,
        )
    }
}

@Composable
private fun StatusChip(status: ServiceStatus) {
    val (label, color) = when (status) {
        ServiceStatus.ONLINE -> R.string.status_online to Success
        ServiceStatus.OFFLINE -> R.string.status_offline to Danger
        ServiceStatus.UNKNOWN -> R.string.status_unknown to InkMuted
    }
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(SurfaceMuted)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = Ink)
    }
}

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Surface)
            .border(1.dp, Outline, shape)
            .padding(14.dp),
        content = content,
    )
}

@Composable
private fun Caption(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = InkMuted)
}

@Composable
private fun CardTitle(title: String, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Ink, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
private fun QuotaCard(data: ServiceDashboard, state: DashboardUiState, onRetry: () -> Unit) {
    val remaining = data.remainingQuotaGb
    val total = data.packageVolumeGb?.takeIf { it > 0 }
    // The ring grows a little with large fonts so its label still fits.
    val ringSize = 128.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.3f)

    Card {
        CardTitle(stringResource(R.string.label_quota))
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val fraction = if (remaining != null && total != null) (remaining / total).toFloat() else 0f
            val description = if (remaining != null && total != null) {
                stringResource(R.string.ring_description, formatNumber(remaining), formatNumber(total))
            } else {
                stringResource(R.string.label_quota)
            }
            QuotaRing(fraction = fraction, description = description, size = ringSize) {
                when {
                    remaining != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(formatNumber(remaining), style = MaterialTheme.typography.titleLarge, color = Ink)
                        Caption(stringResource(R.string.gb_left))
                    }

                    state.quota == QuotaState.LOADING ->
                        CircularProgressIndicator(Modifier.size(28.dp), color = Accent, strokeWidth = 3.dp)

                    else -> Text(MISSING, style = MaterialTheme.typography.titleLarge, color = InkMuted)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (remaining != null) {
                    if (total != null) {
                        val percent = (remaining / total * 100).roundToInt()
                        Text(
                            stringResource(R.string.quota_percent_of, percent.toString(), formatNumber(total)),
                            style = MaterialTheme.typography.titleMedium,
                            color = Ink,
                        )
                        Caption(stringResource(R.string.quota_used, formatNumber((total - remaining).coerceAtLeast(0.0))))
                    }
                    Insights.gbPerDay(remaining, state.daysToReset)?.let {
                        Text(
                            stringResource(R.string.quota_per_day, formatNumber((it * 10).roundToInt() / 10.0)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Accent,
                        )
                    }
                } else {
                    if (state.quota == QuotaState.LOADING) {
                        Caption(stringResource(R.string.quota_loading))
                    } else {
                        Text(
                            stringResource(R.string.quota_failed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Ink,
                        )
                        TextButton(onClick = onRetry, enabled = !state.isLoading) {
                            Text(stringResource(R.string.action_retry), color = Accent)
                        }
                    }
                    total?.let { Caption(stringResource(R.string.quota_package, formatNumber(it))) }
                }
            }
        }

        if (state.cycleLength > 0) {
            Spacer(Modifier.height(12.dp))
            val toReset = pluralStringResource(R.plurals.days_until_reset, state.daysToReset, state.daysToReset)
            val day = (state.cycleLength - state.daysToReset + 1).coerceIn(1, state.cycleLength)
            val position = stringResource(R.string.cycle_day, day.toString(), state.cycleLength.toString())
            Row(Modifier.fillMaxWidth()) {
                Text(
                    toReset,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ink,
                    modifier = Modifier.weight(1f),
                )
                Caption(position)
            }
            Spacer(Modifier.height(4.dp))
            CycleBar(state.daysToReset, state.cycleLength, "$position, $toReset")
        }
    }
}

@Composable
private fun ContractCard(data: ServiceDashboard) {
    val left = data.contractDaysLeft
    val used = data.contractDaysUsed
    val total = data.packageDurationDays?.takeIf { it > 0 }
    val percent = data.contractPercentLeft

    Card {
        CardTitle(stringResource(R.string.label_contract)) {
            percent?.let {
                val zone = Insights.zone(it)
                Text(
                    stringResource(zoneLabel(zone)),
                    style = MaterialTheme.typography.labelLarge,
                    color = zoneColor(zone),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(
                text = left?.let { pluralStringResource(R.plurals.days_left, it, it) } ?: MISSING,
                style = MaterialTheme.typography.titleLarge,
                color = Ink,
                modifier = Modifier.weight(1f),
            )
            percent?.let { Caption(stringResource(R.string.contract_percent_remaining, it.toString())) }
        }
        data.contractTime?.let { Caption(formatContractTime(it)) }
        percent?.let {
            Spacer(Modifier.height(8.dp))
            val description = stringResource(
                R.string.zone_description,
                it.toString(),
                stringResource(zoneLabel(Insights.zone(it))),
            )
            ZoneBar(it, description)
            Row(Modifier.fillMaxWidth()) {
                Text("0%", style = MaterialTheme.typography.labelMedium, color = InkMuted, modifier = Modifier.weight(1f))
                Text("100%", style = MaterialTheme.typography.labelMedium, color = InkMuted, textAlign = TextAlign.End)
            }
        }
        if (total != null) {
            Spacer(Modifier.height(6.dp))
            Caption(
                if (used != null) {
                    stringResource(R.string.days_used_of_total, used.toString(), total.toString())
                } else {
                    pluralStringResource(R.plurals.days_total, total, total)
                }
            )
        }
    }
}

@Composable
private fun SpeedCard(last: SpeedResult?, onTest: () -> Unit) {
    Card {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.speed_title), style = MaterialTheme.typography.titleMedium, color = Ink)
                if (last == null) {
                    Caption(stringResource(R.string.speed_never))
                } else {
                    Caption(
                        stringResource(
                            R.string.speed_last,
                            formatMbps(last.downloadMbps),
                            formatMbps(last.uploadMbps),
                            formatMbps(last.pingMs),
                        )
                    )
                    Text(
                        formatWhen(last.measuredAt),
                        style = MaterialTheme.typography.labelMedium,
                        color = InkMuted,
                    )
                }
            }
            TextButton(onClick = onTest) { Text(stringResource(R.string.speed_start), color = Accent) }
        }
    }
}

/** Only shown when the page reports these amounts. */
@Composable
private fun TrafficTiles(data: ServiceDashboard) {
    val tiles = listOfNotNull(
        data.timedTrafficGb?.let { R.string.label_timed_traffic to it },
        data.extraTrafficGb?.let { R.string.label_extra_traffic to it },
    )
    if (tiles.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.forEach { (label, value) ->
            Card(Modifier.weight(1f)) {
                Caption(stringResource(label))
                Text(
                    stringResource(R.string.gigabytes, formatNumber(value)),
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink,
                )
            }
        }
    }
}

private fun zoneLabel(zone: Insights.Zone): Int = when (zone) {
    Insights.Zone.EXCELLENT -> R.string.zone_excellent
    Insights.Zone.GOOD -> R.string.zone_good
    Insights.Zone.ENDING_SOON -> R.string.zone_ending_soon
    Insights.Zone.CRITICAL -> R.string.zone_critical
}

@Composable
private fun formatContractTime(time: ContractTime): String {
    val parts = mutableListOf<String>()
    if (time.years > 0) parts += pluralStringResource(R.plurals.years, time.years, time.years)
    if (time.months > 0) parts += pluralStringResource(R.plurals.months, time.months, time.months)
    if (time.weeks > 0) parts += pluralStringResource(R.plurals.weeks, time.weeks, time.weeks)
    if (time.days > 0) parts += pluralStringResource(R.plurals.days, time.days, time.days)
    if (time.hours > 0) parts += stringResource(R.string.hours_short, time.hours.toString())
    return parts.joinToString(" ").ifEmpty { MISSING }
}

private fun formatNumber(value: Double): String =
    DecimalFormat("0.##", DecimalFormatSymbols(Locale.US)).format(value)
