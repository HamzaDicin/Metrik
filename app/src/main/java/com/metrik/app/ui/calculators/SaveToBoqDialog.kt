package com.metrik.app.ui.calculators

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.metrik.app.R
import com.metrik.domain.model.WorkPhase
import com.metrik.domain.project.BoqItem
import com.metrik.domain.project.ProjectSummary

private const val NEW_PROJECT = -1L

/** Generic dropdown: a read-only outlined field that opens a menu when tapped. */
@Composable
fun <T> DropdownField(
    label: String,
    selected: T,
    options: List<T>,
    text: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        OutlinedTextField(
            value = text(selected),
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, null) },
            modifier = Modifier.fillMaxWidth(),
        )
        // Transparent layer on top so a tap anywhere on the field opens the menu.
        Surface(
            onClick = { open = true },
            color = Color.Transparent,
            modifier = Modifier.matchParentSize().padding(top = 8.dp).semantics { contentDescription = label },
        ) {}
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { o ->
                DropdownMenuItem(text = { Text(text(o)) }, onClick = { open = false; onSelect(o) })
            }
        }
    }
}

@Composable
fun SaveToBoqDialog(
    projects: List<ProjectSummary>,
    presetProjectId: Long?,
    editing: BoqItem?,
    defaultPhase: WorkPhase,
    defaultTitle: String,
    summary: String,
    onDismiss: () -> Unit,
    onSave: (projectId: Long?, newProjectName: String?, phase: WorkPhase, title: String, summary: String) -> Unit,
) {
    val ids = projects.map { it.project.id } + NEW_PROJECT
    val initial = presetProjectId?.takeIf { id -> projects.any { it.project.id == id } } ?: projects.firstOrNull()?.project?.id ?: NEW_PROJECT
    var projectId by rememberSaveable { mutableLongStateOf(initial) }
    var newName by rememberSaveable { mutableStateOf("") }
    var phase by rememberSaveable { mutableStateOf(defaultPhase) }
    var title by rememberSaveable { mutableStateOf(defaultTitle) }
    val newNameMissing = projectId == NEW_PROJECT && newName.isBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (editing != null) R.string.action_update_boq else R.string.action_save_boq)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(summary, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                DropdownField(
                    label = stringResource(R.string.field_project),
                    selected = projectId,
                    options = ids,
                    text = { id -> if (id == NEW_PROJECT) stringResource(R.string.project_new) else projects.firstOrNull { it.project.id == id }?.project?.name.orEmpty() },
                    onSelect = { projectId = it },
                )
                if (projectId == NEW_PROJECT) {
                    OutlinedTextField(
                        value = newName, onValueChange = { newName = it },
                        label = { Text(stringResource(R.string.field_project_name)) },
                        singleLine = true,
                        isError = newNameMissing,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                DropdownField(
                    label = stringResource(R.string.field_phase),
                    selected = phase,
                    options = WorkPhase.entries,
                    text = { stringResource(it.titleRes) },
                    onSelect = { phase = it },
                )
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text(stringResource(R.string.field_item_title)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !newNameMissing,
                onClick = { onSave(projectId.takeIf { it != NEW_PROJECT }, newName.takeIf { projectId == NEW_PROJECT }, phase, title, summary) },
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
