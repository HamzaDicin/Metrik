package com.metrik.app.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.statusBarsPadding
import com.metrik.app.R
import com.metrik.app.ui.components.ActionCard
import com.metrik.app.ui.theme.MetrikTheme
import com.metrik.domain.currency.CurrencyCatalog
import com.metrik.domain.model.UnitSystem
import com.metrik.domain.model.UserPreferences

@Composable
fun HomeScreen(
    preferences: UserPreferences,
    onOpenCalculators: () -> Unit,
    onOpenProjects: () -> Unit,
    recent: List<com.metrik.domain.project.ProjectSummary> = emptyList(),
    onOpenProject: (Long) -> Unit = {},
) {
    val currency = CurrencyCatalog.resolve(preferences.defaultCurrencyCode)
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(R.drawable.metrik_logo),
            contentDescription = stringResource(R.string.app_name),
            modifier = Modifier.fillMaxWidth(0.8f).heightIn(max = 220.dp),
        )
        Text(
            stringResource(R.string.home_welcome),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.home_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(
                onClick = {},
                label = { Text(stringResource(R.string.home_offline_badge)) },
                leadingIcon = { Icon(Icons.Filled.CloudOff, null, Modifier.padding(0.dp)) },
                colors = AssistChipDefaults.assistChipColors(),
            )
            AssistChip(onClick = {}, label = { Text("${currency.code} · ${currency.symbol}") })
            AssistChip(
                onClick = {},
                label = {
                    Text(
                        stringResource(
                            if (preferences.unitSystem == UnitSystem.METRIC) R.string.units_metric else R.string.units_imperial,
                        ),
                    )
                },
            )
        }
        ActionCard(
            title = stringResource(R.string.home_quick_calc),
            description = stringResource(R.string.home_quick_calc_desc),
            icon = Icons.Filled.Calculate,
            onClick = onOpenCalculators,
        )
        ActionCard(
            title = stringResource(R.string.home_projects),
            description = stringResource(R.string.home_projects_desc),
            icon = Icons.Filled.FolderOpen,
            onClick = onOpenProjects,
        )
        if (recent.isNotEmpty()) {
            com.metrik.app.ui.components.SectionHeader(stringResource(R.string.home_recent), Modifier.fillMaxWidth())
            recent.forEach { s -> com.metrik.app.ui.projects.ProjectCard(s, onClick = { onOpenProject(s.project.id) }) }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomePreview() {
    MetrikTheme { HomeScreen(UserPreferences(), {}, {}) }
}
