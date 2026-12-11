package com.kidovid.offlinevideoplayer.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.data.manager.ParentPin

private const val FILLED_DOT = "●"
private const val EMPTY_DOT = "○"

/** Lets a parent choose a [ParentPin.LENGTH]-digit PIN with the same number pad as the gate. */
@Composable
fun ParentPinDialog(onDismiss: () -> Unit, onPinChosen: (String) -> Unit) {
    var input by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.width(320.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    stringResource(R.string.pin_dialog_title),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    FILLED_DOT.repeat(input.length) + EMPTY_DOT.repeat(ParentPin.LENGTH - input.length),
                    fontSize = 32.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(16.dp))
                NumberPadView(
                    onNumberClick = { if (input.length < ParentPin.LENGTH) input += it },
                    onClearClick = { input = "" },
                    onOkClick = { if (ParentPin.isValid(input)) onPinChosen(input) },
                    buttonSize = 64.dp,
                    fontSize = 22.sp
                )
            }
        }
    }
}
