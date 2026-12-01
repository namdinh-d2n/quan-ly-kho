package appmobile.example.quan_ly_kho.ui.features.product

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import appmobile.example.quan_ly_kho.data.model.product.ProductResponse

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProductScreen(
    initialProduct: ProductResponse,
    onBackClick: () -> Unit,
    onProductUpdated: (ProductResponse) -> Unit = {},
    viewModel: EditProductViewModel = viewModel()
) {
    val context = LocalContext.current

    LaunchedEffect(initialProduct.id) {
        viewModel.setProduct(initialProduct)
    }

    val productState by viewModel.product.collectAsState()
    val currentProduct = productState ?: initialProduct
    val minStockInput by viewModel.minStockInput.collectAsState()
    val validationError by viewModel.validationError.collectAsState()
    val uiState by viewModel.uiState.collectAsState()

    val isLoading = uiState is EditProductUiState.Loading
    val isSaveEnabled = validationError == null && minStockInput.isNotBlank() && !isLoading

    LaunchedEffect(uiState) {
        when (val state = uiState) {
            is EditProductUiState.Success -> {
                Toast.makeText(context, state.message, Toast.LENGTH_SHORT).show()
                onProductUpdated(state.updatedProduct)
                viewModel.clearUiState()
            }
            is EditProductUiState.Error -> {
                Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                viewModel.clearUiState()
            }
            else -> Unit
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Chỉnh sửa thông tin sản phẩm",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Quay lại"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Card thông tin chi tiết sản phẩm & trạng thái cảnh báo (ST-2.03.7)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = currentProduct.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )

                        if (currentProduct.isWarning) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color(0xFFFEE2E2)
                            ) {
                                Text(
                                    text = "Sắp hết hàng",
                                    color = Color(0xFFDC2626),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color(0xFFD1FAE5)
                            ) {
                                Text(
                                    text = "Tồn kho ổn định",
                                    color = Color(0xFF0F5132),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = "SKU: ${currentProduct.sku}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (currentProduct.categoryName.isNotBlank()) {
                        Text(
                            text = "Danh mục: ${currentProduct.categoryName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = "Giá bán: ${currentProduct.priceFormatted}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Tồn kho hiện tại",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${currentProduct.stock}",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (currentProduct.isWarning) Color(0xFFDC2626) else Color(0xFF0F5132)
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Tồn kho tối thiểu hiện tại",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${currentProduct.minStock}",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // ST-2.03.4 & ST-2.03.5: Ô nhập liệu "Tồn kho tối thiểu" (chỉ mở bàn phím số) + Client-side validation
            OutlinedTextField(
                value = minStockInput,
                onValueChange = { viewModel.onMinStockInputChange(it) },
                label = { Text("Tồn kho tối thiểu") },
                placeholder = { Text("Nhập số nguyên >= 0") },
                singleLine = true,
                isError = validationError != null,
                supportingText = {
                    if (validationError != null) {
                        Text(
                            text = validationError!!,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        Text("Hệ thống sẽ cảnh báo khi tồn kho <= mức tối thiểu này")
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )

            // ST-2.03.5 & ST-2.03.6: Nút Lưu (chặn bấm nếu dữ liệu không hợp lệ, hiển thị Loading)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    enabled = !isLoading
                ) {
                    Text("Quay lại", fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = { viewModel.saveMinStock() },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    enabled = isSaveEnabled
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Lưu", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
