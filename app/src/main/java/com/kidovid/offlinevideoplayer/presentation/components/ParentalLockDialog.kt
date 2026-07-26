package com.kidovid.offlinevideoplayer.presentation.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.ui.theme.KidsFriendlyVideoPlayerTheme

@Composable
fun ParentalLockDialog(onDismiss: () -> Unit, onUnlocked: () -> Unit, isVerifiedAdult: Boolean = false) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isTablet = configuration.smallestScreenWidthDp >= 600

    LaunchedEffect(isVerifiedAdult) {
        if (isVerifiedAdult) {
            onUnlocked()
        }
    }
    
    if (isVerifiedAdult) return

    var num1 by remember { mutableIntStateOf((10..25).random()) }
    var num2 by remember { mutableIntStateOf((10..25).random()) }
    var result by remember { mutableIntStateOf(num1 + num2) }
    var input by remember { mutableStateOf("") }
    var wrongAttempts by remember { mutableIntStateOf(0) }
    var lockoutSecondsRemaining by remember { mutableIntStateOf(0) }

    fun refreshProblem() {
        num1 = (10..25).random()
        num2 = (10..25).random()
        result = num1 + num2
        input = ""
    }

    // Escalating lockout after repeated wrong guesses, so a curious kid can't just
    // brute-force a two-number addition problem by tapping through guesses quickly.
    LaunchedEffect(lockoutSecondsRemaining) {
        if (lockoutSecondsRemaining > 0) {
            delay(1000)
            lockoutSecondsRemaining -= 1
        }
    }

    val isLockedOut = lockoutSecondsRemaining > 0

    val buttonSize = when {
        isTablet && isLandscape -> 80.dp
        isTablet -> 96.dp
        isLandscape -> 56.dp
        else -> 72.dp
    }

    val fontSize = when {
        isTablet -> 32.sp
        isLandscape -> 20.sp
        else -> 26.sp
    }

    val dialogWidth = when {
        isTablet && isLandscape -> 700.dp
        isTablet -> 500.dp
        isLandscape -> 500.dp
        else -> 320.dp
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .width(dialogWidth)
                .padding(16.dp)
                .wrapContentHeight()
        ) {
            Column(
                modifier = Modifier
                    .padding(if (isLandscape) 12.dp else 20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    stringResource(R.string.parental_gate_title),
                    fontSize = if (isLandscape) 20.sp else 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.parental_gate_subtitle),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    fontSize = 14.sp
                )

                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                if (isLockedOut) stringResource(R.string.parental_gate_locked_out, lockoutSecondsRemaining)
                                else stringResource(R.string.math_problem, num1, num2),
                                fontSize = if (isLockedOut) 16.sp else 32.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isLockedOut) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .width(80.dp)
                                    .height(40.dp)
                                    .background(
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                                        RoundedCornerShape(8.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (input.isNotEmpty()) {
                                    Text(
                                        input,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.padding(start = 16.dp)) {
                            NumberPadView(
                                onNumberClick = { if (input.length < 3) input += it },
                                onClearClick = { input = "" },
                                onOkClick = {
                                    if (input == result.toString()) {
                                        onUnlocked()
                                    } else {
                                        wrongAttempts += 1
                                        if (wrongAttempts >= 3) {
                                            lockoutSecondsRemaining = (15 shl (wrongAttempts - 3)).coerceAtMost(120)
                                        }
                                        refreshProblem()
                                    }
                                },
                                buttonSize = buttonSize,
                                fontSize = fontSize,
                                enabled = !isLockedOut
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.height(24.dp))
                    Text(
                        if (isLockedOut) stringResource(R.string.parental_gate_locked_out, lockoutSecondsRemaining)
                        else stringResource(R.string.math_problem, num1, num2),
                        fontSize = if (isLockedOut) 18.sp else 44.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isLockedOut) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .width(120.dp)
                            .height(56.dp)
                            .background(
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                                RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (input.isNotEmpty()) {
                            Text(
                                input,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 36.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.height(24.dp))

                    NumberPadView(
                        onNumberClick = { if (input.length < 3) input += it },
                        onClearClick = { input = "" },
                        onOkClick = {
                            if (input == result.toString()) {
                                onUnlocked()
                            } else {
                                wrongAttempts += 1
                                if (wrongAttempts >= 3) {
                                    lockoutSecondsRemaining = (15 shl (wrongAttempts - 3)).coerceAtMost(120)
                                }
                                refreshProblem()
                            }
                        },
                        buttonSize = buttonSize,
                        fontSize = fontSize,
                        enabled = !isLockedOut
                    )
                }
            }
        }
    }
}

@Composable
fun NumberPadView(
    onNumberClick: (String) -> Unit,
    onClearClick: () -> Unit,
    onOkClick: () -> Unit,
    buttonSize: Dp,
    fontSize: TextUnit,
    enabled: Boolean = true
) {
    val labelOk = stringResource(R.string.button_ok)
    val labelClear = stringResource(R.string.button_cancel_short)
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf(labelClear, "0", labelOk)
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { item ->
                    Button(
                        onClick = {
                            when (item) {
                                labelClear -> onClearClick()
                                labelOk -> onOkClick()
                                else -> onNumberClick(item)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = when (item) {
                                labelOk -> MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                labelClear -> MaterialTheme.colorScheme.error.copy(alpha = 0.2f)
                                else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
                            }
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(buttonSize),
                        contentPadding = PaddingValues(0.dp),
                        enabled = enabled
                    ) {
                        Text(
                            text = item,
                            fontSize = if (item == labelOk) (fontSize.value * 0.7f).sp else fontSize,
                            fontWeight = FontWeight.Bold,
                            color = when (item) {
                                labelOk -> MaterialTheme.colorScheme.primary
                                labelClear -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "NumberPad - Phone")
@Composable
fun NumberPadPhonePreview() {
    KidsFriendlyVideoPlayerTheme {
        NumberPadView(
            onNumberClick = {},
            onClearClick = {},
            onOkClick = {},
            buttonSize = 72.dp,
            fontSize = 26.sp
        )
    }
}

@Preview(showBackground = true, name = "Parental Lock - Tablet", widthDp = 1280, heightDp = 800)
@Composable
fun ParentalLockTabletPreview() {
    KidsFriendlyVideoPlayerTheme {
        ParentalLockDialog(onDismiss = {}, onUnlocked = {})
    }
}
