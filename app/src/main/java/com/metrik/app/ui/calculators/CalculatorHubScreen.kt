package com.metrik.app.ui.calculators

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import com.metrik.app.R
import com.metrik.app.ui.components.ActionCard
import com.metrik.app.ui.components.SectionHeader
import com.metrik.app.ui.theme.MetrikTheme
import com.metrik.domain.model.CalculatorGroup
import com.metrik.domain.model.CalculatorType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorHubScreen(onOpen: (CalculatorType) -> Unit) {
    val grouped = CalculatorType.entries.groupBy { it.group }
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_calculators)) }) }) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CalculatorGroup.entries.forEach { group ->
                val types = grouped[group].orEmpty()
                if (types.isNotEmpty()) {
                    item(key = group.name) { SectionHeader(stringResource(group.titleRes)) }
                    items(types, key = { it.name }) { type ->
                        ActionCard(
                            title = stringResource(type.titleRes),
                            description = stringResource(type.descriptionRes),
                            icon = type.icon,
                            onClick = { onOpen(type) },
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HubPreview() {
    MetrikTheme { CalculatorHubScreen(onOpen = {}) }
}
