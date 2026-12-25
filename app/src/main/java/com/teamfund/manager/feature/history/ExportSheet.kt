package com.teamfund.manager.feature.history

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.teamfund.manager.core.designsystem.AppSheet
import com.teamfund.manager.core.designsystem.Chevron
import com.teamfund.manager.core.designsystem.Muted
import com.teamfund.manager.core.designsystem.RuledRow
import com.teamfund.manager.core.util.CsvExporter
import com.teamfund.manager.feature.team.TeamState
import java.io.File
import java.time.LocalDate

@Composable
fun ExportSheet(state: TeamState, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val players = state.players.associateBy { it.id }
    fun share(kind: String, csv: String) {
        onDismiss()
        shareCsv(context, csv, fileName(state.team?.name.orEmpty(), kind))
    }
    AppSheet("Export a CSV file", onDismiss) {
        Column {
            RuledRow("Full report", "Totals, balances and every entry", {
                share(
                    "report",
                    CsvExporter.exportFullReport(
                        teamName = state.team?.name.orEmpty(), summary = state.finance, playerSummaries = state.summaries,
                        players = players, expenses = state.expenses, contributions = state.contributions,
                        settlements = state.settlements, fines = state.fines, currencyCode = state.currencyCode
                    )
                )
            }, 72.dp) { Chevron() }
            RuledRow("Money paid up front", "Can be imported again", { share("contributions", CsvExporter.exportContributions(state.contributions, players)) }, 72.dp) { Chevron() }
            RuledRow("Expenses", "Can be imported again", { share("expenses", CsvExporter.exportExpenses(state.expenses, players)) }, 72.dp) { Chevron() }
        }
        Muted("A CSV is a report, not a full backup. Matches and who shared each cost are not in the files you can import.")
    }
}

private fun shareCsv(context: Context, content: String, filename: String) {
    val file = File(context.cacheDir, filename)
    file.writeText(content)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }, "Export $filename"))
}

private fun fileName(teamName: String, kind: String): String {
    val slug = teamName.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "team" }
    return "$slug-$kind-${LocalDate.now()}.csv"
}
