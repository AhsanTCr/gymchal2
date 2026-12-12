package com.example.features.profile

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.LocalGymSemanticColors
import com.example.utils.AvatarUtils
import com.example.utils.ImageCompressionUtils
import kotlin.math.max

@Composable
fun AvatarCropperDialog(
    imageUri: String,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onCropConfirmed: (
        source: Bitmap,
        cropLeftNorm: Float,
        cropTopNorm: Float,
        cropWidthNorm: Float,
        cropHeightNorm: Float
    ) -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalGymSemanticColors.current

    var loadedBitmap by remember(imageUri) { mutableStateOf<Bitmap?>(null) }
    var isDecoding by remember(imageUri) { mutableStateOf(true) }
    var decodeFailed by remember(imageUri) { mutableStateOf(false) }

    LaunchedEffect(imageUri) {
        isDecoding = true
        decodeFailed = false
        val bmp = ImageCompressionUtils.decodeSampledPreviewBitmap(context, imageUri, maxDim = 1024)
        loadedBitmap = bmp
        isDecoding = false
        decodeFailed = bmp == null
    }

    var viewportSizePx by remember { mutableFloatStateOf(0f) }
    var zoom by remember(imageUri) { mutableFloatStateOf(1f) }
    var panX by remember(imageUri) { mutableFloatStateOf(0f) }
    var panY by remember(imageUri) { mutableFloatStateOf(0f) }
    var isInteracting by remember { mutableStateOf(false) }

    fun clampPan(rawX: Float, rawY: Float, targetZoom: Float, bmp: Bitmap, viewPx: Float): Offset {
        if (viewPx <= 0f || bmp.width <= 0 || bmp.height <= 0) return Offset.Zero
        val bw = bmp.width.toFloat()
        val bh = bmp.height.toFloat()
        val baseScale = max(viewPx / bw, viewPx / bh)
        val effScale = baseScale * targetZoom
        val maxPanX = ((bw * effScale) - viewPx).coerceAtLeast(0f) / 2f
        val maxPanY = ((bh * effScale) - viewPx).coerceAtLeast(0f) / 2f
        return Offset(
            x = rawX.coerceIn(-maxPanX, maxPanX),
            y = rawY.coerceIn(-maxPanY, maxPanY)
        )
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.78f))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .testTag("avatar_cropper_dialog"),
                shape = RoundedCornerShape(26.dp),
                color = semantic.modalSurface,
                border = BorderStroke(1.dp, semantic.modalBorder)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Crop,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.profile_crop_title),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Drag or pinch to center",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        IconButton(
                            onClick = { if (!isSaving) onDismiss() },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("cropper_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_profile_lightbox_close),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Interactive Square Viewport with Circular Spotlight Mask
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .clipToBounds()
                            .background(Color(0xFF0A0D14))
                            .onSizeChanged { viewportSizePx = it.width.toFloat() },
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isDecoding -> {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                            decodeFailed || loadedBitmap == null -> {
                                Text(
                                    text = "Unable to open this photo.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            else -> {
                                val bmp = loadedBitmap!!
                                val imageBitmap = remember(bmp) { bmp.asImageBitmap() }
                                val bw = bmp.width.toFloat().coerceAtLeast(1f)
                                val bh = bmp.height.toFloat().coerceAtLeast(1f)
                                val baseScale = if (viewportSizePx > 0f) {
                                    max(viewportSizePx / bw, viewportSizePx / bh)
                                } else 1f
                                val displayScale = (baseScale * zoom) /
                                    (if (viewportSizePx > 0f) max(viewportSizePx / bw, viewportSizePx / bh) else 1f)

                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .pointerInput(bmp, viewportSizePx) {
                                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                                isInteracting = true
                                                val newZoom = (zoom * gestureZoom).coerceIn(1f, 4f)
                                                val clamped = clampPan(
                                                    rawX = panX + pan.x,
                                                    rawY = panY + pan.y,
                                                    targetZoom = newZoom,
                                                    bmp = bmp,
                                                    viewPx = viewportSizePx
                                                )
                                                zoom = newZoom
                                                panX = clamped.x
                                                panY = clamped.y
                                            }
                                        }
                                        .pointerInput(bmp) {
                                            detectTapGestures(
                                                onDoubleTap = {
                                                    zoom = if (zoom > 1.4f) 1f else 2.2f
                                                    val clamped = clampPan(panX, panY, zoom, bmp, viewportSizePx)
                                                    panX = clamped.x
                                                    panY = clamped.y
                                                }
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        bitmap = imageBitmap,
                                        contentDescription = "Crop preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                scaleX = displayScale
                                                scaleY = displayScale
                                                translationX = panX
                                                translationY = panY
                                            }
                                    )

                                    val ringColor = MaterialTheme.colorScheme.primary
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                    ) {
                                        drawRect(Color.Black.copy(alpha = 0.62f))
                                        val radius = size.minDimension * 0.46f
                                        drawCircle(
                                            color = Color.Transparent,
                                            radius = radius,
                                            center = center,
                                            blendMode = BlendMode.Clear
                                        )
                                        drawCircle(
                                            color = Color.White.copy(alpha = 0.9f),
                                            radius = radius,
                                            center = center,
                                            style = Stroke(width = 2.dp.toPx())
                                        )
                                        drawCircle(
                                            color = ringColor.copy(alpha = 0.45f),
                                            radius = radius + 3.dp.toPx(),
                                            center = center,
                                            style = Stroke(width = 1.5.dp.toPx())
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Precision Zoom Slider + Reset
                    if (loadedBitmap != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ZoomIn,
                                contentDescription = "Zoom level",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Slider(
                                value = zoom,
                                onValueChange = { updated ->
                                    val bmp = loadedBitmap ?: return@Slider
                                    val clamped = clampPan(panX, panY, updated, bmp, viewportSizePx)
                                    zoom = updated
                                    panX = clamped.x
                                    panY = clamped.y
                                },
                                valueRange = 1f..4f,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("cropper_zoom_slider"),
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary
                                )
                            )
                            TextButton(
                                onClick = {
                                    zoom = 1f
                                    panX = 0f
                                    panY = 0f
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("cropper_reset_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Reset")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            enabled = !isSaving,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("cropper_cancel_button"),
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text("Cancel")
                        }

                        Button(
                            onClick = {
                                val bmp = loadedBitmap ?: return@Button
                                val viewPx = viewportSizePx.coerceAtLeast(1f)
                                val bw = bmp.width.toFloat().coerceAtLeast(1f)
                                val bh = bmp.height.toFloat().coerceAtLeast(1f)
                                val baseScale = max(viewPx / bw, viewPx / bh)
                                val effScale = baseScale * zoom

                                // Crop circle covers 92% of viewport width (radius = 0.46 * viewPx)
                                val cropDiameterPx = viewPx * 0.92f
                                val cropMarginPx = (viewPx - cropDiameterPx) / 2f
                                val srcLeftPx = bw / 2f + ((cropMarginPx - viewPx / 2f) - panX) / effScale
                                val srcTopPx = bh / 2f + ((cropMarginPx - viewPx / 2f) - panY) / effScale
                                val srcSidePx = cropDiameterPx / effScale

                                onCropConfirmed(
                                    bmp,
                                    (srcLeftPx / bw).coerceIn(0f, 0.99f),
                                    (srcTopPx / bh).coerceIn(0f, 0.99f),
                                    (srcSidePx / bw).coerceIn(0.01f, 1f),
                                    (srcSidePx / bh).coerceIn(0.01f, 1f)
                                )
                            },
                            enabled = loadedBitmap != null && !isSaving,
                            modifier = Modifier
                                .weight(1.2f)
                                .heightIn(min = 48.dp)
                                .testTag("cropper_save_button"),
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = stringResource(R.string.profile_crop_apply),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AvatarLightboxDialog(
    fullName: String,
    handle: String,
    avatarUri: String?,
    onChangePhoto: () -> Unit,
    onDismiss: () -> Unit
) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    val decodedBitmap = remember(avatarUri) {
        if (avatarUri != null && avatarUri.startsWith("data:image/")) {
            ImageCompressionUtils.decodeBase64DataUri(avatarUri)?.asImageBitmap()
        } else null
    }
    val initials = AvatarUtils.extractInitials(fullName)
    val fallbackBg = AvatarUtils.colorForName(fullName)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("avatar_lightbox_dialog")
        ) {
            // Zoomable Portrait Canvas
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, gestureZoom, _ ->
                            val nextZoom = (zoom * gestureZoom).coerceIn(1f, 3.5f)
                            zoom = nextZoom
                            if (nextZoom <= 1.02f) {
                                panX = 0f
                                panY = 0f
                            } else {
                                val maxOffset = 280f * (nextZoom - 1f)
                                panX = (panX + pan.x).coerceIn(-maxOffset, maxOffset)
                                panY = (panY + pan.y).coerceIn(-maxOffset, maxOffset)
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (zoom > 1.2f) {
                                    zoom = 1f
                                    panX = 0f
                                    panY = 0f
                                } else {
                                    zoom = 2.4f
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn() + scaleIn(initialScale = 0.9f),
                    exit = fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .size(300.dp)
                            .graphicsLayer {
                                scaleX = zoom
                                scaleY = zoom
                                translationX = panX
                                translationY = panY
                            }
                            .clip(CircleShape)
                            .background(fallbackBg),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            decodedBitmap != null -> {
                                Image(
                                    bitmap = decodedBitmap,
                                    contentDescription = stringResource(R.string.cd_member_avatar),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            !avatarUri.isNullOrBlank() -> {
                                AsyncImage(
                                    model = avatarUri,
                                    contentDescription = stringResource(R.string.cd_member_avatar),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            else -> {
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.displayLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Top Identity & Close Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = fullName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (handle.isNotBlank()) {
                        Text(
                            text = "@$handle",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("lightbox_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_profile_lightbox_close),
                            tint = Color.White
                        )
                    }
                }
            }

            // Bottom Action Bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 28.dp, start = 20.dp, end = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Pinch or double-tap to inspect",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.65f)
                )
                Button(
                    onClick = onChangePhoto,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("lightbox_change_photo_button"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddAPhoto,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.profile_change_photo),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
