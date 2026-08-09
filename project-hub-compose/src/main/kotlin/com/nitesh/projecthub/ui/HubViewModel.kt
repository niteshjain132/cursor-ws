package com.nitesh.projecthub.ui

import com.nitesh.projecthub.model.GitStatus
import com.nitesh.projecthub.model.ProjectDetail
import com.nitesh.projecthub.model.ProjectInfo
import com.nitesh.projecthub.service.ProjectService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.prefs.Preferences

data class HubUiState(
    val root: String = "",
    val projects: List<ProjectInfo> = emptyList(),
    val filter: String = "",
    val selected: String? = null,
    val detail: ProjectDetail? = null,
    val git: GitStatus? = null,
    val darkTheme: Boolean = true,
    val status: String = "Ready",
    val busy: Boolean = false,
    val error: String? = null,
) {
    val filtered: List<ProjectInfo>
        get() {
            val q = filter.trim().lowercase()
            return if (q.isEmpty()) projects
            else projects.filter { it.name.lowercase().contains(q) }
        }
}

class HubViewModel(private val projects: ProjectService) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = Preferences.userRoot().node("com.nitesh.projecthub")
    private val _state = MutableStateFlow(
        HubUiState(darkTheme = prefs.getBoolean("darkTheme", true), root = projects.root.toString())
    )
    val state: StateFlow<HubUiState> = _state.asStateFlow()

    fun refresh() {
        scope.launch {
            _state.update { it.copy(busy = true, status = "Scanning…", error = null) }
            try {
                val list = withContext(Dispatchers.IO) { projects.listProjects() }
                val selected = _state.value.selected ?: list.firstOrNull()?.name
                _state.update {
                    it.copy(projects = list, busy = false, status = "Ready", selected = selected)
                }
                if (selected != null) select(selected)
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, status = "Ready", error = e.message) }
            }
        }
    }

    fun setFilter(value: String) {
        _state.update { it.copy(filter = value) }
    }

    fun select(name: String) {
        scope.launch {
            _state.update { it.copy(selected = name, busy = true, status = "Loading $name…", error = null) }
            try {
                val detail = withContext(Dispatchers.IO) { projects.detail(name) }
                val git = withContext(Dispatchers.IO) { projects.gitStatus(name) }
                _state.update {
                    it.copy(detail = detail, git = git, busy = false, status = "Ready")
                }
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, status = "Ready", error = e.message) }
            }
        }
    }

    fun openVsCode(name: String? = _state.value.selected) {
        val target = name ?: return
        scope.launch {
            try {
                withContext(Dispatchers.IO) { projects.openInVsCode(target) }
                _state.update { it.copy(status = "Opened $target") }
            } catch (e: Exception) {
                _state.update { it.copy(error = e.message) }
            }
        }
    }

    fun reveal(name: String? = _state.value.selected) {
        val target = name ?: return
        scope.launch {
            try {
                withContext(Dispatchers.IO) { projects.revealInFinder(target) }
                _state.update { it.copy(status = "Revealed $target") }
            } catch (e: Exception) {
                _state.update { it.copy(error = e.message) }
            }
        }
    }

    fun fetch() {
        val name = _state.value.selected ?: return
        scope.launch {
            _state.update { it.copy(busy = true, status = "Fetching…", error = null) }
            try {
                withContext(Dispatchers.IO) { projects.fetch(name) }
                select(name)
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, status = "Ready", error = e.message) }
            }
        }
    }

    fun checkout(branch: String) {
        val name = _state.value.selected ?: return
        if (branch == _state.value.git?.branch) return
        scope.launch {
            _state.update { it.copy(busy = true, status = "Switching to $branch…", error = null) }
            try {
                withContext(Dispatchers.IO) { projects.checkout(name, branch) }
                refresh()
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, status = "Ready", error = e.message) }
                select(name)
            }
        }
    }

    fun toggleTheme() {
        val next = !_state.value.darkTheme
        prefs.putBoolean("darkTheme", next)
        _state.update { it.copy(darkTheme = next) }
    }

    fun dismissError() {
        _state.update { it.copy(error = null) }
    }
}
