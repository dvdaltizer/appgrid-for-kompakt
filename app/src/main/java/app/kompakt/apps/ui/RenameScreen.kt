package app.kompakt.apps.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import app.kompakt.apps.R
import app.kompakt.apps.model.AppItem
import app.kompakt.apps.model.Settings
import com.mudita.mmd.components.text.TextMMD

/**
 * Rename, from holding an app: its name in a box, ready to type in with the whole name selected, and Save in black,
 * the screen's one commit. An app that has a name of the user's own also gets a button to take its own name back.
 * The keyboard's Done saves too; an empty box gives the app its own name.
 */
@Composable
fun RenameScreen(app: AppItem, onSave: (String) -> Unit, onBack: () -> Unit, autoFocus: Boolean = true) {
    var text by rememberSaveable(app.key, stateSaver = TextFieldValue.Saver) {
        mutableStateOfName(app.label)
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(app.key) { if (autoFocus) focus.requestFocus() }
    val label = stringResource(R.string.rename)
    Column(Modifier.fillMaxSize()) {
        Header(label, onBack = onBack)
        Column(Modifier.padding(start = Space.Margin, end = Space.Margin, top = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.fillMaxWidth().height(56.dp).border(2.25.dp, Color.Black, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart) {
                BasicTextField(text, { if (it.text.length <= Settings.MAX_NAME) text = it }, singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(fontSize = Type.Label, color = Color.Black),
                    cursorBrush = SolidColor(Color.Black),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSave(text.text) }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = label })
            }
            if (app.label != app.original) {
                TextMMD(stringResource(R.string.own_name_is, app.original), style = MaterialTheme.typography.bodyLarge, fontSize = Type.Small,
                    color = Color.Black)
            }
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                BigButton(stringResource(R.string.save), filled = true) { onSave(text.text) }
                if (app.label != app.original) BigButton(stringResource(R.string.own_name)) { onSave(app.original) }
            }
        }
    }
}

private fun mutableStateOfName(name: String) =
    androidx.compose.runtime.mutableStateOf(TextFieldValue(name, selection = TextRange(0, name.length)))
