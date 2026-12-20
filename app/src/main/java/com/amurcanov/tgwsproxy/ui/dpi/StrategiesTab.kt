package com.amurcanov.tgwsproxy.ui.dpi

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.amurcanov.tgwsproxy.DpiSession
import com.amurcanov.tgwsproxy.R
import com.amurcanov.tgwsproxy.ServiceSelection
import com.amurcanov.tgwsproxy.ServiceSelectionStore
import com.amurcanov.tgwsproxy.dpi.*
import com.amurcanov.tgwsproxy.ui.*
import java.text.DateFormat
import java.util.Date

@Composable
internal fun strategyLabel(command: String) =
    stringResource(R.string.strategy_id, command.hashCode().toUInt().toString(16).takeLast(6))

internal fun applyWithFeedback(context: Context, command: String): Boolean {
    val applied = runCatching { DpiSession.applyStrategy(context, command) }.isSuccess
    Toast.makeText(context, if (applied) R.string.strategy_selected else R.string.strategy_apply_error, Toast.LENGTH_SHORT).show()
    return applied
}

@Composable
internal fun StrategyCard(
    command: DpiCommand,
    record: ProbeRecord?,
    targets: Set<DpiProbeTarget>,
    selected: Boolean,
    enabled: Boolean,
    onApply: () -> Unit,
    onTest: (() -> Unit)? = null,
) {
    var details by remember(command.text) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().background(Brand.surface).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (selected) MonoLabel(stringResource(R.string.strategy_current), color = Brand.accent)
        Text(command.name ?: strategyLabel(command.text),
            color = Brand.ink, style = MaterialTheme.typography.titleSmall)
        if (record != null) {
            val youtube = targets.intersect(dpiTargetsFor(ServiceSelection(youtube = true)))
            val discord = targets - youtube
            val scores = listOf("YouTube" to youtube, "Discord" to discord).filter { it.second.isNotEmpty() }
            Text(scores.joinToString("   ·   ") { (name, hosts) ->
                "$name ${hosts.count { it in record.reached }}/${hosts.size}"
            }, color = if (record.reached == targets) Brand.accent else Brand.alert)
            if (record.time > 0) {
                MonoLabel(stringResource(R.string.strategy_time,
                    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(record.time)), record.elapsedMs))
            }
        } else MonoLabel(stringResource(R.string.strategy_untested))
        BrandLink(stringResource(if (details) R.string.command_hide else R.string.command_show), { details = !details })
        if (details) Text(command.text, style = MaterialTheme.typography.bodySmall, color = Brand.ink)
        if (!selected && (record == null || record.reached.isNotEmpty())) {
            BrandOutlineButton(stringResource(R.string.dpi_strategy_apply), onApply, enabled = enabled)
        }
        if (onTest != null) BrandOutlineButton(stringResource(R.string.strategy_retest), onTest, enabled = enabled)
    }
}

