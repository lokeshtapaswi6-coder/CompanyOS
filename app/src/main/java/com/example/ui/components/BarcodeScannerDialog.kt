package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.CompanyCalculators
import com.example.ui.theme.Navy900
import com.example.ui.theme.Navy950
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue500
import com.example.ui.theme.RoyalBlue600
import com.example.ui.theme.SkyBlue400
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Full-screen on-device CameraX + ML Kit barcode scanner supporting retail & pharmacy formats
 * (EAN-13, EAN-8, UPC-A/E, Code 128/39/93, Codabar, ITF, QR, DataMatrix, PDF417, Aztec).
 * Includes runtime permission handling, flash/torch toggle, and a manual entry fallback.
 */
@Composable
fun BarcodeScannerDialog(
    title: String = "Scan Product Barcode",
    subtitle: String = "Point camera at a retail, grocery, or medicine barcode",
    onBarcodeScanned: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequested by remember { mutableStateOf(false) }
    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlash by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var manualCode by remember { mutableStateOf("") }

    val detectedGuard = remember { AtomicBoolean(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (!granted) {
            cameraError = "Camera permission is required to scan barcodes automatically."
        } else {
            cameraError = null
        }
    }

    LaunchedEffect(Unit) {
        if (!hasPermission && !permissionRequested) {
            permissionRequested = true
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val emitCode: (String) -> Unit = { raw ->
        val normalized = CompanyCalculators.normalizeScannedBarcode(raw)
        if (normalized.isNotBlank() && detectedGuard.compareAndSet(false, true)) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onBarcodeScanned(normalized)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Navy950)
                .testTag("barcode_scanner_dialog")
        ) {
            if (hasPermission && cameraError == null) {
                BarcodeCameraPreview(
                    onCameraReady = { cam ->
                        boundCamera = cam
                        hasFlash = cam.cameraInfo.hasFlashUnit()
                    },
                    onBarcodeDetected = emitCode,
                    onError = { msg -> cameraError = msg }
                )
                ScannerViewfinderOverlay(modifier = Modifier.fillMaxSize())
            } else {
                // Permission-denied or no-camera fallback UI
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Navy900,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(RoyalBlue600.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.QrCodeScanner,
                                    contentDescription = null,
                                    tint = SkyBlue400,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Text(
                                text = if (!hasPermission) "Camera Access Needed" else "Camera Unavailable",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = cameraError
                                    ?: "Allow camera permission to scan barcodes, or enter the barcode manually below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = PureWhite.copy(alpha = 0.78f),
                                textAlign = TextAlign.Center
                            )
                            if (!hasPermission) {
                                Button(
                                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue600),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text("Allow Camera")
                                }
                            }
                        }
                    }
                }
            }

            // Top controls bar
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .imePadding(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Navy950.copy(alpha = 0.65f))
                            .testTag("barcode_close_button")
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close scanner", tint = PureWhite)
                    }
                    Column(
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = PureWhite,
                            maxLines = 1
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite.copy(alpha = 0.8f),
                            maxLines = 1,
                            textAlign = TextAlign.Center
                        )
                    }
                    if (hasPermission && hasFlash && cameraError == null) {
                        IconButton(
                            onClick = {
                                val next = !torchEnabled
                                torchEnabled = next
                                boundCamera?.cameraControl?.enableTorch(next)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(if (torchEnabled) RoyalBlue500 else Navy950.copy(alpha = 0.65f))
                                .testTag("barcode_torch_button")
                        ) {
                            Icon(
                                if (torchEnabled) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff,
                                contentDescription = if (torchEnabled) "Turn off flash" else "Turn on flash",
                                tint = PureWhite
                            )
                        }
                    } else {
                        Spacer(Modifier.size(48.dp))
                    }
                }

                // Bottom manual barcode fallback panel
                Surface(
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    color = Navy900.copy(alpha = 0.96f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Or type / paste barcode manually",
                            style = MaterialTheme.typography.labelMedium,
                            color = PureWhite.copy(alpha = 0.82f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = manualCode,
                                onValueChange = { manualCode = it },
                                label = { Text("Barcode / EAN / UPC") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        if (manualCode.isNotBlank()) emitCode(manualCode)
                                    }
                                ),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = PureWhite,
                                    unfocusedTextColor = PureWhite,
                                    focusedBorderColor = SkyBlue400,
                                    unfocusedBorderColor = PureWhite.copy(alpha = 0.3f),
                                    focusedLabelColor = SkyBlue400,
                                    unfocusedLabelColor = PureWhite.copy(alpha = 0.65f),
                                    cursorColor = SkyBlue400
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("manual_barcode_input")
                            )
                            Button(
                                onClick = { emitCode(manualCode) },
                                enabled = CompanyCalculators.normalizeScannedBarcode(manualCode).isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue600),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("manual_barcode_submit")
                            ) {
                                Text("Use Code")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun BarcodeCameraPreview(
    onCameraReady: (Camera) -> Unit,
    onBarcodeDetected: (String) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_UPC_E,
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_CODE_93,
                Barcode.FORMAT_CODABAR,
                Barcode.FORMAT_ITF,
                Barcode.FORMAT_QR_CODE,
                Barcode.FORMAT_DATA_MATRIX,
                Barcode.FORMAT_PDF417,
                Barcode.FORMAT_AZTEC
            )
            .build()
        BarcodeScanning.getClient(options)
    }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)
        var boundProvider: ProcessCameraProvider? = null

        cameraProviderFuture.addListener({
            try {
                val provider = cameraProviderFuture.get()
                boundProvider = provider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { imgAnalysis ->
                        imgAnalysis.setAnalyzer(analyzerExecutor) { imageProxy ->
                            val mediaImage = imageProxy.image
                            if (mediaImage != null) {
                                val input = InputImage.fromMediaImage(
                                    mediaImage,
                                    imageProxy.imageInfo.rotationDegrees
                                )
                                scanner.process(input)
                                    .addOnSuccessListener { barcodes ->
                                        val firstValue = barcodes.firstNotNullOfOrNull { it.rawValue }
                                        if (!firstValue.isNullOrBlank()) {
                                            onBarcodeDetected(firstValue)
                                        }
                                    }
                                    .addOnFailureListener { err ->
                                        Log.w("BarcodeScanner", "Frame scan failed: ${err.message}")
                                    }
                                    .addOnCompleteListener {
                                        imageProxy.close()
                                    }
                            } else {
                                imageProxy.close()
                            }
                        }
                    }

                provider.unbindAll()
                val selector = CameraSelector.DEFAULT_BACK_CAMERA
                if (!provider.hasCamera(selector)) {
                    onError("No rear camera found on this device. You can type the barcode below.")
                    return@addListener
                }
                val cam = provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                onCameraReady(cam)
            } catch (e: Exception) {
                Log.e("BarcodeScanner", "Failed to bind camera", e)
                onError("Unable to start camera preview. Enter the barcode manually below.")
            }
        }, mainExecutor)

        onDispose {
            try {
                boundProvider?.unbindAll()
            } catch (_: Exception) {
            }
            try {
                scanner.close()
            } catch (_: Exception) {
            }
            analyzerExecutor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun ScannerViewfinderOverlay(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "scan_line")
    val lineFraction by transition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scan_line_y"
    )

    Canvas(
        modifier = modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    ) {
        val frameWidth = (size.width * 0.78f).coerceAtMost(320.dp.toPx())
        val frameHeight = (frameWidth * 0.62f).coerceAtLeast(160.dp.toPx())
        val left = (size.width - frameWidth) / 2f
        val top = (size.height - frameHeight) / 2f - 28.dp.toPx()
        val corner = 20.dp.toPx()
        val stroke = 4.dp.toPx()
        val leg = 32.dp.toPx()

        // Dimmed backdrop with transparent cutout
        drawRect(color = Color(0x99020817))
        drawRoundRect(
            color = Color.Transparent,
            topLeft = Offset(left, top),
            size = Size(frameWidth, frameHeight),
            cornerRadius = CornerRadius(corner, corner),
            blendMode = BlendMode.Clear
        )

        // Subtle outer border
        drawRoundRect(
            color = PureWhite.copy(alpha = 0.25f),
            topLeft = Offset(left, top),
            size = Size(frameWidth, frameHeight),
            cornerRadius = CornerRadius(corner, corner),
            style = Stroke(width = 1.dp.toPx())
        )

        // Royal/Sky-blue corner brackets
        val bracketColor = SkyBlue400
        // Top-left
        drawLine(bracketColor, Offset(left, top + leg), Offset(left, top + 6.dp.toPx()), stroke, StrokeCap.Round)
        drawLine(bracketColor, Offset(left + 6.dp.toPx(), top), Offset(left + leg, top), stroke, StrokeCap.Round)
        // Top-right
        drawLine(bracketColor, Offset(left + frameWidth - leg, top), Offset(left + frameWidth - 6.dp.toPx(), top), stroke, StrokeCap.Round)
        drawLine(bracketColor, Offset(left + frameWidth, top + 6.dp.toPx()), Offset(left + frameWidth, top + leg), stroke, StrokeCap.Round)
        // Bottom-left
        drawLine(bracketColor, Offset(left, top + frameHeight - leg), Offset(left, top + frameHeight - 6.dp.toPx()), stroke, StrokeCap.Round)
        drawLine(bracketColor, Offset(left + 6.dp.toPx(), top + frameHeight), Offset(left + leg, top + frameHeight), stroke, StrokeCap.Round)
        // Bottom-right
        drawLine(bracketColor, Offset(left + frameWidth - leg, top + frameHeight), Offset(left + frameWidth - 6.dp.toPx(), top + frameHeight), stroke, StrokeCap.Round)
        drawLine(bracketColor, Offset(left + frameWidth, top + frameHeight - leg), Offset(left + frameWidth, top + frameHeight - 6.dp.toPx()), stroke, StrokeCap.Round)

        // Animated laser line
        val y = top + frameHeight * lineFraction
        drawLine(
            color = RoyalBlue500.copy(alpha = 0.9f),
            start = Offset(left + 12.dp.toPx(), y),
            end = Offset(left + frameWidth - 12.dp.toPx(), y),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}
