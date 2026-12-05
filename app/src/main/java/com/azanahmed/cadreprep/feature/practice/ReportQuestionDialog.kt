package com.azanahmed.cadreprep.feature.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.azanahmed.cadreprep.core.model.Question
import com.azanahmed.cadreprep.core.model.QuestionReport
import com.azanahmed.cadreprep.core.model.QuestionReportReason

@Composable
fun ReportQuestionDialog(
    question: Question,
    isSubmitting: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSubmit: (QuestionReportReason, String) -> Unit,
) {
    var selectedReason by remember(question.questionId) {
        mutableStateOf(QuestionReportReason.WRONG_ANSWER)
    }
    var details by remember(question.questionId) { mutableStateOf("") }

    Dialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 480.dp)
                .testTag("report_question_dialog"),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Report Question Issue",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Saved locally in your report queue for offline editorial review.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    QuestionReportReason.entries.forEach { reason ->
                        val selected = selectedReason == reason
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("report_reason_${reason.name}")
                                .clickable(enabled = !isSubmitting) { selectedReason = reason },
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                1.dp,
                                if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { if (!isSubmitting) selectedReason = reason },
                                )
                                Text(
                                    text = reason.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = details,
                        onValueChange = { updated ->
                            if (updated.length <= QuestionReport.MAX_DETAILS_LENGTH) {
                                details = updated
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("report_details_input"),
                        label = { Text("Details (optional)") },
                        placeholder = { Text("Explain what needs correction...") },
                        minLines = 2,
                        maxLines = 4,
                        supportingText = {
                            Text("${details.length}/${QuestionReport.MAX_DETAILS_LENGTH}")
                        },
                    )
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isSubmitting,
                        modifier = Modifier.testTag("report_cancel_button"),
                    ) {
                        Text("Cancel")
                    }
                    TextButton(
                        onClick = { onSubmit(selectedReason, details) },
                        enabled = !isSubmitting,
                        modifier = Modifier.testTag("report_submit_button"),
                    ) {
                        Text(if (isSubmitting) "Saving..." else "Submit Report")
                    }
                }
            }
        }
    }
}