@Composable
internal fun StrategiesTab() {
    val context = LocalContext.current
    val store = remember(context) { DpiSettingsStore(context) }
    val initial = remember(context) { DpiStrategyTestService.state.value.selection ?: ServiceSelectionStore(context).read() }
    var youtube by rememberSaveable { mutableStateOf(initial.youtube || !initial.needsDpi) }
    var discord by rememberSaveable { mutableStateOf(initial.discord || !initial.needsDpi) }
    val selection = ServiceSelection(false, youtube, discord)
    val targets = dpiTargetsFor(selection)
    val test by DpiStrategyTestService.state.collectAsStateWithLifecycle()
    val dpi by DpiSession.state.collectAsStateWithLifecycle()
    var revision by remember { mutableIntStateOf(0) }
    val records = remember(targets, test.running) { store.probeRecords(targets) }
    val history = remember(targets, test.running) { store.probeHistory(targets) }
    val mine = remember(revision, test.running) { store.history() }
    val selected = remember(revision, test.running) { store.selectedCommand() }
    val available = remember(records, mine, selected) {
        val named = mine.associateBy { it.text }
        val commands = records.filterValues { it.reached.isNotEmpty() }.keys +
            store.successfulStrategies().filterNot { it in records } + listOfNotNull(selected)
        commands.map { named[it] ?: DpiCommand(it) }.sortedWith(
            compareByDescending<DpiCommand> { records[it.text]?.reached?.size ?: 0 }
                .thenBy { records[it.text]?.elapsedMs ?: Long.MAX_VALUE }
        )
    }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var pending by remember { mutableStateOf<String?>(null) }
    val enabled = !test.running && targets.isNotEmpty() && (dpi == DpiState.Off || dpi is DpiState.Running)
    fun check(command: String?) {
        if (dpi is DpiState.Running) pending = command.orEmpty()
        else DpiStrategyTestService.start(context, selection, command)
    }
    pending?.let { command ->
        BrandDialog(onDismiss = { pending = null }, modifier = Modifier.fillMaxWidth(.92f)) {
            Text(stringResource(R.string.strategy_pause), color = Brand.ink)
            Spacer(Modifier.height(12.dp))
            BrandButton(stringResource(R.string.dpi_strategy_test_start), onClick = {
                pending = null
                DpiStrategyTestService.start(context, selection, command.ifEmpty { null }, pause = true)
            })
            BrandLink(stringResource(android.R.string.cancel), { pending = null })
        }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            BrandHeader(stringResource(R.string.nav_strategies))
            SectionLabel(stringResource(R.string.test_targets))
            SwitchRow("YouTube", youtube, { youtube = it }, enabled = !test.running)
            SwitchRow("Discord", discord, { discord = it }, enabled = !test.running)
            Text(stringResource(R.string.strategy_hint), color = Brand.muted, style = MaterialTheme.typography.bodyMedium)
        }
        item {
            if (test.running) {
                MonoLabel(stringResource(R.string.dpi_strategy_test_progress, test.results.size, test.total))
                BrandOutlineButton(stringResource(R.string.dpi_strategy_test_stop), { DpiStrategyTestService.stop(context) })
            } else {
                if (dpi is DpiState.Failed) BrandLink(stringResource(R.string.dpi_action_stop), { DpiSession.stop(context) })
                if (test.results.isEmpty() || test.results.first().targets == targets) {
                    if (test.message != 0) Text(stringResource(test.message), color = Brand.alert)
                    val failed = test.results.count { it.startFailed }
                    if (failed > 0) MonoLabel(stringResource(R.string.dpi_strategy_test_start_failures, failed))
                    if (test.results.isNotEmpty()) {
                        val complete = test.results.count { it.reached == targets }
                        MonoLabel(stringResource(R.string.strategy_summary, complete, test.results.size))
                    }
                }
                if (targets.isEmpty()) Text(stringResource(R.string.repair_no_dpi_targets), color = Brand.alert)
                BrandButton(stringResource(R.string.strategy_scan), { check(null) }, enabled = enabled)
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(R.string.strategy_available, R.string.strategy_mine, R.string.strategy_history).forEachIndexed { index, label ->
                    Text(stringResource(label), color = if (page == index) Brand.accent else Brand.muted,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            .selectable(selected = page == index, role = Role.Tab, onClick = { page = index })
                            .padding(vertical = 12.dp))
                }
            }
        }
        val commands = if (page == 0) available else mine
        if (page == 2) {
            if (history.isEmpty()) item { MonoLabel(stringResource(R.string.no_checks)) }
            items(history) { entry ->
                StrategyCard(DpiCommand(entry.command), entry, targets, selected == entry.command, enabled,
                    { if (applyWithFeedback(context, entry.command)) revision++ }, { check(entry.command) })
            }
        } else {
            if (commands.isEmpty()) item { MonoLabel(stringResource(R.string.settings_v3_picker_empty)) }
            items(commands, key = { it.text }) { command ->
                StrategyCard(command, records[command.text], targets, selected == command.text, enabled,
                    { if (applyWithFeedback(context, command.text)) revision++ }, { check(command.text) })
            }
        }
    }
}
