package com.nitesh.projecthub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nitesh.projecthub.model.ProjectInfo
import com.nitesh.projecthub.ui.theme.MonoStyle
import com.nitesh.projecthub.ui.theme.ProjectHubTheme

@Composable
fun ProjectHubApp(vm: HubViewModel) {
    val state by vm.state.collectAsState()
    LaunchedEffect(Unit) { vm.refresh() }

    ProjectHubTheme(darkTheme = state.darkTheme) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                TopBar(
                    status = state.status,
                    busy = state.busy,
                    darkTheme = state.darkTheme,
                    onRefresh = vm::refresh,
                    onToggleTheme = vm::toggleTheme,
                )
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Sidebar(
                        projects = state.filtered,
                        selected = state.selected,
                        filter = state.filter,
                        onFilter = vm::setFilter,
                        onSelect = vm::select,
                        onOpen = { vm.openVsCode(it) },
                        modifier = Modifier.width(280.dp).fillMaxHeight(),
                    )
                    MainPane(
                        state = state,
                        onOpen = { vm.openVsCode() },
                        onReveal = { vm.reveal() },
                        onFetch = vm::fetch,
                        onCheckout = vm::checkout,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
                Footer(root = state.root, count = state.projects.size, dark = state.darkTheme)
            }
        }

        state.error?.let { msg ->
            AlertDialog(
                onDismissRequest = vm::dismissError,
                confirmButton = {
                    TextButton(onClick = vm::dismissError) { Text("OK") }
                },
                title = { Text("Project Hub") },
                text = { Text(msg) },
            )
        }
    }
}

@Composable
private fun TopBar(
    status: String,
    busy: Boolean,
    darkTheme: Boolean,
    onRefresh: () -> Unit,
    onToggleTheme: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Project Hub",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Compose · Spring",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.weight(1f))
            if (busy) {
                CircularProgressIndicator(
                    modifier = Modifier.padding(end = 8.dp).width(18.dp).height(18.dp),
                    strokeWidth = 2.dp,
                )
            }
            Text(
                text = status,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            IconButton(onClick = onToggleTheme) {
                Icon(
                    imageVector = if (darkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                    contentDescription = "Toggle theme",
                )
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh")
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
}

@Composable
private fun Sidebar(
    projects: List<ProjectInfo>,
    selected: String?,
    filter: String,
    onFilter: (String) -> Unit,
    onSelect: (String) -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface)
            .padding(12.dp),
    ) {
        Text(
            text = "PROJECTS",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = filter,
            onValueChange = onFilter,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Filter…") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            shape = RoundedCornerShape(10.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(projects, key = { it.name }) { project ->
                ProjectRow(
                    project = project,
                    selected = project.name == selected,
                    onClick = { onSelect(project.name) },
                    onDoubleClick = {
                        onSelect(project.name)
                        onOpen(project.name)
                    },
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Double-click to open in VS Code",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ProjectRow(
    project: ProjectInfo,
    selected: Boolean,
    onClick: () -> Unit,
    onDoubleClick: () -> Unit,
) {
    val bg = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    }
    var lastClick by remember { mutableStateOf(0L) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable {
                val now = System.currentTimeMillis()
                if (now - lastClick < 350) onDoubleClick() else onClick()
                lastClick = now
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = project.name,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (project.git) (project.branch ?: "git") else "local",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainPane(
    state: HubUiState,
    onOpen: () -> Unit,
    onReveal: () -> Unit,
    onFetch: () -> Unit,
    onCheckout: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val detail = state.detail
    val git = state.git

    Column(
        modifier = modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = detail?.info?.name ?: "Select a project",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = detail?.info?.path?.toString() ?: "Choose a folder from the sidebar",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    Button(
                        onClick = onOpen,
                        enabled = detail != null,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open in VS Code")
                    }
                    OutlinedButton(
                        onClick = onReveal,
                        enabled = detail != null,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Reveal in Finder")
                    }
                    if (git != null && detail?.info?.git == true) {
                        BranchDropdown(
                            branches = git.branches,
                            current = git.branch,
                            onCheckout = onCheckout,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PanelCard(title = "Overview", modifier = Modifier.weight(1.15f).fillMaxHeight()) {
                OverviewBody(detail)
            }
            PanelCard(title = "Git", modifier = Modifier.weight(0.85f).fillMaxHeight()) {
                GitBody(
                    detail = detail,
                    git = git,
                    onFetch = onFetch,
                    onCheckout = onCheckout,
                    onOpen = onOpen,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BranchDropdown(
    branches: List<String>,
    current: String?,
    onCheckout: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        TextField(
            value = current ?: "—",
            onValueChange = {},
            readOnly = true,
            label = { Text("Branch") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor().width(200.dp),
            shape = RoundedCornerShape(10.dp),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            branches.forEach { b ->
                DropdownMenuItem(
                    text = { Text(if (b == current) "● $b" else b) },
                    onClick = {
                        expanded = false
                        onCheckout(b)
                    },
                )
            }
        }
    }
}

@Composable
private fun PanelCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) { content() }
        }
    }
}

@Composable
private fun OverviewBody(detail: com.nitesh.projecthub.model.ProjectDetail?) {
    if (detail == null) {
        Text("Select a project", color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val scroll = rememberScrollState()
    Column(
        modifier = Modifier.verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        MetaBlock(
            buildString {
                appendLine("Path     ${detail.info.path}")
                appendLine("Git      ${if (detail.info.git) "yes" else "no"}")
                if (detail.info.git) {
                    appendLine("Branch   ${detail.info.branch ?: "—"}")
                    appendLine("Dirty    ${if (detail.info.dirty) "yes" else "no"}")
                    appendLine("Remote   ${detail.info.remoteUrl ?: "—"}")
                    appendLine("Commit   ${detail.info.lastCommit ?: "—"}")
                }
            },
        )
        SectionLabel(detail.readmeFile ?: "README")
        MetaBlock(detail.readmeText ?: "(no README)")
        SectionLabel("Files")
        MetaBlock(detail.files.joinToString("\n") { f ->
            (if (f.directory) "dir   " else "file  ") + f.name
        })
    }
}

@Composable
private fun GitBody(
    detail: com.nitesh.projecthub.model.ProjectDetail?,
    git: com.nitesh.projecthub.model.GitStatus?,
    onFetch: () -> Unit,
    onCheckout: (String) -> Unit,
    onOpen: () -> Unit,
) {
    if (detail?.info?.git != true || git == null) {
        Text("Not a git repository.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val scroll = rememberScrollState()
    Column(
        modifier = Modifier.verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onFetch, shape = RoundedCornerShape(10.dp)) { Text("Fetch") }
            Button(onClick = onOpen, shape = RoundedCornerShape(10.dp)) { Text("Open") }
        }
        SectionLabel("Branches")
        git.branches.forEach { b ->
            val on = b == git.branch
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (on) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.background.copy(alpha = 0.5f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (!on) Modifier.clickable { onCheckout(b) } else Modifier),
            ) {
                Text(
                    text = if (on) "●  $b" else "    $b",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
        SectionLabel("Status")
        MetaBlock(if (git.clean) "✓  Working tree clean" else git.files.joinToString("\n"))
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun MetaBlock(text: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = text,
            style = MonoStyle,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Composable
private fun Footer(root: String, count: Int, dark: Boolean) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    Surface(color = MaterialTheme.colorScheme.surface) {
        Text(
            text = "root: $root   ·   $count projects   ·   ${if (dark) "Dark" else "Light"}   ·   Compose Desktop",
            style = MonoStyle.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )
    }
}
