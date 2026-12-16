package com.example.features.chat

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ui.theme.LocalGymSemanticColors
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

private const val MAX_STORY_MS = 15_000L

@Composable
fun CameraStoryRecorderDialog(
    isUploading: Boolean,
    errorMessage: String?,
    onUploadClip: (videoFile: File, durationSeconds: Int, caption: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val semantic = LocalGymSemanticColors.current
    val haptic = LocalHapticFeedback.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var micEnabled by remember { mutableStateOf(hasAudioPermission) }
    var useFrontCamera by remember { mutableStateOf(false) }

    var isRecording by remember { mutableStateOf(false) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var recordedDurationSec by remember { mutableIntStateOf(1) }
    var recordedFile by remember { mutableStateOf<File?>(null) }
    var caption by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var pendingOutputFile by remember { mutableStateOf<File?>(null) }
    var isFinalizing by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCameraPermission = grants[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        hasAudioPermission = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        micEnabled = hasAudioPermission
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            )
        }
    }

    val latestIsUploading by rememberUpdatedState(isUploading)

    DisposableEffect(Unit) {
        onDispose {
            runCatching { activeRecording?.stop() }
            pendingOutputFile?.delete()
            if (!latestIsUploading) {
                recordedFile?.delete()
            }
        }
    }

    // Strict 15-second auto-stop timer
    LaunchedEffect(isRecording) {
        if (!isRecording) return@LaunchedEffect
        val startedAt = System.currentTimeMillis()
        while (isRecording) {
            val now = System.currentTimeMillis()
            val nextElapsed = (now - startedAt).coerceIn(0L, MAX_STORY_MS)
            elapsedMs = nextElapsed
            if (nextElapsed >= MAX_STORY_MS) {
                activeRecording?.stop()
                isFinalizing = true
                isRecording = false
                break
            }
            delay(50L)
        }
    }

    val startRecording = {
        val capture = videoCapture
        if (capture != null && !isRecording && !isFinalizing) {
            localError = null
            recordedFile?.delete()
            recordedFile = null
            val outFile = File(
                context.cacheDir,
                "story_rec_${System.currentTimeMillis()}.mp4"
            )
            pendingOutputFile = outFile
            val outputOptions = FileOutputOptions.Builder(outFile).build()
            val pendingRec = capture.output.prepareRecording(context, outputOptions).let { rec ->
                if (micEnabled && hasAudioPermission) {
                    rec.withAudioEnabled()
                } else {
                    rec
                }
            }
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            elapsedMs = 0L
            isRecording = true
            activeRecording = pendingRec.start(ContextCompat.getMainExecutor(context)) { event ->
                when (event) {
                    is VideoRecordEvent.Finalize -> {
                        isRecording = false
                        isFinalizing = false
                        activeRecording = null
                        if (!event.hasError()) {
                            val secs = ((elapsedMs + 500L) / 1000L).toInt().coerceIn(1, 15)
                            recordedDurationSec = secs
                            recordedFile = outFile
                        } else {
                            outFile.delete()
                            localError = "Could not save camera recording. Try again."
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    val stopRecording = {
        if (isRecording) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            isFinalizing = true
            isRecording = false
            activeRecording?.stop()
        }
    }

    Dialog(
        onDismissRequest = {
            if (!isUploading && !isRecording) onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !isUploading,
            dismissOnClickOutside = false
        )
    ) {
        BackHandler(enabled = !isUploading) {
            if (isRecording) {
                stopRecording()
            } else {
                onDismiss()
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF090C12))
                .testTag("camera_story_recorder_dialog")
        ) {
            val previewClip = recordedFile
            if (previewClip != null) {
                // Instant looping camera clip preview
                LoopingLocalMp4Texture(
                    videoFile = previewClip,
                    muted = false,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (hasCameraPermission) {
                CameraXStoryPreview(
                    useFrontCamera = useFrontCamera,
                    onVideoCaptureReady = { videoCapture = it },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = semantic.infoCyan,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "Camera Access Required",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Club stories are camera-only (max 15s). Grant camera permission to record.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = {
                            permissionLauncher.launch(
                                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                            )
                        },
                        modifier = Modifier.testTag("story_grant_camera_permission")
                    ) {
                        Text("Allow Camera")
                    }
                }
            }

            // Top bar overlay
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f)
                ) {
                    IconButton(
                        onClick = {
                            if (!isUploading) {
                                if (isRecording) stopRecording()
                                onDismiss()
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("story_recorder_close")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_story_close),
                            tint = Color.White
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                ) {
                    val remainingSecs = ((MAX_STORY_MS - elapsedMs + 999L) / 1000L).toInt().coerceIn(0, 15)
                    Text(
                        text = when {
                            isRecording -> String.format(Locale.US, "REC • 00:%02d", remainingSecs)
                            previewClip != null -> "CAMERA CLIP • ${recordedDurationSec}s"
                            else -> stringResource(R.string.stories_camera_only_hint)
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isRecording) semantic.alertCoral else Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                if (previewClip == null && hasCameraPermission) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.55f)
                        ) {
                            IconButton(
                                onClick = {
                                    if (!isRecording) {
                                        if (hasAudioPermission) {
                                            micEnabled = !micEnabled
                                        } else {
                                            permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("story_recorder_mic_toggle")
                            ) {
                                Icon(
                                    imageVector = if (micEnabled && hasAudioPermission) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                                    contentDescription = stringResource(R.string.cd_story_toggle_mic),
                                    tint = if (micEnabled && hasAudioPermission) Color.White else semantic.warningAmber
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.55f)
                        ) {
                            IconButton(
                                onClick = { if (!isRecording) useFrontCamera = !useFrontCamera },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("story_recorder_flip_camera")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Cameraswitch,
                                    contentDescription = stringResource(R.string.cd_story_flip_camera),
                                    tint = Color.White
                                )
                            }
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.width(48.dp))
                }
            }

            // Bottom capture or post controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color.Black.copy(alpha = if (previewClip != null) 0.72f else 0.45f))
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val activeErr = localError ?: errorMessage
                if (!activeErr.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.alertCoralContainer
                    ) {
                        Text(
                            text = activeErr,
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.alertCoral,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                if (previewClip != null) {
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { if (it.length <= 140) caption = it },
                        placeholder = { Text(stringResource(R.string.stories_caption_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = Color.White.copy(alpha = 0.1f),
                            unfocusedContainerColor = Color.White.copy(alpha = 0.08f),
                            focusedBorderColor = semantic.infoCyan,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("story_caption_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (!isUploading) {
                                    previewClip.delete()
                                    recordedFile = null
                                    elapsedMs = 0L
                                }
                            },
                            enabled = !isUploading,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("story_retake_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.stories_retake_cta), color = Color.White)
                        }

                        Button(
                            onClick = {
                                onUploadClip(previewClip, recordedDurationSec, caption)
                            },
                            enabled = !isUploading,
                            modifier = Modifier
                                .weight(1.4f)
                                .height(48.dp)
                                .testTag("story_post_button")
                        ) {
                            if (isUploading) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (isUploading) "Uploading..." else stringResource(R.string.stories_post_cta)
                            )
                        }
                    }
                } else if (hasCameraPermission) {
                    val progressTarget = (elapsedMs.toFloat() / MAX_STORY_MS.toFloat()).coerceIn(0f, 1f)
                    val animatedRing by animateFloatAsState(
                        targetValue = progressTarget,
                        animationSpec = tween(durationMillis = 80),
                        label = "story_shutter_progress"
                    )
                    val ringAccent = semantic.alertCoral
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .testTag("story_shutter_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.28f),
                                style = Stroke(width = 5.dp.toPx())
                            )
                            if (isRecording) {
                                drawArc(
                                    color = ringAccent,
                                    startAngle = -90f,
                                    sweepAngle = 360f * animatedRing,
                                    useCenter = false,
                                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (isRecording) ringAccent else Color.White,
                            modifier = Modifier.size(62.dp),
                            onClick = {
                                if (isRecording) stopRecording() else startRecording()
                            }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isFinalizing) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(24.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                                        contentDescription = stringResource(R.string.cd_story_record),
                                        tint = if (isRecording) Color.White else ringAccent,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = if (isRecording) "Tap to finish early • Stops automatically at 15s"
                        else "Hold or tap shutter to record up to 15 seconds",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun CameraXStoryPreview(
    useFrontCamera: Boolean,
    onVideoCaptureReady: (VideoCapture<Recorder>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    LaunchedEffect(useFrontCamera) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener(
            {
                runCatching {
                    val provider = providerFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val qualitySelector = QualitySelector.fromOrderedList(
                        listOf(Quality.SD, Quality.LOWEST),
                        FallbackStrategy.lowerQualityOrHigherThan(Quality.LOWEST)
                    )
                    val recorder = Recorder.Builder()
                        .setQualitySelector(qualitySelector)
                        .setTargetVideoEncodingBitRate(650_000)
                        .build()
                    val videoCapture = VideoCapture.withOutput(recorder)
                    val selector = if (useFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    provider.unbindAll()
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        selector,
                        preview,
                        videoCapture
                    )
                    onVideoCaptureReady(videoCapture)
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}

@Composable
internal fun LoopingLocalMp4Texture(
    videoFile: File,
    muted: Boolean,
    modifier: Modifier = Modifier,
    onProgressFraction: (Float) -> Unit = {}
) {
    val playerHolder = remember(videoFile.absolutePath) { mutableStateOf<MediaPlayer?>(null) }

    LaunchedEffect(muted, playerHolder.value) {
        val vol = if (muted) 0f else 1f
        runCatching { playerHolder.value?.setVolume(vol, vol) }
    }

    LaunchedEffect(playerHolder.value) {
        while (true) {
            val mp = playerHolder.value
            if (mp != null) {
                runCatching {
                    if (mp.isPlaying && mp.duration > 0) {
                        onProgressFraction((mp.currentPosition.toFloat() / mp.duration.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
            delay(60L)
        }
    }

    DisposableEffect(videoFile.absolutePath) {
        onDispose {
            runCatching {
                playerHolder.value?.stop()
                playerHolder.value?.release()
            }
            playerHolder.value = null
        }
    }

    AndroidView(
        modifier = modifier.clip(RoundedCornerShape(0.dp)),
        factory = { ctx ->
            TextureView(ctx).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
                        runCatching {
                            val mp = MediaPlayer().apply {
                                setDataSource(videoFile.absolutePath)
                                setSurface(Surface(surfaceTexture))
                                isLooping = true
                                val vol = if (muted) 0f else 1f
                                setVolume(vol, vol)
                                setOnPreparedListener { it.start() }
                                prepareAsync()
                            }
                            playerHolder.value = mp
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit
                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        runCatching {
                            playerHolder.value?.stop()
                            playerHolder.value?.release()
                        }
                        playerHolder.value = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
            }
        }
    )
}
