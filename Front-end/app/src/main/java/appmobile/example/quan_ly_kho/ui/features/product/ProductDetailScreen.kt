package appmobile.example.quan_ly_kho.ui.features.product

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import appmobile.example.quan_ly_kho.R
import coil.compose.AsyncImage
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import appmobile.example.quan_ly_kho.data.model.product.ProductDetailResponse

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductDetailScreen(
    productId: Int,
    onBackClick: () -> Unit,
    onEditClick: ((ProductDetailResponse) -> Unit)? = null,
    viewModel: ProductDetailViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    val primaryBlue = Color(0xFF2563EB)
    val bgLightGray = Color(0xFFF8F9FA)
    val textDark = Color(0xFF1E293B)
    val textGray = Color(0xFF64748B)

    LaunchedEffect(productId) {
        viewModel.loadProduct(productId)
    }

    Scaffold(
        containerColor = bgLightGray,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Chi tiết sản phẩm",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = textDark
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,

                            contentDescription = "Quay lại",
                            tint = textDark
                        )
                    }
                },
                actions = {
                    val successState = uiState as? ProductDetailUiState.Success
                    if (onEditClick != null && successState != null) {
                        IconButton(onClick = { onEditClick(successState.product) }) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Chỉnh sửa sản phẩm",
                                tint = primaryBlue
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        }
    ) { paddingValues ->
        when (val state = uiState) {
            is ProductDetailUiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = primaryBlue)
                }
            }
            is ProductDetailUiState.Error -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = state.message, color = Color.Red, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = { viewModel.loadProduct(productId) }) {
                            Text("Thử lại")
                        }
                    }
                }
            }
            is ProductDetailUiState.Success -> {
                val product = state.product
                val formatter = remember { java.text.NumberFormat.getNumberInstance(java.util.Locale("vi", "VN")) }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .verticalScroll(rememberScrollState())


                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. KHỐI ẢNH & TÊN SẢN PHẨM
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(160.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFFE2E8F0)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!product.imageUrl.isNullOrBlank()) {
                                    var useFallback by remember(product.imageUrl) { mutableStateOf(false) }
                                    val cleanPath = product.imageUrl.replace("\\", "/").trimStart('/').removePrefix("wwwroot/")
                                    val host = if (useFallback) "127.0.0.1" else "10.0.2.2"
                                    val fullUrl = if (cleanPath.startsWith("http")) cleanPath.replace("localhost", host) else "http://$host:5028/$cleanPath"

                                    AsyncImage(
                                        model = fullUrl,
                                        contentDescription = product.name,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                        placeholder = painterResource(id = R.drawable.resource_package),
                                        error = painterResource(id = R.drawable.resource_package),
                                        onError = { if (!useFallback) useFallback = true }
                                    )
                                } else {
                                    Icon(
                                        painter = painterResource(id = R.drawable.resource_package),
                                        contentDescription = null,
                                        tint = Color(0xFF94A3B8),
                                        modifier = Modifier.size(64.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = product.name,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = textDark
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            // Badge trạng thái tồn kho
                            Box(
                                modifier = Modifier
                                    .background(
                                        color = if (product.isWarning) Color(0xFFFEE2E2) else Color(0xFFD1FAE5),
                                        shape = RoundedCornerShape(20.dp)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (product.isWarning) "Cảnh báo: Dưới mức tối thiểu" else "Tình trạng kho: Tốt",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (product.isWarning) Color(0xFFDC2626) else Color(0xFF0F5132)
                                )
                            }
                        }
                    }

                    // 2. KHỐI TỒN KHO HIỆN TẠI (Nổi bật cho US-2.04)
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("TỒN KHO HIỆN TẠI", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = textGray)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${product.stock} ${product.unit ?: ""}",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (product.isWarning) Color(0xFFDC2626) else primaryBlue
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("MỨC TỐI THIỂU", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = textGray)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${product.minStockLevel} ${product.unit ?: ""}",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textDark
                                )
                            }
                        }
                    }

                    // 3. KHỐI THÔNG TIN CHI TIẾT
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("THÔNG TIN CHI TIẾT", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = textGray)
                            DetailInfoRow("Mã hàng (SKU)", product.sku)
                            DetailInfoRow("Mã vạch (Barcode)", product.barcode?.ifBlank { "Chưa cập nhật" } ?: "Chưa cập nhật")
                            DetailInfoRow("Danh mục", product.categoryName ?: "Chưa phân loại")
                            DetailInfoRow("Đơn vị tính", product.unit ?: "Cái")
                            DetailInfoRow("Giá nhập", product.importPrice?.let { "${formatter.format(it)} đ" } ?: "Chưa cập nhật")
                            DetailInfoRow("Giá bán", "${formatter.format(product.sellingPrice)} đ", valueColor = primaryBlue)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailInfoRow(label: String, value: String, valueColor: Color = Color(0xFF1E293B)) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, fontSize = 14.sp, color = Color(0xFF64748B))
        Text(text = value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = valueColor)
    }
}