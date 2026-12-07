
package appmobile.example.quan_ly_kho.ui.features.product

import android.widget.Toast

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

import appmobile.example.quan_ly_kho.R
import appmobile.example.quan_ly_kho.data.model.UserRole
import appmobile.example.quan_ly_kho.data.model.product.ProductResponse

import coil.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductListScreen(
    userRole: String = "",
    onAddProductClick: () -> Unit = {},
    onProductClick: (Int) -> Unit = {},
    viewModel: ProductListViewModel = viewModel()
) {
    var searchText by remember {
        mutableStateOf("")
    }

    val uiState by viewModel.uiState.collectAsState()

    val primaryBlue = Color(0xFF2563EB)
    val bgLightGray = Color(0xFFF8F9FA)
    val textDark = Color(0xFF1E293B)
    val textGray = Color(0xFF64748B)

    var showBarcodeScanner by remember {
        mutableStateOf(false)
    }

    val context = LocalContext.current

    val canAddProduct = remember(userRole) {
        UserRole.canAddProduct(userRole)
    }

    // Gọi tìm kiếm khi người dùng nhập từ khóa
    LaunchedEffect(searchText) {
        viewModel.fetchProducts(searchText)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgLightGray)
            .padding(horizontal = 16.dp)
    ) {

        Spacer(modifier = Modifier.height(16.dp))

        // =========================================
        // 1. HEADER
        // =========================================

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {

            Text(
                text = "Kho Sản Phẩm",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = textDark
            )

            // Nút thêm sản phẩm
            // Staff được hiển thị trạng thái không có quyền thêm
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        color = if (canAddProduct) {
                            primaryBlue
                        } else {
                            Color(0xFFE2E8F0)
                        },
                        shape = CircleShape
                    )
                    .clickable {
                        if (canAddProduct) {
                            onAddProductClick()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {

                Icon(
                    painter = painterResource(id = R.drawable.plus),
                    contentDescription = if (canAddProduct) {
                        "Add Product"
                    } else {
                        "Locked Add Product"
                    },
                    tint = if (canAddProduct) {
                        Color.White
                    } else {
                        Color(0xFF94A3B8)
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // =========================================
        // 2. Ô TÌM KIẾM VÀ NÚT SCAN
        // =========================================

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            val interactionSource = remember {
                MutableInteractionSource()
            }

            BasicTextField(
                value = searchText,
                onValueChange = {
                    searchText = it
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 14.sp,
                    color = textDark
                ),
                interactionSource = interactionSource,
                decorationBox = { innerTextField ->

                    OutlinedTextFieldDefaults.DecorationBox(
                        value = searchText,
                        innerTextField = innerTextField,
                        enabled = true,
                        singleLine = true,
                        visualTransformation = VisualTransformation.None,
                        interactionSource = interactionSource,

                        placeholder = {
                            Text(
                                text = "Tìm kiếm sản phẩm...",
                                fontSize = 14.sp,
                                color = textGray
                            )
                        },

                        leadingIcon = {
                            Icon(
                                painter = painterResource(
                                    id = R.drawable.search
                                ),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = textGray
                            )
                        },

                        contentPadding = PaddingValues(
                            horizontal = 12.dp,
                            vertical = 0.dp
                        ),

                        container = {
                            OutlinedTextFieldDefaults.Container(
                                enabled = true,
                                isError = false,
                                interactionSource = interactionSource,
                                colors = OutlinedTextFieldDefaults.colors(
                                    unfocusedContainerColor = Color(0xFFF1F5F9),
                                    focusedContainerColor = Color.White,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedBorderColor = primaryBlue
                                ),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    )
                }
            )

            // Nút quét Barcode để tìm kiếm sản phẩm
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        Color(0xFFF1F5F9),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .testTag("btn_scan_search")
                    .clickable {
                        showBarcodeScanner = true
                    },
                contentAlignment = Alignment.Center
            ) {

                Icon(
                    painter = painterResource(
                        id = R.drawable.barcode
                    ),
                    contentDescription = "Quét mã tìm kiếm",
                    tint = textDark,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // =========================================
        // 3. NỘI DUNG DANH SÁCH SẢN PHẨM
        // =========================================

        when (val state = uiState) {

            // Trạng thái Loading
            is ProductListUiState.Loading -> {

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {

                    CircularProgressIndicator(
                        color = primaryBlue
                    )
                }
            }

            // Trạng thái Error
            is ProductListUiState.Error -> {

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {

                        Text(
                            text = state.message,
                            color = Color.Red,
                            fontSize = 14.sp
                        )

                        Spacer(
                            modifier = Modifier.height(8.dp)
                        )

                        Button(
                            onClick = {
                                viewModel.fetchProducts(searchText)
                            }
                        ) {
                            Text("Thử lại")
                        }
                    }
                }
            }

            // Trạng thái Success
            is ProductListUiState.Success -> {

                val products = state.products

                Text(
                    text = "Tất cả sản phẩm (${products.size})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = textDark
                )

                Spacer(
                    modifier = Modifier.height(12.dp)
                )

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {

                    items(
                        items = products,
                        key = { product ->
                            product.id
                        }
                    ) { product ->

                        ProductCardItem(
                            product = product,
                            onClick = {
                                onProductClick(product.id)
                            }
                        )
                    }
                }
            }
        }
    }

    // =========================================
    // 4. BARCODE SCANNER
    // =========================================

    if (showBarcodeScanner) {

        BarcodeScannerDialog(

            onBarcodeScanned = { scannedCode ->

                // Đóng máy quét sau khi nhận diện được mã
                showBarcodeScanner = false

                // Tìm sản phẩm bằng Barcode
                viewModel.searchProductByBarcode(
                    code = scannedCode,

                    onFound = { productId ->

                        // Tìm thấy sản phẩm -> chuyển sang ProductDetailScreen
                        onProductClick(productId)
                    },

                    onNotFound = { errorMsg ->

                        // Không tìm thấy sản phẩm
                        Toast.makeText(
                            context,
                            errorMsg,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
            },

            onDismiss = {
                showBarcodeScanner = false
            },

            // US-2.04: Không hiển thị nút nhập mã thủ công
            showManualInput = false
        )
    }
}

// =========================================
// 5. PRODUCT CARD ITEM
// =========================================

@Composable
fun ProductCardItem(
    product: ProductResponse,
    onClick: () -> Unit = {}
) {

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onClick()
            },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp
        )
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            // =========================================
            // HÌNH ẢNH SẢN PHẨM
            // =========================================

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFE2E8F0)),
                contentAlignment = Alignment.Center
            ) {

                if (!product.imageUrl.isNullOrBlank()) {

                    // Mặc định dùng 10.0.2.2,
                    // nếu lỗi sẽ thử lại bằng 127.0.0.1
                    var useFallback by remember(product.imageUrl) {
                        mutableStateOf(false)
                    }

                    val cleanPath = product.imageUrl
                        .replace("\\", "/")
                        .trimStart('/')
                        .removePrefix("wwwroot/")

                    val host = if (useFallback) {
                        "127.0.0.1"
                    } else {
                        "10.0.2.2"
                    }

                    val fullImageUrl = when {
                        cleanPath.startsWith("http") -> {
                            cleanPath.replace("localhost", host)
                        }

                        else -> {
                            "http://$host:5028/$cleanPath"
                        }
                    }

                    AsyncImage(
                        model = fullImageUrl,
                        contentDescription = product.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,

                        placeholder = painterResource(
                            id = R.drawable.resource_package
                        ),

                        error = painterResource(
                            id = R.drawable.resource_package
                        ),

                        onError = { state ->

                            if (!useFallback) {
                                useFallback = true
                            } else {

                                android.util.Log.e(
                                    "COIL_IMAGE",
                                    "Lỗi cả 2 host ($fullImageUrl): " +
                                            state.result.throwable.message
                                )
                            }
                        }
                    )

                } else {

                    Icon(
                        painter = painterResource(
                            id = R.drawable.resource_package
                        ),
                        contentDescription = null,
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Spacer(
                modifier = Modifier.width(12.dp)
            )

            // =========================================
            // THÔNG TIN SẢN PHẨM
            // =========================================

            Column(
                modifier = Modifier.weight(1f)
            ) {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {

                    Text(
                        text = product.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color(0xFF1E293B),
                        modifier = Modifier.weight(1f)
                    )

                    // Badge trạng thái cảnh báo tồn kho
                    Row(
                        modifier = Modifier
                            .background(
                                color = if (product.isWarning) {
                                    Color(0xFFFEE2E2)
                                } else {
                                    Color(0xFFD1FAE5)
                                },
                                shape = RoundedCornerShape(20.dp)
                            )
                            .padding(
                                horizontal = 8.dp,
                                vertical = 4.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        Icon(
                            painter = painterResource(
                                id = if (product.isWarning) {
                                    R.drawable.alert_triangle
                                } else {
                                    R.drawable.check_circle
                                }
                            ),
                            contentDescription = null,
                            tint = if (product.isWarning) {
                                Color(0xFFDC2626)
                            } else {
                                Color(0xFF0F5132)
                            },
                            modifier = Modifier.size(11.dp)
                        )

                        Spacer(
                            modifier = Modifier.width(4.dp)
                        )

                        Text(
                            text = if (product.isWarning) {
                                "Cảnh báo"
                            } else {
                                "Tốt"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (product.isWarning) {
                                Color(0xFFDC2626)
                            } else {
                                Color(0xFF0F5132)
                            }
                        )
                    }
                }

                Spacer(
                    modifier = Modifier.height(2.dp)
                )

                Text(
                    text = "SKU: ${product.sku}",
                    fontSize = 12.sp,
                    color = Color(0xFF94A3B8)
                )

                Spacer(
                    modifier = Modifier.height(4.dp)
                )

                // Giá sản phẩm
                Text(
                    text = product.priceFormatted,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Color(0xFF1E293B)
                )

                Spacer(
                    modifier = Modifier.height(2.dp)
                )

                // Số lượng tồn kho
                if (product.isWarning) {

                    Text(
                        text = "Kho: ${product.stock} (Dưới mức tối thiểu)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFEF4444)
                    )

                } else {

                    Text(
                        text = "Kho: ${product.stock}",
                        fontSize = 12.sp,
                        color = Color(0xFF64748B)
                    )
                }
            }
        }
    }
}
