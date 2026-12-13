package com.techsupport.toolkit

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

@Composable internal fun UpdatePanel(updates: PlayUpdates, hindi: Boolean, controls: Boolean) {
    val state by updates.state.collectAsState()
    fun tr(en: String, hi: String) = if (hindi) hi else en
    var storeUnavailable by remember { mutableStateOf(false) }
    if (controls || state.status in setOf(UpdateStatus.Ready, UpdateStatus.Downloading, UpdateStatus.Installing)) {
        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Application updates", "ऐप अपडेट"), style = MaterialTheme.typography.titleMedium)
                if (controls) Text(tr("Installed version", "इंस्टॉल किया गया संस्करण") + " ${updates.installedName} (${updates.installedCode})")
                Text(when (state.status) {
                    UpdateStatus.Idle -> tr("Check availability with Google Play.", "Google Play पर उपलब्धता जाँचें।")
                    UpdateStatus.Checking -> tr("Checking Google Play…", "Google Play पर जाँच जारी है…")
                    UpdateStatus.Current -> tr("You have the latest available version.", "आपके पास नवीनतम उपलब्ध संस्करण है।")
                    UpdateStatus.Available -> tr("A new version is available.", "नया संस्करण उपलब्ध है।")
                    UpdateStatus.Downloading -> tr("Downloading from Google Play…", "Google Play से डाउनलोड जारी है…")
                    UpdateStatus.Ready -> tr("The update is ready to install.", "अपडेट इंस्टॉल करने के लिए तैयार है।")
                    UpdateStatus.Installing -> tr("Installing with Google Play…", "Google Play से इंस्टॉल जारी है…")
                    UpdateStatus.Unavailable -> tr("Google Play could not check for updates.", "Google Play अपडेट की जाँच नहीं कर सका।")
                    UpdateStatus.Failed -> tr("Google Play did not complete the update. Try again from Settings.", "Google Play अपडेट पूरा नहीं कर सका। सेटिंग से दोबारा प्रयास करें।")
                    UpdateStatus.Cancelled -> tr("Update cancelled.", "अपडेट रद्द किया गया।")
                })
                if (state.status == UpdateStatus.Downloading) {
                    if (state.total > 0) LinearProgressIndicator(
                        progress = { (state.downloaded.toDouble() / state.total).coerceIn(0.0, 1.0).toFloat() },
                        modifier = Modifier.fillMaxWidth()
                    ) else LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                if (state.status == UpdateStatus.Ready) Button(onClick = updates::install) {
                    Text(tr("Restart and install", "रीस्टार्ट करके इंस्टॉल करें"))
                }
                if (controls) {
                    FilledTonalButton(onClick = { updates.check(manual = true) }, enabled = state.status != UpdateStatus.Checking) {
                        Text(tr("Check for updates", "अपडेट की जाँच करें"))
                    }
                    TextButton(onClick = { storeUnavailable = !updates.openStore() }) {
                        Text(tr("Open Google Play Store", "Google Play Store खोलें"))
                    }
                    if (storeUnavailable) Text(tr("No app can open the Play Store link.", "Play Store लिंक खोलने के लिए ऐप उपलब्ध नहीं है।"))
                }
            }
        }
    }
}
@Composable internal fun UpdateOffer(updates: PlayUpdates, hindi: Boolean) {
    val state by updates.state.collectAsState()
    if (!state.offer) return
    AlertDialog(
        onDismissRequest = updates::dismiss,
        icon = { Image(painterResource(R.drawable.brand_mark), "TECH SUPPORT TOOLKIT", Modifier.size(54.dp)) },
        title = { Text(if (hindi) "नया अपडेट उपलब्ध है" else "New update available") },
        text = { Text(if (hindi)
            "TECH SUPPORT TOOLKIT का नया संस्करण उपलब्ध है। नवीनतम सुधार, बेहतर प्रदर्शन और सुरक्षा अपडेट पाने के लिए अपडेट करें।"
            else "A new version of TECH SUPPORT TOOLKIT is available. Update now for the latest improvements, enhanced performance and security fixes.") },
        confirmButton = { Button(onClick = updates::accept) { Text(if (hindi) "अभी अपडेट करें" else "Update now") } },
        dismissButton = if (state.immediate) null else ({ TextButton(onClick = updates::dismiss) { Text(if (hindi) "बाद में" else "Later") } })
    )
}
