package com.nextdesk.app.ui.export

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.nextdesk.app.R
import com.nextdesk.app.export.PdfExporter
import com.nextdesk.app.export.PdfLayout
import com.nextdesk.app.export.PdfOptions
import com.nextdesk.app.export.PdfOrientation
import com.nextdesk.app.export.PdfPaper
import kotlinx.coroutines.launch
import java.io.File

/**
 * Diálogo de exportação em PDF: escolhe papel, margens, texto de cabeçalho/rodapé e então
 * salva num arquivo escolhido pela pessoa ou compartilha. [pageIds] nulo exporta o caderno todo.
 */
@Composable
fun PdfExportDialog(
    exporter: PdfExporter,
    notebookId: Long,
    pageIds: List<Long>?,
    suggestedName: String,
    onDismiss: () -> Unit,
    beforeExport: suspend () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var options by remember { mutableStateOf(PdfOptions()) }
    var busy by remember { mutableStateOf(false) }
    val fileName = PdfLayout.safeFileName(suggestedName)

    fun finish(result: Result<Int>) {
        busy = false
        result.onSuccess {
            Toast.makeText(context, context.resources.getQuantityString(R.plurals.export_done, it, it), Toast.LENGTH_LONG).show()
            onDismiss()
        }.onFailure {
            Toast.makeText(context, context.getString(R.string.export_failed), Toast.LENGTH_LONG).show()
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            beforeExport()
            finish(exporter.export(notebookId, pageIds, options, uri))
        }
    }

    fun share() {
        busy = true
        scope.launch {
            beforeExport()
            val file = File(File(context.cacheDir, "shared"), "$fileName.pdf")
            val result = exporter.exportToFile(notebookId, pageIds, options, file)
            result.onSuccess {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(send, context.getString(R.string.export_share)))
            }
            finish(result)
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.export_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Label(R.string.export_paper)
                ChipRow(
                    selected = options.paperSize,
                    items = listOf(
                        PdfPaper.PAGE to R.string.export_paper_page, "A4" to R.string.paper_a4, "A3" to R.string.paper_a3,
                        "A5" to R.string.paper_a5, "LETTER" to R.string.paper_letter,
                    ),
                ) { options = options.copy(paperSize = it) }

                if (options.paperSize != PdfPaper.PAGE) {
                    Label(R.string.export_orientation)
                    ChipRow(
                        selected = options.orientation,
                        items = listOf(
                            PdfOrientation.AUTO to R.string.export_orientation_auto,
                            PdfOrientation.PORTRAIT to R.string.orientation_portrait,
                            PdfOrientation.LANDSCAPE to R.string.orientation_landscape,
                        ),
                    ) { options = options.copy(orientation = it) }
                }

                Label(R.string.export_margin, options.marginMm)
                Slider(
                    value = options.marginMm.toFloat(), onValueChange = { options = options.copy(marginMm = it.toInt()) },
                    valueRange = 0f..30f, steps = 5,
                )

                OutlinedTextField(
                    value = options.header, onValueChange = { options = options.copy(header = it) },
                    label = { Text(stringResource(R.string.export_header)) }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = options.footer, onValueChange = { options = options.copy(footer = it) },
                    label = { Text(stringResource(R.string.export_footer)) }, singleLine = true,
                    supportingText = { Text(stringResource(R.string.export_placeholders)) },
                    modifier = Modifier.fillMaxWidth(),
                )

                SwitchRow(R.string.export_page_numbers, options.pageNumbers) { options = options.copy(pageNumbers = it) }
                SwitchRow(R.string.export_background, options.includeBackground) { options = options.copy(includeBackground = it) }

                if (busy) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.padding(4.dp))
                        Text(stringResource(R.string.export_working))
                    }
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(enabled = !busy, onClick = ::share) { Text(stringResource(R.string.export_share)) }
                TextButton(enabled = !busy, onClick = { saveLauncher.launch("$fileName.pdf") }) {
                    Text(stringResource(R.string.export_save_as))
                }
            }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun Label(text: Int, value: Int? = null) {
    Text(
        stringResource(text) + if (value != null) ": $value mm" else "",
        style = MaterialTheme.typography.labelLarge,
    )
}

@Composable
private fun ChipRow(selected: String, items: List<Pair<String, Int>>, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { (value, label) ->
            FilterChip(selected = selected == value, onClick = { onSelect(value) }, label = { Text(stringResource(label)) })
        }
    }
}

@Composable
private fun SwitchRow(label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
