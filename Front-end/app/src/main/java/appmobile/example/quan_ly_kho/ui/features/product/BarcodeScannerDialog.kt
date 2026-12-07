
package appmobile.example.quan_ly_kho.ui.features.product

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Log

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage

import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

// Tìm Activity từ Context
private fun Context.findActivity(): Activity? {
    var currentContext = this

    while (currentContext is ContextWrapper) {
        if (currentContext is Activity) {
            return currentContext
        }

        currentContext = currentContext.baseContext
    }

    return null
}

@OptIn(ExperimentalGetImage::class)
@Composable
fun BarcodeScannerDialog(
    onBarcodeScanned: (String) -> Unit,
    onDismiss: () -> Unit,
    showManualInput: Boolean = true
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val cameraProviderFuture = remember(context) {
        ProcessCameraProvider.getInstance(context)
    }

    val cameraExecutor = remember {
        Executors.newSingleThreadExecutor()
    }

    val barcodeScanner = remember {
        BarcodeScanning.getClient()
    }

    val activity = remember(context) {
        context.findActivity()
    }

    // Đảm bảo chỉ nhận một kết quả Barcode
    val hasScanned = remember {
        AtomicBoolean(false)
    }

    // Giải phóng Camera và tài nguyên khi đóng Dialog
    DisposableEffect(Unit) {
        onDispose {
            try {
                cameraProviderFuture.get().unbindAll()
            } catch (e: Exception) {
                Log.e(
                    "BarcodeScanner",
                    "Lỗi giải phóng Camera",
                    e
                )
            }

            barcodeScanner.close()
            cameraExecutor.shutdown()
        }
    }

    // Kiểm tra quyền Camera
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var isPermanentlyDenied by remember {
        mutableStateOf(false)
    }

    // Launcher yêu cầu quyền Camera
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->

        hasCameraPermission = isGranted

        if (!isGranted) {
            val canShowRationale = activity?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(
                    it,
                    Manifest.permission.CAMERA
                )
            } ?: false

            isPermanentlyDenied = !canShowRationale
        } else {
            isPermanentlyDenied = false
        }
    }

    // Tự động yêu cầu quyền khi mở máy quét
    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(
                Manifest.permission.CAMERA
            )
        }
    }

    // Theo dõi vòng đời để cập nhật quyền Camera
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->

            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED

                hasCameraPermission = granted

                if (granted) {
                    isPermanentlyDenied = false
                }
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("barcode_scanner_dialog")
        ) {

            // =========================================
            // 1. VÙNG CAMERA
            // =========================================

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.68f)
            ) {

                if (hasCameraPermission) {

                    AndroidView(
                        factory = { ctx ->

                            val previewView = PreviewView(ctx)

                            cameraProviderFuture.addListener({

                                val cameraProvider =
                                    cameraProviderFuture.get()

                                // Camera Preview
                                val preview = Preview.Builder()
                                    .build()
                                    .also {
                                        it.setSurfaceProvider(
                                            previewView.surfaceProvider
                                        )
                                    }

                                // Phân tích hình ảnh Camera
                                val imageAnalysis =
                                    ImageAnalysis.Builder()
                                        .setBackpressureStrategy(
                                            ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
                                        )
                                        .build()

                                imageAnalysis.setAnalyzer(cameraExecutor) {
                                        imageProxy ->

                                    val mediaImage = imageProxy.image

                                    if (
                                        mediaImage != null &&
                                        !hasScanned.get()
                                    ) {
                                        val image = InputImage.fromMediaImage(
                                            mediaImage,
                                            imageProxy.imageInfo.rotationDegrees
                                        )

                                        barcodeScanner.process(image)
                                            .addOnSuccessListener { barcodes ->

                                                val barcode =
                                                    barcodes.firstOrNull()

                                                val rawValue =
                                                    barcode?.rawValue

                                                val rawCode =
                                                    rawValue?.trim()

                                                Log.d(
                                                    "BARCODE_SCAN",
                                                    "rawValue=[$rawValue], rawCode=[$rawCode]"
                                                )

                                                if (
                                                    !rawCode.isNullOrBlank() &&
                                                    hasScanned.compareAndSet(
                                                        false,
                                                        true
                                                    )
                                                ) {
                                                    onBarcodeScanned(rawCode)
                                                }
                                            }
                                            .addOnFailureListener { e ->
                                                Log.e(
                                                    "BARCODE_SCAN",
                                                    "Lỗi đọc Barcode",
                                                    e
                                                )
                                            }
                                            .addOnCompleteListener {
                                                imageProxy.close()
                                            }

                                    } else {
                                        imageProxy.close()
                                    }
                                }

                                // Kết nối Camera với Lifecycle
                                try {
                                    cameraProvider.unbindAll()

                                    cameraProvider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        imageAnalysis
                                    )

                                } catch (e: Exception) {
                                    Log.e(
                                        "BarcodeScanner",
                                        "Không thể mở Camera",
                                        e
                                    )
                                }

                            }, ContextCompat.getMainExecutor(ctx))

                            previewView
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Khung ngắm Barcode
                    Box(
                        modifier = Modifier
                            .size(
                                width = 280.dp,
                                height = 180.dp
                            )
                            .align(Alignment.Center)
                            .border(
                                width = 2.dp,
                                color = Color.White,
                                shape = RoundedCornerShape(16.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        HorizontalDivider(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            thickness = 2.dp,
                            color = Color(0xFFFF3B30)
                        )
                    }

                } else {

                    // =========================================
                    // 2. MÀN HÌNH XỬ LÝ QUYỀN CAMERA
                    // =========================================

                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {

                        Text(
                            text = if (isPermanentlyDenied) {
                                "Quyền Camera đã bị từ chối vĩnh viễn.\nVui lòng mở Cài đặt ứng dụng và bật quyền Camera để quét mã vạch."
                            } else {
                                "Cần cấp quyền Camera để quét mã vạch"
                            },
                            color = Color.White,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )

                        Spacer(
                            modifier = Modifier.height(14.dp)
                        )

                        Button(
                            onClick = {

                                if (isPermanentlyDenied) {

                                    val intent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts(
                                            "package",
                                            context.packageName,
                                            null
                                        )
                                    ).apply {
                                        addFlags(
                                            Intent.FLAG_ACTIVITY_NEW_TASK
                                        )
                                    }

                                    context.startActivity(intent)

                                } else {

                                    permissionLauncher.launch(
                                        Manifest.permission.CAMERA
                                    )
                                }
                            }
                        ) {
                            Text(
                                if (isPermanentlyDenied) {
                                    "Mở Cài đặt"
                                } else {
                                    "Cấp quyền Camera"
                                }
                            )
                        }
                    }
                }

                // =========================================
                // 3. NÚT ĐÓNG
                // =========================================

                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(
                            top = 24.dp,
                            start = 16.dp
                        )
                        .clip(RoundedCornerShape(50))
                        .background(
                            Color.Black.copy(alpha = 0.55f)
                        )
                        .clickable {
                            onDismiss()
                        }
                        .testTag("btn_close_scanner")
                        .padding(
                            horizontal = 14.dp,
                            vertical = 8.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Icon(
                        imageVector = Icons.Outlined.Cancel,
                        contentDescription = "Đóng",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )

                    Spacer(
                        modifier = Modifier.width(6.dp)
                    )

                    Text(
                        text = "Đóng",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // =========================================
            // 4. VÙNG HƯỚNG DẪN
            // =========================================

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.32f)
                    .background(Color.Black)
                    .padding(
                        horizontal = 24.dp,
                        vertical = 20.dp
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {

                    Text(
                        text = "Đưa mã vạch vào trung tâm khung hình.",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )

                    Spacer(
                        modifier = Modifier.height(4.dp)
                    )

                    Text(
                        text = "Hệ thống sẽ tự động quét và nhận diện.",
                        color = Color(0xFFB0B0B0),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }

                // Chỉ hiển thị nút nhập mã nếu chức năng cho phép
                if (showManualInput) {

                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("btn_manual_input"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color.Black
                        )
                    ) {

                        Icon(
                            imageVector = Icons.Outlined.Keyboard,
                            contentDescription = "Nhập mã thủ công",
                            modifier = Modifier.size(20.dp)
                        )

                        Spacer(
                            modifier = Modifier.width(8.dp)
                        )

                        Text(
                            text = "NHẬP MÃ THỦ CÔNG",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}
