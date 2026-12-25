package com.teamfund.manager.feature.team

import com.teamfund.manager.core.util.AppLog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teamfund.manager.R
import com.teamfund.manager.core.designsystem.AppButton
import com.teamfund.manager.core.designsystem.AppField
import com.teamfund.manager.core.designsystem.AppScreen
import com.teamfund.manager.core.designsystem.BoardLabel
import com.teamfund.manager.core.designsystem.Choices
import com.teamfund.manager.core.designsystem.FittingNumber
import com.teamfund.manager.core.designsystem.Lime
import com.teamfund.manager.core.designsystem.LoadingScreen
import com.teamfund.manager.core.designsystem.OnBoard
import com.teamfund.manager.core.designsystem.OnBoardMuted
import com.teamfund.manager.core.designsystem.PegEmpty
import com.teamfund.manager.core.designsystem.Pegs
import com.teamfund.manager.core.designsystem.numberStyle
import com.teamfund.manager.core.util.PayAccount
import com.teamfund.manager.core.util.TeamList
import com.teamfund.manager.core.util.TeamMessages
import com.teamfund.manager.feature.matches.shareText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Tells the team group who has paid: a picture, or text the user can change. */
@Composable
fun ShareListScreen(viewModel: TeamViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings = viewModel.shareSettings.collectAsStateWithLifecycle().value ?: return LoadingScreen()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    var asPicture by rememberSaveable { mutableStateOf(true) }
    var withNames by rememberSaveable { mutableStateOf(true) }
    var isSharing by rememberSaveable { mutableStateOf(false) }

    val list = state.shareList(LocalDate.now().format(DateTimeFormatter.ofPattern("d MMMM")))
    val written = TeamMessages.list(list, withNames, settings.account, settings.language)
    var message by rememberSaveable(written) { mutableStateOf(written) }

    AppScreen(
        "Share with the team",
        onBack = onBack,
        footer = {
            if (asPicture) {
                AppButton("Share picture", {
                    isSharing = true
                    scope.launch {
                        try {
                            sharePicture(context, layer.toImageBitmap().asAndroidBitmap())
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            Toast.makeText(context, "The picture could not be made. Send the list as text.", Toast.LENGTH_LONG).show()
                        } finally {
                            isSharing = false
                        }
                    }
                }, Modifier.fillMaxWidth().testTag("share_picture"), enabled = !isSharing)
            } else {
                AppButton("Share text", { shareText(context, message) }, enabled = message.isNotBlank())
            }
        }
    ) {
        Choices(listOf(true to "Picture", false to "Text"), { it == asPicture }, { asPicture = it }, label = "Send as")
        Choices(listOf(true to "Who owes what", false to "Totals only"), { it == withNames }, { withNames = it }, label = "Show")
        if (asPicture) {
            Box(Modifier.clip(MaterialTheme.shapes.small)) {
                // Recorded whole, also the part that is scrolled out of view.
                TeamPicture(list, withNames, settings.account, Modifier.drawWithContent {
                    layer.record { this@drawWithContent.drawContent() }
                    drawLayer(layer)
                })
            }
        } else {
            LanguageChoice(settings.language, viewModel::setMessageLanguage)
            AppField("Message", message, { message = it }, minLines = 6, testTag = "message")
        }
    }
}

/** Looks the same in both themes, because it leaves the app. */
@Composable
private fun TeamPicture(list: TeamList, withNames: Boolean, account: PayAccount?, modifier: Modifier) {
    val text = MaterialTheme.typography.bodyLarge
    Column(
        modifier.fillMaxWidth().background(Color(0xFF20231E)).padding(20.dp).testTag("team_picture"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(list.teamName, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = OnBoard)
            Text(list.date, style = MaterialTheme.typography.bodyMedium, color = OnBoardMuted)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1.3f)) {
                BoardLabel("In the fund")
                FittingNumber(list.fund, 40.sp, Lime)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                BoardLabel("To collect")
                FittingNumber(list.toCollect, 30.sp, OnBoard)
            }
        }
        Pegs(list.paidCount, list.playerCount)
        if (withNames) {
            if (list.owing.isNotEmpty()) Column {
                list.owing.forEach { (name, amount) ->
                    HorizontalDivider(color = PegEmpty)
                    Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, Modifier.weight(1f), style = text, color = OnBoard)
                        Text(amount, style = numberStyle(20.sp), color = OnBoard, maxLines = 1)
                    }
                }
            }
            if (list.paidUp.isNotEmpty()) Text("Paid up: ${list.paidUp.joinToString(", ")}", style = text, color = Lime)
        } else {
            Text("${list.paidCount} of ${count(list.playerCount, "player")} are paid up", style = text, color = OnBoard)
        }
        HorizontalDivider(color = PegEmpty)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (account != null) {
                    Text(account.line, style = text, color = OnBoard)
                    if (account.holder.isNotBlank()) Text(account.holder, style = text, color = OnBoard)
                }
            }
            Image(painterResource(R.drawable.ic_app_logo_foreground), contentDescription = null, modifier = Modifier.size(40.dp))
            Text("SquadTally", style = MaterialTheme.typography.bodyMedium, color = OnBoardMuted)
        }
    }
}

private suspend fun sharePicture(context: Context, bitmap: Bitmap) {
    AppLog.i("Team list: share picture")
    val file = File(context.cacheDir, "team-list.png")
    withContext(Dispatchers.IO) { file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        // Lets the share sheet show the picture before it is sent.
        clipData = android.content.ClipData.newRawUri(null, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }, "Share picture"))
}
