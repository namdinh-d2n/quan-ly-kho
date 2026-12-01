package appmobile.example.quan_ly_kho.ui.features.product

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import appmobile.example.quan_ly_kho.data.model.product.ProductResponse
import appmobile.example.quan_ly_kho.data.model.product.UpdateMinStockRequest
import appmobile.example.quan_ly_kho.data.remote.ApiService
import appmobile.example.quan_ly_kho.data.remote.RetrofitClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

sealed interface EditProductUiState {
    object Idle : EditProductUiState
    object Loading : EditProductUiState
    data class Success(val message: String, val updatedProduct: ProductResponse) : EditProductUiState
    data class Error(val message: String) : EditProductUiState
}

class EditProductViewModel(
    private val apiService: ApiService = RetrofitClient.apiService
) : ViewModel() {

    private val _uiState = MutableStateFlow<EditProductUiState>(EditProductUiState.Idle)
    val uiState: StateFlow<EditProductUiState> = _uiState.asStateFlow()

    private val _product = MutableStateFlow<ProductResponse?>(null)
    val product: StateFlow<ProductResponse?> = _product.asStateFlow()

    private val _minStockInput = MutableStateFlow("")
    val minStockInput: StateFlow<String> = _minStockInput.asStateFlow()

    private val _validationError = MutableStateFlow<String?>(null)
    val validationError: StateFlow<String?> = _validationError.asStateFlow()

    fun setProduct(product: ProductResponse) {
        _product.value = product
        _minStockInput.value = product.minStock.toString()
        _validationError.value = null
        _uiState.value = EditProductUiState.Idle
    }

    /**
     * ST-2.03.5: Client-side validation chặn số âm, ký tự đặc biệt hoặc dữ liệu không hợp lệ.
     */
    fun onMinStockInputChange(newValue: String) {
        _minStockInput.value = newValue
        _validationError.value = validateMinStock(newValue)
    }

    fun validateMinStock(value: String): String? {
        if (value.isBlank()) {
            return "Vui lòng nhập mức tồn kho tối thiểu"
        }
        if (!value.all { it.isDigit() }) {
            return "Chỉ được nhập số nguyên không âm (>= 0)"
        }
        val parsed = value.toIntOrNull()
        if (parsed == null || parsed < 0) {
            return "Giá trị phải là số nguyên >= 0"
        }
        return null
    }

    fun isSaveEnabled(): Boolean {
        return _product.value != null &&
            _minStockInput.value.isNotBlank() &&
            validateMinStock(_minStockInput.value) == null &&
            _uiState.value !is EditProductUiState.Loading
    }

    /**
     * ST-2.03.6 & ST-2.03.7: Gọi API PUT /api/v1/products/{id}/min-stock và cập nhật state ngay lập tức.
     */
    fun saveMinStock() {
        val currentProduct = _product.value ?: return
        val error = validateMinStock(_minStockInput.value)
        if (error != null) {
            _validationError.value = error
            return
        }

        val newMinStock = _minStockInput.value.toInt()
        viewModelScope.launch {
            _uiState.value = EditProductUiState.Loading
            try {
                val response = apiService.updateMinStock(
                    productId = currentProduct.id,
                    request = UpdateMinStockRequest(minStock = newMinStock)
                )

                if (response.isSuccessful && response.body()?.success == true) {
                    val updated = response.body()?.data
                        ?: currentProduct.copy(minStock = newMinStock)
                    _product.value = updated
                    _minStockInput.value = updated.minStock.toString()
                    _uiState.value = EditProductUiState.Success("Lưu thành công", updated)
                } else {
                    val errorBody = response.errorBody()?.string()
                    val errorMsg = try {
                        if (!errorBody.isNullOrBlank()) {
                            JSONObject(errorBody).optString("message", "Cập nhật thất bại!")
                        } else {
                            response.body()?.message?.ifBlank { null } ?: "Cập nhật thất bại!"
                        }
                    } catch (e: Exception) {
                        "Cập nhật thất bại (HTTP ${response.code()})"
                    }
                    _uiState.value = EditProductUiState.Error(errorMsg)
                }
            } catch (e: Exception) {
                _uiState.value = EditProductUiState.Error(
                    "Lỗi kết nối mạng: ${e.localizedMessage ?: "Không xác định"}"
                )
            }
        }
    }

    fun clearUiState() {
        _uiState.value = EditProductUiState.Idle
    }
}
