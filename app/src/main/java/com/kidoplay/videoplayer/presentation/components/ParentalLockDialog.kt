package com.kidoplay.videoplayer.presentation.components
import com.kidoplay.videoplayer.R
import com.kidoplay.videoplayer.data.local.*
import com.kidoplay.videoplayer.data.manager.*
import com.kidoplay.videoplayer.data.scanner.*
import com.kidoplay.videoplayer.domain.model.*
import com.kidoplay.videoplayer.presentation.main.*
import com.kidoplay.videoplayer.presentation.player.*
import com.kidoplay.videoplayer.presentation.settings.*
import com.kidoplay.videoplayer.presentation.components.*

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.documentfile.provider.DocumentFile
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.res.stringResource

    @Composable
    fun ParentalLockDialog(onDismiss: () -> Unit, onUnlocked: () -> Unit) {
        val configuration = LocalConfiguration.current
        val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        var num1 by remember { mutableStateOf((3..8).random()) }
        var num2 by remember { mutableStateOf((4..9).random()) }
        var result by remember { mutableStateOf(num1 + num2) }
        var input by remember { mutableStateOf("") }

        fun refreshProblem() {
            num1 = (3..8).random()
            num2 = (4..9).random()
            result = num1 + num2
            input = ""
        }

        val buttonSize = if (isLandscape) 48.dp else 68.dp
        val fontSize = if (isLandscape) 18.sp else 24.sp

        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .width(if (isLandscape) 500.dp else 320.dp)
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
                                    stringResource(R.string.math_problem, num1, num2),
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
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
                                        if (input == result.toString()) onUnlocked()
                                        else refreshProblem()
                                    },
                                    buttonSize = buttonSize,
                                    fontSize = fontSize
                                )
                            }
                        }
                    } else {
                        Spacer(Modifier.height(24.dp))
                        Text(
                            stringResource(R.string.math_problem, num1, num2),
                            fontSize = 44.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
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
                                if (input == result.toString()) onUnlocked()
                                else refreshProblem()
                            },
                            buttonSize = buttonSize,
                            fontSize = fontSize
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
        fontSize: TextUnit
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
                            contentPadding = PaddingValues(0.dp)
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

