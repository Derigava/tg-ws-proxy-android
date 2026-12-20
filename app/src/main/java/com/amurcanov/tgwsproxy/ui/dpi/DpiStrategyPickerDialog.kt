package com.amurcanov.tgwsproxy.ui.dpi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.amurcanov.tgwsproxy.DpiSession
import com.amurcanov.tgwsproxy.R
import com.amurcanov.tgwsproxy.ServiceSelectionStore
import com.amurcanov.tgwsproxy.dpi.DpiStrategyTestService
import com.amurcanov.tgwsproxy.dpi.dpiTargetsFor
import com.amurcanov.tgwsproxy.dpi.DpiCommand
import com.amurcanov.tgwsproxy.dpi.DpiSettingsStore

import com.amurcanov.tgwsproxy.ui.Brand
import com.amurcanov.tgwsproxy.ui.BrandDialog
import com.amurcanov.tgwsproxy.ui.BrandOutlineButton
import com.amurcanov.tgwsproxy.ui.MonoLabel


/**
 * "Change strategy" dialog (parity G-05): lists saved strategies and applies
 * the chosen one — switching to command mode, recording history and restarting
 * the running module through [DpiSession].
 */
@Composable
internal fun DpiStrategyPickerDialog(
    onDismiss: () -> Unit,
    includeHistory: Boolean = false,
    onApplied: () -> Unit = onDismiss,
) {
    val context = LocalContext.current
    val store = remember(context) { DpiSettingsStore(context) }

    val test by DpiStrategyTestService.state.collectAsStateWithLifecycle()
    val targets = remember(context) { dpiTargetsFor(ServiceSelectionStore(context).read()) }
    val probes = remember(store, test.running) { store.savedProbes(targets) }
    val commands = remember(store, probes, test.running, includeHistory) {
        val saved = store.selectableStrategies(includeHistory)
        (saved + probes.keys.map { DpiCommand(it) }).distinctBy { it.text }
            .sortedByDescending { probes[it.text]?.size ?: 0 }
    }

    fun apply(command: DpiCommand) {
        DpiSession.applyStrategy(context, command.text)
        onApplied()
    }

    BrandDialog(onDismiss = onDismiss) {
        Text(
            stringResource(R.string.dpi_change_strategy),
            style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
            color = Brand.ink,
        )
        if (commands.isEmpty()) {
            MonoLabel(stringResource(R.string.settings_v3_picker_empty), Modifier.padding(vertical = 12.dp))
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f, fill = false).heightIn(max = 420.dp).padding(vertical = 12.dp)) {
                items(commands, key = { it.text }) { command ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(command.name ?: command.text, color = Brand.ink)
                            if (command.name != null) MonoLabel(command.text)
                            probes[command.text]?.let { reached ->
                                MonoLabel(stringResource(R.string.dpi_strategy_test_score, reached.size, targets.size))
                            }
                        }
                        BrandOutlineButton(
                            text = stringResource(R.string.dpi_strategy_apply),
                            enabled = !test.running,
                            onClick = { apply(command) },
                        )
                    }
                }
            }
        }
        BrandOutlineButton(stringResource(R.string.vpn_offer_cancel), onClick = onDismiss)
    }
}
