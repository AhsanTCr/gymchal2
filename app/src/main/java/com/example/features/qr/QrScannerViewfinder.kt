package com.example.features.qr

import android.view.ViewGroup
import androidx.camera.core.CameraSelector
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ui.components.InfoHintButton
import com.example.ui.theme.LocalGymSemanticColors
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode

@Composable
fun QrScannerViewfinder(
    hasCameraPermission: Boolean,
    isConfirmed: Boolean,
    isProcessingScan: Boolean,
    isPausedForError: Boolean,
    isQrEnabled: Boolean,
    onRequestCameraPermission: () -> Unit,
    onQrCodeDetected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalGymSemanticColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var cameraReady by remember { mutableStateOf(false) }
    var torchEnabled by remember { mutableStateOf(false) }
    var lastScannedValue by remember { mutableStateOf("") }
    var lastScannedAtMs by remember { mutableLongStateOf(0L) }

    val latestConfirmed by rememberUpdatedState(isConfirmed)
    val latestProcessing by rememberUpdatedState(isProcessingScan)
    val latestPausedForError by rememberUpdatedState(isPausedForError)
    val latestQrEnabled by rememberUpdatedState(isQrEnabled)
    val latestOnQrDetected by rememberUpdatedState(onQrCodeDetected)

    val previewView = remember(context) {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    val cameraController = remember(context) {
        LifecycleCameraController(context).apply {
            cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
        }
    }

    if (hasCameraPermission && !isConfirmed && isQrEnabled) {
        DisposableEffect(lifecycleOwner, cameraController, previewView) {
            val mainExecutor = ContextCompat.getMainExecutor(context)
            val scannerOptions = BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()
            val barcodeScanner = runCatching {
                BarcodeScanning.getClient(scannerOptions)
            }.getOrNull()

            runCatching {
                if (barcodeScanner != null) {
                    val analyzer = MlKitAnalyzer(
                        listOf(barcodeScanner),
                        CameraController.COORDINATE_SYSTEM_VIEW_REFERENCED,
                        mainExecutor
                    ) { result ->
                        if (latestConfirmed || latestProcessing || latestPausedForError || !latestQrEnabled) {
                            return@MlKitAnalyzer
                        }
                        val barcodes = result?.getValue(barcodeScanner).orEmpty()
                        val rawValue = barcodes.firstNotNullOfOrNull { it.rawValue?.trim()?.takeIf { v -> v.isNotBlank() } }
                            ?: return@MlKitAnalyzer
                        val nowMs = System.currentTimeMillis()
                        if (rawValue == lastScannedValue && (nowMs - lastScannedAtMs) < 2500L) {
                            return@MlKitAnalyzer
                        }
                        lastScannedValue = rawValue
                        lastScannedAtMs = nowMs
                        latestOnQrDetected(rawValue)
                    }
                    cameraController.setImageAnalysisAnalyzer(mainExecutor, analyzer)
                }
                cameraController.bindToLifecycle(lifecycleOwner)
                previewView.controller = cameraController
                cameraController.initializationFuture.addListener(
                    {
                        cameraReady = true
                        runCatching { cameraController.enableTorch(torchEnabled) }
                    },
                    mainExecutor
                )
            }.onFailure {
                cameraReady = false
            }

            onDispose {
                cameraReady = false
                runCatching { cameraController.enableTorch(false) }
                runCatching { cameraController.clearImageAnalysisAnalyzer() }
                runCatching { cameraController.unbind() }
                runCatching { previewView.controller = null }
                runCatching { barcodeScanner?.close() }
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "qr_laser_beam")
    val beamProgress by infiniteTransition.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "beam_y"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(320.dp)
            .testTag("qr_scanner_viewfinder"),
        shape = MaterialTheme.shapes.extraLarge,
        color = Color(0xFF0A0E17),
        border = BorderStroke(
            1.5.dp,
            if (isConfirmed) semantic.activeGreen else MaterialTheme.colorScheme.outline
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            when {
                isConfirmed -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(semantic.activeGreen.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Checked in today",
                                tint = semantic.activeGreen,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                        Text(
                            text = "Checked In Today",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Your visit for today is verified.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF94A3B8),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                !isQrEnabled -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = stringResource(R.string.cd_qr_scanner),
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "Scanner Paused",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                hasCameraPermission -> {
                    AndroidView(
                        factory = { previewView },
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Color(0xFF0A0E17).copy(alpha = if (cameraReady) 0.28f else 0.92f)
                            )
                    )

                    val bracketColor = semantic.accentVolt
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp)
                    ) {
                        val corner = 30.dp.toPx()
                        val stroke = 4.dp.toPx()
                        drawLine(bracketColor, Offset(0f, 0f), Offset(corner, 0f), stroke, StrokeCap.Round)
                        drawLine(bracketColor, Offset(0f, 0f), Offset(0f, corner), stroke, StrokeCap.Round)
                        drawLine(bracketColor, Offset(size.width - corner, 0f), Offset(size.width, 0f), stroke, StrokeCap.Round)
                        drawLine(bracketColor, Offset(size.width, 0f), Offset(size.width, corner), stroke, StrokeCap.Round)
                        drawLine(bracketColor, Offset(0f, size.height), Offset(corner, size.height), stroke, StrokeCap.Round)
                        drawLine(bracketColor, Offset(0f, size.height - corner), Offset(0f, size.height), stroke, StrokeCap.Round)
                        drawLine(bracketColor, Offset(size.width - corner, size.height), Offset(size.width, size.height), stroke, StrokeCap.Round)
                        drawLine(bracketColor, Offset(size.width, size.height - corner), Offset(size.width, size.height), stroke, StrokeCap.Round)

                        if (!isPausedForError && !isProcessingScan) {
                            val y = size.height * beamProgress
                            drawLine(
                                brush = Brush.horizontalGradient(
                                    listOf(Color.Transparent, bracketColor, Color.Transparent)
                                ),
                                start = Offset(10f, y),
                                end = Offset(size.width - 10f, y),
                                strokeWidth = 3.dp.toPx()
                            )
                        }
                    }

                    // Flashlight toggle in top-right corner
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF0A0E17).copy(alpha = 0.65f)
                        ) {
                            IconButton(
                                onClick = {
                                    val next = !torchEnabled
                                    torchEnabled = next
                                    runCatching { cameraController.enableTorch(next) }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("qr_torch_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                                    contentDescription = if (torchEnabled) "Turn off flashlight" else "Turn on flashlight",
                                    tint = if (torchEnabled) semantic.accentVolt else Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    if (isProcessingScan) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(34.dp),
                            color = semantic.accentVolt,
                            strokeWidth = 3.dp
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp, start = 16.dp, end = 16.dp),
                        shape = CircleShape,
                        color = Color(0xFF0A0E17).copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = stringResource(R.string.cd_qr_scanner),
                                tint = semantic.accentVolt,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = when {
                                    isProcessingScan -> "Verifying entrance QR..."
                                    isPausedForError -> "Tap Scan Again below"
                                    else -> "Point camera at entrance QR"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = "Camera permission needed",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Camera Access",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            InfoHintButton(
                                title = "Camera Permission",
                                details = "Camera access lets GymSlot scan the physical QR code posted at the gym entrance. No photos or video are stored.",
                                tint = Color(0xFF94A3B8)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onRequestCameraPermission,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("qr_grant_camera_button")
                        ) {
                            Text("Allow Camera")
                        }
                    }
                }
            }
        }
    }
}
