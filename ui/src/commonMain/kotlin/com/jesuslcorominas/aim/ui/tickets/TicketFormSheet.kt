package com.jesuslcorominas.aim.ui.tickets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jesuslcorominas.aim.core.util.TicketNotes
import com.jesuslcorominas.aim.ui.theme.AimColors
import com.jesuslcorominas.aim.ui.theme.NumberFamily

private val PRESETS = listOf("5" to "5 €", "10" to "10 €", "20" to "20 € · décimo", "200" to "200 € · billete")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TicketFormSheet(
    form: TicketForm,
    played: Map<String, Long>,
    onChange: (number: String, amount: String, notes: String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    // The fields keep their text here: sending every keystroke through the view model's flow and back
    // arrives a frame late and makes the cursor jump on iOS.
    var number by remember { mutableStateOf(form.number) }
    var amount by remember { mutableStateOf(form.amount) }
    var notes by remember { mutableStateOf(form.notes) }

    fun update(
        newNumber: String,
        newAmount: String,
        newNotes: String = notes,
    ) {
        number = newNumber.filter(Char::isDigit).take(5)
        amount = newAmount
        notes = newNotes.take(TicketNotes.MAX_LENGTH)
        onChange(number, amount, notes)
    }
    // Opened to type a number: the keyboard comes up on the number straight away.
    val numberFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (form.originalNumber == null) numberFocus.requestFocus() }
    val hint =
        if (form.originalNumber == null) {
            DuplicateHint.forAdd(number, amount, played)
        } else {
            DuplicateHint.forEdit(form.originalNumber, number, played)
        }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = androidx.compose.ui.graphics.Color.White,
    ) {
        Column(
            Modifier
                // With the notes the sheet may not fit above the keyboard: it scrolls.
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                if (form.originalNumber == null) "Añadir número" else "Editar ${form.originalNumber}",
                fontFamily = NumberFamily,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = AimColors.BlueDark,
            )
            OutlinedTextField(
                value = number,
                onValueChange = { update(it, amount) },
                label = { Text("Número") },
                supportingText = { Text("5 cifras, de 00000 a 99999") },
                isError = hint != null && form.originalNumber != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, autoCorrectEnabled = false),
                textStyle =
                    TextStyle(
                        fontFamily = NumberFamily,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 8.sp,
                        textAlign = TextAlign.Center,
                        color = AimColors.Blue,
                    ),
                modifier = Modifier.fillMaxWidth().focusRequester(numberFocus),
            )
            OutlinedTextField(
                value = amount,
                onValueChange = { update(number, it) },
                label = { Text("¿Cuánto juegas?") },
                suffix = { Text("€") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            hint?.let { HintText(it, warning = true) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PRESETS.forEach { (value, label) ->
                    FilterChip(
                        selected = amount == value,
                        onClick = { update(number, value) },
                        label = { Text(label) },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AimColors.Blue,
                                selectedLabelColor = Color.White,
                            ),
                    )
                }
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { update(number, amount, it) },
                label = { Text("Notas") },
                placeholder = { Text("Con quién lo compartes, dónde lo compraste…") },
                supportingText = {
                    Text(
                        "${notes.length}/${TicketNotes.MAX_LENGTH}",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End,
                    )
                },
                minLines = 2,
                maxLines = 5,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            form.error?.let { Text(it, color = AimColors.Danger, fontSize = 14.sp) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text("CANCELAR", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onSave,
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = AimColors.Orange,
                            contentColor = AimColors.OnOrange,
                        ),
                ) {
                    Text("GUARDAR", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * A hint that does not stop the user. As a [warning] (the number is already there) it is orange so it is not
 * read as one more piece of help; otherwise it is the light blue panel.
 */
@Composable
fun HintText(
    text: String,
    warning: Boolean = false,
) {
    Text(
        text,
        fontSize = 14.sp,
        color = if (warning) AimColors.OnOrange else AimColors.BlueDark,
        modifier =
            Modifier
                .fillMaxWidth()
                .background(if (warning) AimColors.WarningPanel else AimColors.Panel, RoundedCornerShape(8.dp))
                .border(1.dp, if (warning) AimColors.Orange else AimColors.Border, RoundedCornerShape(8.dp))
                .padding(12.dp),
    )
}

@Composable
fun DeleteTicketDialog(
    number: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("¿Eliminar el $number?") },
        text = { Text("Dejará de comprobarse y no recibirás avisos de este número.") },
        confirmButton = {
            Button(onClick = onConfirm, colors = ButtonDefaults.buttonColors(containerColor = AimColors.Danger)) {
                Text("Eliminar")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
fun RemovePhotoDialog(
    number: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(TicketsUiMapper.removePhotoTitle(number)) },
        text = { Text("El número y sus notas se quedan. La foto se borra del móvil.") },
        confirmButton = {
            Button(onClick = onConfirm, colors = ButtonDefaults.buttonColors(containerColor = AimColors.Danger)) {
                Text("Quitar")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
