package com.wavedroid.app.ui.downloads

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wavedroid.app.domain.model.DownloadStatus
import com.wavedroid.app.domain.model.DownloadTask
import com.wavedroid.app.ui.components.ArtworkImage
import com.wavedroid.app.ui.i18n.LocalStrings
import com.wavedroid.app.util.FormatUtils
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    onBack: () -> Unit,
    viewModel: DownloadsViewModel = hiltViewModel()
) {
    val strings = LocalStrings.current
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()

    val activeTasks = tasks.filter {
        it.status in setOf(
            DownloadStatus.QUEUED,
            DownloadStatus.DOWNLOADING,
            DownloadStatus.CONVERTING,
            DownloadStatus.SAVING
        )
    }
    val completedTasks = tasks.filter { it.status == DownloadStatus.COMPLETED }
    val failedOrCancelled = tasks.filter {
        it.status == DownloadStatus.FAILED || it.status == DownloadStatus.CANCELLED
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.downloadQueueTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back)
                    }
                },
                actions = {
                    if (completedTasks.isNotEmpty() || failedOrCancelled.isNotEmpty()) {
                        TextButton(onClick = viewModel::clearFinished) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.clear)
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (tasks.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = strings.queueEmptyTitle,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.queueEmptyDesc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (activeTasks.isNotEmpty()) {
                    item {
                        SectionHeader(strings.activeQueuedFn(activeTasks.size))
                    }
                    items(activeTasks, key = { it.id }) { task ->
                        DownloadTaskCard(
                            task = task,
                            onCancel = { viewModel.cancelTask(task.id) },
                            onRetry = {},
                            onRemove = {},
                            onPlay = {}
                        )
                    }
                }

                if (failedOrCancelled.isNotEmpty()) {
                    item {
                        SectionHeader(strings.failedCancelledFn(failedOrCancelled.size))
                    }
                    items(failedOrCancelled, key = { it.id }) { task ->
                        DownloadTaskCard(
                            task = task,
                            onCancel = {},
                            onRetry = { viewModel.retryTask(task.id) },
                            onRemove = { viewModel.removeTask(task.id) },
                            onPlay = {}
                        )
                    }
                }

                if (completedTasks.isNotEmpty()) {
                    item {
                        SectionHeader(strings.completedFn(completedTasks.size))
                    }
                    items(completedTasks, key = { it.id }) { task ->
                        DownloadTaskCard(
                            task = task,
                            onCancel = {},
                            onRetry = {},
                            onRemove = { viewModel.removeTask(task.id) },
                            onPlay = { viewModel.playCompletedTask(task) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 6.dp)
    )
}

@Composable
private fun DownloadTaskCard(
    task: DownloadTask,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
    onPlay: () -> Unit
) {
    val strings = LocalStrings.current
    val isActive = task.status in setOf(
        DownloadStatus.QUEUED,
        DownloadStatus.DOWNLOADING,
        DownloadStatus.CONVERTING,
        DownloadStatus.SAVING
    )

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (task.status == DownloadStatus.COMPLETED) Modifier.clickable(onClick = onPlay) else Modifier)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ArtworkImage(
                    uri = task.thumbnailUrl,
                    contentDescription = task.title,
                    modifier = Modifier.size(50.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val formatBadge = buildString {
                        append(task.format.name)
                        if (task.bitrateKbps > 0) append(" ${task.bitrateKbps}k")
                        if (task.expectedBytes > 0L) {
                            append(" • ")
                            append(FormatUtils.formatFileSize(task.expectedBytes))
                        }
                    }
                    Text(
                        text = "${task.artist} • $formatBadge",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                when (task.status) {
                    DownloadStatus.QUEUED,
                    DownloadStatus.DOWNLOADING,
                    DownloadStatus.CONVERTING -> {
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.cancel)
                        }
                    }
                    DownloadStatus.SAVING -> Unit
                    DownloadStatus.COMPLETED -> {
                        IconButton(onClick = onPlay) {
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = strings.play,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DownloadStatus.FAILED,
                    DownloadStatus.CANCELLED -> {
                        IconButton(onClick = onRetry) {
                            Icon(Icons.Rounded.Refresh, contentDescription = strings.retry)
                        }
                        IconButton(onClick = onRemove) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.remove)
                        }
                    }
                }
            }

            if (isActive) {
                Spacer(modifier = Modifier.height(10.dp))
                if (task.status == DownloadStatus.QUEUED || task.status == DownloadStatus.CONVERTING || task.status == DownloadStatus.SAVING) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(
                        progress = { task.progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                val statusDetail = when (task.status) {
                    DownloadStatus.QUEUED -> strings.queuedStatus
                    DownloadStatus.CONVERTING -> strings.preparingFileStatus
                    DownloadStatus.SAVING -> strings.savingFolderStatus
                    else -> buildString {
                        append("${(task.progress * 100).roundToInt()}%")
                        if (task.downloadedBytes > 0L) {
                            append(" • ${FormatUtils.formatFileSize(task.downloadedBytes)}")
                        }
                        if (task.speedText.isNotBlank()) {
                            append(" • ${task.speedText}")
                        }
                    }
                }
                Text(
                    text = statusDetail,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (task.status == DownloadStatus.FAILED || task.status == DownloadStatus.CANCELLED) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = task.errorMessage ?: strings.downloadFailedDefault,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
