package app.moneymanager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.domain.AllocationStatus
import app.moneymanager.ui.HomeViewModel

@Composable
fun AllocationListScreen(vm: HomeViewModel, status: AllocationStatus, onOpen: (String) -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val list = remember(state.items, status) { state.items.filter { it.allocation.status == status } }
    if (list.isEmpty()) {
        if (status == AllocationStatus.COMPLETED) EmptyState(Icons.Outlined.CheckCircle, "No completed allocations yet", "Allocations you mark as completed appear here.")
        else EmptyState(Icons.Outlined.Archive, "No archived allocations", "Archived allocations appear here.")
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ScreenPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(list, key = { it.allocation.id }, contentType = { "allocation" }) { AllocationCard(it, onOpen) }
    }
}
