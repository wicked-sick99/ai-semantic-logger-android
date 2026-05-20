package com.practice.aisemanticlogger.feature.logs.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.practice.aisemanticlogger.core.domain.model.LogEntry
import com.practice.aisemanticlogger.core.domain.model.LogMetadata
import com.practice.aisemanticlogger.core.domain.model.LogTag
import com.practice.aisemanticlogger.core.domain.model.Severity
import com.practice.aisemanticlogger.feature.logs.ui.theme.AiLogTheme
import com.practice.aisemanticlogger.feature.logs.ui.theme.AiSemanticLoggerTheme
import com.practice.aisemanticlogger.feature.logs.ui.theme.color
import kotlinx.datetime.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogDetailBottomSheet(log: LogEntry, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AiLogTheme.BgSurface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DetailRow("ID", log.id)
            DetailRow("TIMESTAMP", log.timestamp.toString())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "SEVERITY".padEnd(12),
                    fontFamily = AiLogTheme.MonoFont,
                    color = AiLogTheme.TextSecondary,
                    fontSize = 12.sp
                )
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .background(log.severity.color())
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    log.severity.name,
                    fontFamily = AiLogTheme.MonoFont,
                    color = AiLogTheme.TextPrimary
                )
            }
            DetailRow("TAG", log.tag.raw)
            DetailRow("MESSAGE", log.message)
            DetailRow("LATENCY", "${log.metadata.latencyMs} ms")
            DetailRow("AI SOURCE", if (log.metadata.isAiGenerated) "✦ Yes" else "— No")
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column {
        Text(
            label,
            fontFamily = AiLogTheme.MonoFont,
            color = AiLogTheme.TextSecondary,
            fontSize = 12.sp
        )
        Text(
            value,
            fontFamily = AiLogTheme.MonoFont,
            color = AiLogTheme.TextPrimary,
            fontSize = 14.sp
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(showBackground = true)
@Composable
private fun LogDetailBottomSheetPreview() {
    AiSemanticLoggerTheme {
        LogDetailBottomSheet(
            log = LogEntry(
                id = "3",
                timestamp = Instant.fromEpochMilliseconds(1700000120000L),
                severity = Severity.WARN,
                tag = LogTag.NEURAL_ENGINE,
                message = "High latency detected in semantic analysis. The neural engine is experiencing some overhead due to complex query processing.",
                metadata = LogMetadata(800, true)
            ),
            onDismiss = {}
        )
    }
}
