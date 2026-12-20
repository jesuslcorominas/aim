package com.jesuslcorominas.aim.ui.scan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.jesuslcorominas.aim.ui.theme.AimColors
import com.jesuslcorominas.aim.ui.theme.AimIcons
import com.jesuslcorominas.aim.ui.theme.NumberFamily

/** Camera or gallery. */
@Composable
fun ScanSourceDialog(
    canTakePhoto: Boolean,
    onTakePhoto: () -> Unit,
    onPickImage: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Escanear boleto") },
        text = {
            Text(
                "Haz una foto del décimo o de la papeleta, de frente y con buena luz. " +
                    "La lectura se hace en tu móvil: la foto no sale de él.",
            )
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                if (canTakePhoto) TextButton(onClick = onTakePhoto) { Text("HACER FOTO", fontWeight = FontWeight.Bold) }
                TextButton(onClick = onPickImage) { Text("ELEGIR DE LA GALERÍA", fontWeight = FontWeight.Bold) }
                TextButton(onClick = onDismiss) { Text("CANCELAR") }
            }
        },
    )
}

@Composable
fun ScanningDialog() {
    Dialog(onDismissRequest = {}) {
        androidx.compose.material3.Surface(shape = RoundedCornerShape(8.dp)) {
            Row(
                Modifier.padding(24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                CircularProgressIndicator(color = AimColors.Blue)
                Text("Leyendo el boleto…")
            }
        }
    }
}

@Composable
fun MessageDialog(
    message: String,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("ENTENDIDO", fontWeight = FontWeight.Bold) } },
    )
}

/**
 * The numbers read from the photo, editable. The rows live in this composable (like the form fields)
 * and go to the view model only on confirm; a new scan ([ScanReview.id]) starts from the read rows.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanReviewSheet(
    review: ScanReview,
    onConfirm: (List<ScanRow>) -> Unit,
    onDismiss: () -> Unit,
) {
    val rows = remember(review.id) { mutableStateListOf<ScanRow>().apply { addAll(review.rows) } }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AimColors.Surface,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Revisa el boleto · ${review.title}",
                fontFamily = NumberFamily,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = AimColors.BlueDark,
            )
            review.notes.forEach { Text(it, fontSize = 14.sp, color = AimColors.TextMuted) }
            rows.forEachIndexed { index, row ->
                ScanRowFields(
                    row = row,
                    error = review.errors[index],
                    onChange = { rows[index] = it },
                    onRemove = { rows.removeAt(index) },
                )
            }
            TextButton(onClick = { rows += ScanRow("", "20") }) {
                Icon(AimIcons.Add, contentDescription = null)
                Text(" AÑADIR OTRO NÚMERO", fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text("CANCELAR", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { onConfirm(rows.toList()) },
                    enabled = rows.isNotEmpty(),
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = AimColors.Orange,
                            contentColor = AimColors.OnOrange,
                        ),
                ) {
                    Text(if (rows.size == 1) "AÑADIR" else "AÑADIR ${rows.size}", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ScanRowFields(
    row: ScanRow,
    error: String?,
    onChange: (ScanRow) -> Unit,
    onRemove: () -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = row.number,
                onValueChange = { onChange(row.copy(number = it.filter(Char::isDigit).take(5))) },
                label = { Text("Número") },
                singleLine = true,
                isError = error != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                textStyle =
                    TextStyle(
                        fontFamily = NumberFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 3.sp,
                        color = AimColors.Blue,
                    ),
                modifier = Modifier.weight(1.3f),
            )
            OutlinedTextField(
                value = row.amount,
                onValueChange = { onChange(row.copy(amount = it)) },
                label = { Text("Juegas") },
                suffix = { Text("€") },
                singleLine = true,
                isError = error != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onRemove) {
                Icon(AimIcons.Delete, contentDescription = "Quitar ${row.number}", tint = AimColors.Danger)
            }
        }
        error?.let { Text(it, color = AimColors.Danger, fontSize = 13.sp) }
    }
}
