package com.metrik.app.ui.calculators

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrik.app.R
import com.metrik.app.ui.calculators.form.DiagramCanvas
import com.metrik.app.ui.calculators.form.FieldSpec
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScreen(
    onBack: () -> Unit,
    onOpenProject: (Long) -> Unit,
    viewModel: CalculatorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val projects by viewModel.projectList.collectAsStateWithLifecycle()
    val spec = viewModel.spec
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var showSave by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collect { e ->
            when (e) {
                is CalculatorEvent.Saved -> {
                    if (e.updated) {
                        onBack()
                    } else scope.launch {
                        val res = snackbar.showSnackbar(
                            context.getString(R.string.saved_to_project, e.projectName),
                            actionLabel = context.getString(R.string.action_open),
                            duration = SnackbarDuration.Long,
                        )
                        if (res == SnackbarResult.ActionPerformed) onOpenProject(e.projectId)
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(viewModel.type.titleRes), maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) }
                },
                actions = {
                    IconButton(onClick = viewModel::reset) { Icon(Icons.Outlined.RestartAlt, stringResource(R.string.action_reset)) }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Box(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Button(
                        onClick = { showSave = true },
                        enabled = state.evaluation.output != null,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(if (state.editing != null) R.string.action_update_boq else R.string.action_save_boq))
                    }
                }
            }
        },
    ) { padding ->
        if (state.loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        val form = state.form
        val errors = state.evaluation.errors
        val visible = spec.visibleFields(form)

        @Composable
        fun errorFor(f: FieldSpec): String? =
            (errors.firstOrNull { it.field == f.id } ?: errors.firstOrNull { it.field == f.errorId })?.let { errorText(it, f, form) }

        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                DiagramCanvas(
                    spec.diagram(form),
                    description = stringResource(R.string.diagram_description, stringResource(spec.titleRes(form))),
                    modifier = Modifier.padding(8.dp),
                )
            }

            spec.visibleChoices(form).forEach { c -> ChoiceGroup(c, form[c.id]) { viewModel.setChoice(c.id, it) } }

            visible.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { f ->
                        NumberField(
                            field = f, form = form, error = errorFor(f),
                            onValue = { viewModel.setValue(f.id, it) },
                            onUnit = { viewModel.setUnit(f, it) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) Box(Modifier.weight(1f))
                }
            }

            if (spec.usesOpenings) {
                OpeningsEditor(
                    form, errors,
                    onUnit = viewModel::setOpeningUnit,
                    onAdd = viewModel::addOpening,
                    onUpdate = viewModel::updateOpening,
                    onRemove = viewModel::removeOpening,
                )
            }

            // errors that do not belong to a visible input (should be rare)
            val shownIds = visible.flatMap { listOf(it.id, it.errorId) }.toSet()
            val orphan = errors.firstOrNull { e -> e.field !in shownIds && !e.field.contains('[') }
            if (orphan != null) NoticeCard(stringResource(R.string.err_check_inputs) + " " + errorText(orphan, null, form), error = true)

            val output = state.evaluation.output
            if (output != null) {
                output.warnings.forEach { NoticeCard(warningText(it), error = false) }
                ResultsCard(output, state.units)
            } else if (errors.isNotEmpty()) {
                NoticeCard(stringResource(R.string.results_waiting), error = true)
            }
        }

        if (showSave) {
            val output = state.evaluation.output
            if (output != null) {
                SaveToBoqDialog(
                    projects = projects,
                    presetProjectId = state.presetProjectId,
                    editing = state.editing,
                    defaultPhase = state.editing?.phase ?: viewModel.type.defaultPhase,
                    defaultTitle = state.editing?.title ?: stringResource(spec.titleRes(form)),
                    onDismiss = { showSave = false },
                    onSave = { projectId, newName, phase, title, summary ->
                        showSave = false
                        viewModel.save(projectId, newName, phase, title, summary)
                    },
                    summary = summaryOf(output),
                )
            } else {
                showSave = false
            }
        }
    }
}
