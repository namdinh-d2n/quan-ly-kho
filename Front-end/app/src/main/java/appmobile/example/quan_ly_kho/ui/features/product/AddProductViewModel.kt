package appmobile.example.quan_ly_kho.ui.features.product

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import appmobile.example.quan_ly_kho.data.model.category.CategoryResponse
import appmobile.example.quan_ly_kho.data.remote.RetrofitClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileOutputStream

sealed interface AddProductUiState {
    object Idle : AddProductUiState
    object Loading : AddProductUiState
    data class Success(val message: String) : AddProductUiState
    data class Error(val message: String) : AddProductUiState
}

class AddProductViewModel : ViewModel() {
    private val _uiState = MutableStateFlow<AddProductUiState>(AddProductUiState.Idle)
    val uiState: StateFlow<AddProductUiState> = _uiState

    private val _categories = MutableStateFlow<List<CategoryResponse>>(emptyList())
    val categories: StateFlow<List<CategoryResponse>> = _categories

    private val BARCODE_REGEX = Regex("^[a-zA-Z0-9\\-_]+$")

    init {
        fetchCategories()
    }

    fun validateBarcodeFormat(rawBarcode: String): String? {
        val trimmed = rawBarcode.trim()
        if (trimmed.isEmpty()) return null // Bỏ trống là hợp lệ vì trường này không bắt buộc

        return if (!BARCODE_REGEX.matches(trimmed)) {
            "Mã vạch chỉ gồm chữ không dấu, số, dấu '-' hoặc '_' (không khoảng trắng)"
        } else {
            null
        }
    }

    fun fetchCategories() {
        viewModelScope.launch {
            try {
                val response = RetrofitClient.apiService.getCategories()
                if (response.isSuccessful && response.body()?.success == true) {
                    _categories.value = response.body()?.data ?: emptyList()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun createProduct(
        context: Context,
        productName: String,
        categoryId: Int,
        sku: String,
        sellingPrice: String,
        stockQuantity: String,
        minStockLevel: String,
        barcode: String?,
        unit: String?,
        importPrice: String?,
        imageUri: Uri
    ) {
        viewModelScope.launch {
            val trimmedName = productName.trim()
            val trimmedSku = sku.trim()
            val trimmedBarcode = barcode?.trim() ?: ""

            if (!Regex("^[\\p{L}\\p{N}\\s\\-_.,()/%&+]+$").matches(trimmedName)) {
                _uiState.value = AddProductUiState.Error("Tên sản phẩm không được chứa ký tự đặc biệt/thẻ HTML")
                return@launch
            }
            if (!Regex("^[a-zA-Z0-9\\-_]+$").matches(trimmedSku)) {
                _uiState.value = AddProductUiState.Error("Mã SKU chỉ được chứa chữ không dấu, số, và dấu '-'")
                return@launch
            }

            // 1. Kiểm tra định dạng Barcode (Fix TC-15, TC-16, TC-17)
            val barcodeError = validateBarcodeFormat(trimmedBarcode)
            if (barcodeError != null) {
                _uiState.value = AddProductUiState.Error(barcodeError)
                return@launch
            }

            _uiState.value = AddProductUiState.Loading

            try {
                // 2. Chuyển Uri từ Android thành File tạm
                val file = uriToFile(context, imageUri)
                if (file == null) {
                    _uiState.value = AddProductUiState.Error("Không thể đọc file ảnh đã chọn!")
                    return@launch
                }

                // 3. Đóng gói RequestBody & MultipartBody (dùng giá trị đã trim & chuẩn hóa)
                val requestFile = file.asRequestBody("image/*".toMediaTypeOrNull())
                val imagePart = MultipartBody.Part.createFormData("ImageFile", file.name, requestFile)

                val namePart = trimmedName.toRequestBody("text/plain".toMediaTypeOrNull())
                val categoryIdPart = categoryId.toString().toRequestBody("text/plain".toMediaTypeOrNull())
                val skuPart = trimmedSku.toRequestBody("text/plain".toMediaTypeOrNull())
                val sellingPricePart = sellingPrice.trim().toRequestBody("text/plain".toMediaTypeOrNull())
                val stockPart = stockQuantity.trim().ifBlank { "0" }.toRequestBody("text/plain".toMediaTypeOrNull())
                val minStockPart = minStockLevel.trim().ifBlank { "10" }.toRequestBody("text/plain".toMediaTypeOrNull())

                // Chuẩn hóa Barcode: in hoa và chuyển rỗng thành null
                val normalizedBarcode = trimmedBarcode.uppercase().takeIf { it.isNotEmpty() }
                val barcodePart = normalizedBarcode?.toRequestBody("text/plain".toMediaTypeOrNull())

                val unitPart = (unit?.trim()?.ifBlank { "Cái" } ?: "Cái")
                    .toRequestBody("text/plain".toMediaTypeOrNull())
                val importPricePart = importPrice?.trim()?.takeIf { it.isNotBlank() }
                    ?.toRequestBody("text/plain".toMediaTypeOrNull())

                // 4. Gọi API qua Retrofit
                val response = RetrofitClient.apiService.createProduct(
                    productName = namePart,
                    categoryId = categoryIdPart,
                    sku = skuPart,
                    sellingPrice = sellingPricePart,
                    stockQuantity = stockPart,
                    minStockLevel = minStockPart,
                    barcode = barcodePart,
                    unit = unitPart,
                    importPrice = importPricePart,
                    imageFile = imagePart
                )

                if (response.isSuccessful && response.body()?.success == true) {
                    _uiState.value = AddProductUiState.Success(
                        response.body()?.message ?: "Thêm sản phẩm thành công!"
                    )
                } else {
                    val errorMsg = response.body()?.message ?: "Thêm sản phẩm thất bại (${response.code()})"
                    _uiState.value = AddProductUiState.Error(errorMsg)
                }
            } catch (e: Exception) {
                _uiState.value = AddProductUiState.Error("Lỗi kết nối: ${e.localizedMessage}")
            }
        }
    }

    fun resetState() {
        _uiState.value = AddProductUiState.Idle
    }

    private fun uriToFile(context: Context, uri: Uri): File? {
        return try {
            val contentResolver = context.contentResolver
            val inputStream = contentResolver.openInputStream(uri) ?: return null
            val tempFile = File.createTempFile("upload_", ".jpg", context.cacheDir)
            val outputStream = FileOutputStream(tempFile)
            inputStream.copyTo(outputStream)
            inputStream.close()
            outputStream.close()
            tempFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun checkBarcodeDuplicate(
        barcode: String,
        onResult: (exists: Boolean, message: String?) -> Unit
    ) {
        val cleanCode = barcode.trim().uppercase()
        // Không gọi API kiểm tra trùng nếu rỗng hoặc sai định dạng
        if (cleanCode.isEmpty() || validateBarcodeFormat(cleanCode) != null) return

        viewModelScope.launch {
            try {
                val response = RetrofitClient.apiService.checkBarcode(cleanCode)
                if (response.isSuccessful) {
                    val body = response.body()
                    val exists = body?.data?.exists == true
                    onResult(exists, body?.message)
                } else {
                    onResult(false, null)
                }
            } catch (e: Exception) {
                onResult(false, null)
            }
        }
    }
}