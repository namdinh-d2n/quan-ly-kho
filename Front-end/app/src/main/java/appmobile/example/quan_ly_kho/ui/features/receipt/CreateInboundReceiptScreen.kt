package appmobile.example.quan_ly_kho.ui.features.receipt

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import appmobile.example.quan_ly_kho.data.model.product.ProductResponse
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateInboundReceiptScreen(
    onBackClick: () -> Unit,
    onSubmitSuccess: () -> Unit,
    viewModel: CreateInboundReceiptViewModel = viewModel()
) {
    val context = LocalContext.current

    val uiState by viewModel.uiState.collectAsState()
    val suppliers by viewModel.suppliers.collectAsState()
    val availableProducts by viewModel.availableProducts.collectAsState()
    val isLoadingOptions by viewModel.isLoadingOptions.collectAsState()
    val selectedSupplier by viewModel.selectedSupplier.collectAsState()
    val destinationLocation by viewModel.destinationLocation.collectAsState()
    val note by viewModel.note.collectAsState()
    val selectedItems by viewModel.selectedItems.collectAsState()

    var supplierMenuExpanded by remember { mutableStateOf(false) }
    var showProductPickerDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState) {
        when (val state = uiState) {
            is CreateInboundUiState.Success -> {
                Toast.makeText(
                    context,
                    "Đã tạo phiếu ${state.receipt.receiptCode} (${state.receipt.status})",
                    Toast.LENGTH_LONG
                ).show()
                viewModel.resetForm()
                onSubmitSuccess()
            }
            is CreateInboundUiState.Error -> {
                Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                viewModel.clearStatus()
            }
            else -> Unit
        }
    }

    val totalQuantity = remember(selectedItems) { selectedItems.sumOf { it.quantity } }
    val totalAmount = remember(selectedItems) { selectedItems.sumOf { it.lineTotal } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Tạo phiếu nhập kho",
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
        },
        bottomBar = {
            Surface(
                tonalElevation = 4.dp,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(10.dp),
                        enabled = uiState !is CreateInboundUiState.Loading
                    ) {
                        Text("Hủy", fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = { viewModel.submitInboundReceipt() },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(10.dp),
                        enabled = uiState !is CreateInboundUiState.Loading
                    ) {
                        if (uiState is CreateInboundUiState.Loading) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Gửi phiếu", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            if (isLoadingOptions) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            // 1. Dropdown chọn Nhà cung cấp
            item {
                Text(
                    text = "Nhà cung cấp *",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))

                ExposedDropdownMenuBox(
                    expanded = supplierMenuExpanded,
                    onExpandedChange = { supplierMenuExpanded = !supplierMenuExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedSupplier?.supplierName ?: "",
                        onValueChange = {},
                        readOnly = true,
                        placeholder = { Text("Chọn nhà cung cấp") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = supplierMenuExpanded)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                        singleLine = true
                    )

                    ExposedDropdownMenu(
                        expanded = supplierMenuExpanded,
                        onDismissRequest = { supplierMenuExpanded = false }
                    ) {
                        if (suppliers.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("Không có dữ liệu nhà cung cấp") },
                                onClick = { supplierMenuExpanded = false },
                                enabled = false
                            )
                        } else {
                            suppliers.forEach { supplier ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = supplier.supplierName,
                                                fontWeight = FontWeight.Medium
                                            )
                                            if (!supplier.phone.isNullOrBlank()) {
                                                Text(
                                                    text = "SĐT: ${supplier.phone}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    },
                                    onClick = {
                                        viewModel.selectSupplier(supplier)
                                        supplierMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 2. Vị trí nhận hàng
            item {
                OutlinedTextField(
                    value = destinationLocation,
                    onValueChange = { viewModel.updateDestinationLocation(it) },
                    label = { Text("Vị trí nhận (tuỳ chọn)") },
                    placeholder = { Text("VD: Kho chính - Kệ A1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 3. Header Danh sách sản phẩm nhập + Nút thêm sản phẩm
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Danh sách sản phẩm nhập *",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Chọn trùng sản phẩm sẽ tự động cộng dồn số lượng",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    FilledTonalButton(
                        onClick = { showProductPickerDialog = true },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Thêm SP")
                    }
                }
            }

            if (selectedItems.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Chưa có sản phẩm nào được chọn",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(onClick = { showProductPickerDialog = true }) {
                                Text("+ Chọn sản phẩm để nhập kho")
                            }
                        }
                    }
                }
            } else {
                items(selectedItems, key = { it.productId }) { item ->
                    InboundReceiptItemCard(
                        item = item,
                        onIncrement = { viewModel.incrementItemQuantity(item.productId) },
                        onDecrement = { viewModel.decrementItemQuantity(item.productId) },
                        onQuantityChange = { qty -> viewModel.updateItemQuantity(item.productId, qty) },
                        onUnitPriceChange = { price -> viewModel.updateItemUnitPrice(item.productId, price) },
                        onExpiryChange = { exp -> viewModel.updateItemExpiryDate(item.productId, exp) },
                        onRemove = { viewModel.removeItem(item.productId) }
                    )
                }

                // Tổng kết nhanh
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Tổng: ${selectedItems.size} mặt hàng ($totalQuantity SP)",
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = String.format(Locale.getDefault(), "%,.0f đ", totalAmount),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // 4. Textarea Ghi chú
            item {
                OutlinedTextField(
                    value = note,
                    onValueChange = { viewModel.updateNote(it) },
                    label = { Text("Ghi chú") },
                    placeholder = { Text("Nhập ghi chú cho phiếu nhập kho...") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showProductPickerDialog) {
        ProductPickerDialog(
            products = availableProducts,
            onDismiss = { showProductPickerDialog = false },
            onSelectProduct = { product ->
                viewModel.addOrAccumulateProduct(product, quantityToAdd = 1)
                Toast.makeText(
                    context,
                    "Đã thêm/cộng dồn: ${product.name}",
                    Toast.LENGTH_SHORT
                ).show()
                showProductPickerDialog = false
            }
        )
    }
}

@Composable
private fun InboundReceiptItemCard(
    item: InboundReceiptItemState,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onQuantityChange: (Int) -> Unit,
    onUnitPriceChange: (Double) -> Unit,
    onExpiryChange: (String) -> Unit,
    onRemove: () -> Unit
) {
    var priceText by remember(item.productId, item.unitPrice) {
        mutableStateOf(if (item.unitPrice > 0) item.unitPrice.toLong().toString() else "0")
    }
    var expiryText by remember(item.productId) {
        mutableStateOf(item.expiryDate ?: "")
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.productName,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "SKU: ${item.sku} • Tồn hiện tại: ${item.availableStock}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Xoá sản phẩm",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            // Số lượng (+/-) và Đơn giá
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = onDecrement,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Text("-", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedTextField(
                        value = item.quantity.toString(),
                        onValueChange = { value ->
                            val parsed = value.filter { it.isDigit() }.toIntOrNull()
                            if (parsed != null && parsed > 0) {
                                onQuantityChange(parsed)
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(68.dp)
                    )

                    FilledTonalIconButton(
                        onClick = onIncrement,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Text("+", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedTextField(
                    value = priceText,
                    onValueChange = { value ->
                        priceText = value
                        value.toDoubleOrNull()?.let { onUnitPriceChange(it) }
                    },
                    label = { Text("Đơn giá") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = expiryText,
                    onValueChange = { value ->
                        expiryText = value
                        onExpiryChange(value)
                    },
                    label = { Text("HSD (YYYY-MM-DD)") },
                    placeholder = { Text("2027-12-31") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = String.format(Locale.getDefault(), "%,.0f đ", item.lineTotal),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun ProductPickerDialog(
    products: List<ProductResponse>,
    onDismiss: () -> Unit,
    onSelectProduct: (ProductResponse) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }

    val filteredProducts = remember(products, searchQuery) {
        if (searchQuery.isBlank()) products
        else products.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.sku.contains(searchQuery, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chọn sản phẩm nhập kho", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Tìm theo tên hoặc SKU...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (filteredProducts.isEmpty()) {
                    Text(
                        text = "Không tìm thấy sản phẩm phù hợp",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredProducts, key = { it.id }) { product ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectProduct(product) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = product.name,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "SKU: ${product.sku} • Tồn: ${product.stock}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = product.priceFormatted,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Đóng")
            }
        }
    )
}
