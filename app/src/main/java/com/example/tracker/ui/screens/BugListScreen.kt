package com.example.tracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tracker.data.local.BugEntity
import com.example.tracker.ui.BugViewModel
import com.example.tracker.ui.SyncUiStatus
import java.text.SimpleDateFormat
import java.util.Date


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BugListScreen(
    viewModel: BugViewModel,
    onAddBugClick: () -> Unit,
    onBugClick: (BugEntity) -> Unit
) {
    val bugs by viewModel.bugs.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Bug Tracker (CS4405)") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                actions = {
                    IconButton(onClick = { viewModel.triggerSync() }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Sync Now"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                viewModel.clearForm()
                onAddBugClick()
            }) {
                Icon(Icons.Default.Add, contentDescription = "Add Bug")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            SyncStatusBar(syncStatus = syncStatus)

            if (bugs.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No bug reports found.\nTap + to add a new bug report.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.Gray
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(bugs) { bug ->
                        BugItemCard(bug = bug, onClick = { onBugClick(bug) })
                    }
                }
            }
        }
    }
}

@Composable
fun SyncStatusBar(syncStatus: SyncUiStatus) {
    val (backgroundColor, textColor, textMessage) = when (syncStatus) {
        is SyncUiStatus.Idle -> Triple(Color(0xFFE0E0E0), Color.DarkGray, "Status: Ready")
        is SyncUiStatus.Syncing -> Triple(Color(0xFFBBDEFB), Color(0xFF0D47A1), "Syncing with backend...")
        is SyncUiStatus.Success -> Triple(Color(0xFFC8E6C9), Color(0xFF1B5E20), syncStatus.message)
        is SyncUiStatus.Error -> Triple(Color(0xFFFFCDD2), Color(0xFFB71C1C), "Offline / Sync error: ${syncStatus.message}")
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .padding(vertical = 8.dp, horizontal = 16.dp)
    ) {
        Text(
            text = textMessage,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun BugItemCard(bug: BugEntity, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bug.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                SyncIndicator(syncState = bug.syncState)
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = bug.description,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PriorityBadge(priority = bug.priority)
                    StatusBadge(status = bug.status)
                }

                val locale = LocalConfiguration.current.locales[0]
                val dateStr = SimpleDateFormat("MMM dd, HH:mm", locale).format(Date(bug.updatedAt))
                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Gray
                )
            }
        }
    }
}

@Composable
fun SyncIndicator(syncState: String) {
    val isSynced = syncState == BugEntity.SYNC_STATE_SYNCED
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (isSynced) Icons.Default.CloudDone else Icons.Default.CloudOff,
            contentDescription = syncState,
            tint = if (isSynced) Color(0xFF2E7D32) else Color(0xFFE65100),
            modifier = Modifier.padding(end = 4.dp)
        )
        Text(
            text = if (isSynced) "Synced" else "Pending",
            fontSize = 11.sp,
            color = if (isSynced) Color(0xFF2E7D32) else Color(0xFFE65100)
        )
    }
}

@Composable
fun PriorityBadge(priority: String) {
    val (bgColor, txtColor) = when (priority.uppercase()) {
        "HIGH" -> Pair(Color(0xFFFFEBEE), Color(0xFFC62828))
        "MEDIUM" -> Pair(Color(0xFFFFF3E0), Color(0xFFEF6C00))
        else -> Pair(Color(0xFFE8F5E9), Color(0xFF2E7D32))
    }

    Box(
        modifier = Modifier
            .background(bgColor, shape = RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = priority.uppercase(),
            color = txtColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun StatusBadge(status: String) {
    val (bgColor, txtColor) = when (status.uppercase()) {
        "OPEN" -> Pair(Color(0xFFE3F2FD), Color(0xFF1565C0))
        "IN_PROGRESS" -> Pair(Color(0xFFEDE7F6), Color(0xFF512DA8))
        "RESOLVED" -> Pair(Color(0xFFE8F5E9), Color(0xFF2E7D32))
        else -> Pair(Color(0xFFECEFF1), Color(0xFF37474F))
    }

    Box(
        modifier = Modifier
            .background(bgColor, shape = RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = status.replace("_", " ").uppercase(),
            color = txtColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
