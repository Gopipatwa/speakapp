package com.speakpractice.feature.home

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.speakpractice.core.design.R as DesignR
import com.speakpractice.core.design.components.HapticButton
import com.speakpractice.core.model.Difficulty
import com.speakpractice.core.model.Scenario

/** Categories, difficulty chips and search. On wide screens it shows list and detail side by side. */
@Composable
fun ScenarioBrowserScreen(
    onStart: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.browser_title)) },
                navigationIcon = {
                    IconButton(onBack) { Icon(painterResource(DesignR.drawable.ic_back), stringResource(R.string.browser_back)) }
                },
            )
        },
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            val wide = maxWidth >= 840.dp
            val selected = state.results.firstOrNull { it.id == selectedId }
            if (wide) {
                Row(Modifier.fillMaxSize()) {
                    BrowserList(state, viewModel, Modifier.weight(1f)) { selectedId = it.id }
                    Column(Modifier.weight(1f).fillMaxHeight().padding(16.dp)) {
                        if (selected != null) {
                            ScenarioDetail(selected, onStart)
                        } else {
                            Text(stringResource(R.string.browser_pick), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            } else {
                BrowserList(state, viewModel, Modifier.fillMaxSize()) { onStart(it.id) }
            }
        }
    }
}

@Composable
private fun BrowserList(state: HomeUiState, vm: HomeViewModel, modifier: Modifier, onClick: (Scenario) -> Unit) {
    Column(modifier) {
        OutlinedTextField(
            value = state.filter.query,
            onValueChange = vm::setQuery,
            leadingIcon = { Icon(painterResource(DesignR.drawable.ic_search), null) },
            placeholder = { Text(stringResource(R.string.browser_search)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.categories.forEach { c ->
                FilterChip(selected = state.filter.category == c, onClick = { vm.setCategory(c) }, label = { Text(categoryLabel(c)) })
            }
        }
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Difficulty.entries.forEach { d ->
                FilterChip(selected = state.filter.difficulty == d, onClick = { vm.setDifficulty(d) }, label = { Text(difficultyLabel(d)) })
            }
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(state.results, key = { it.id }) { s ->
                Card(onClick = { onClick(s) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(s.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${categoryLabel(
                                s.category,
                            )} · ${difficultyLabel(s.difficulty)} · ${stringResource(R.string.browser_minutes, s.estimatedMinutes)}",
                            style = MaterialTheme.typography.labelMedium,
                        )
                        if (s.description.isNotBlank()) Text(s.description, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScenarioDetail(s: Scenario, onStart: (String) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(s.title, style = MaterialTheme.typography.headlineSmall)
            Text(s.description)
            Text(stringResource(R.string.browser_with, s.character.name, s.character.role), style = MaterialTheme.typography.labelLarge)
            HapticButton(stringResource(R.string.browser_start), { onStart(s.id) })
        }
    }
}

@Composable
private fun difficultyLabel(d: Difficulty) = stringResource(
    when (d) {
        Difficulty.EASY -> R.string.difficulty_easy
        Difficulty.MEDIUM -> R.string.difficulty_medium
        Difficulty.HARD -> R.string.difficulty_hard
    },
)

private fun categoryLabel(c: String) = c.replace('-', ' ').replaceFirstChar { it.uppercase() }
