package app.tubehaus.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

// Perfect Tube: "Vidro fosco" in the messages that ask (Sign out, Update, Delete…) and the small menus that drop
// down (sort, region, profile, language). The app's pages call these, not material3's own (same names, this
// package's come first): with the glass on, the page shows blurred through them; without, they are as before.

/** a message that asks, over the page in frosted glass (with the glass on) */
@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
) {
    val haze = LocalHaze.current ?: LocalPlayerHaze.current
    androidx.compose.material3.AlertDialog(
        onDismissRequest, confirmButton,
        if (haze == null) modifier
        else modifier.clip(AlertDialogDefaults.shape).glass(MaterialTheme.colorScheme.surfaceContainerHigh, alpha = 0.74f, blur = GLASS_BLUR * 1.4f, haze = haze),
        dismissButton, icon, title, text,
        containerColor = if (haze == null) AlertDialogDefaults.containerColor else Color.Transparent,
        tonalElevation = if (haze == null) AlertDialogDefaults.TonalElevation else 0.dp,
        properties = properties,
    )
}

/** a small menu that drops down beside its button, in frosted glass (with the glass on) with a thin light rim */
@Composable
fun DropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val haze = LocalHaze.current ?: LocalPlayerHaze.current
    val c = MaterialTheme.colorScheme
    val rim = if (c.background.luminance() < 0.5f) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)
    androidx.compose.material3.DropdownMenu(
        expanded, onDismissRequest,
        if (haze == null) modifier else Modifier.glass(c.surfaceContainer, alpha = 0.7f, haze = haze).then(modifier),
        offset,
        containerColor = if (haze == null) MenuDefaults.containerColor else Color.Transparent,
        tonalElevation = if (haze == null) MenuDefaults.TonalElevation else 0.dp,
        shadowElevation = if (haze == null) MenuDefaults.ShadowElevation else 0.dp,
        border = if (haze == null) null else BorderStroke(1.dp, rim),
        content = content,
    )
}
