package appmobile.example.quan_ly_kho.ui.features.product

import appmobile.example.quan_ly_kho.data.model.product.ProductDetailResponse
import appmobile.example.quan_ly_kho.data.remote.RetrofitClient
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed class ProductDetailUiState {
    object Loading : ProductDetailUiState()
    data class Success(val product: ProductDetailResponse) : ProductDetailUiState()
    data class Error(val message: String) : ProductDetailUiState()
}

class ProductDetailViewModel : ViewModel() {
    private val _uiState = MutableStateFlow<ProductDetailUiState>(ProductDetailUiState.Loading)
    val uiState: StateFlow<ProductDetailUiState> = _uiState

    fun loadProduct(productId: Int) {
        viewModelScope.launch {
            _uiState.value = ProductDetailUiState.Loading
            try {
                val response = RetrofitClient.apiService.getProductById(productId)
                if (response.isSuccessful && response.body() != null) {
                    _uiState.value = ProductDetailUiState.Success(response.body()!!)
                } else {
                    _uiState.value = ProductDetailUiState.Error("Không tìm thấy thông tin sản phẩm (${response.code()})")
                }
            } catch (e: Exception) {
                _uiState.value = ProductDetailUiState.Error("Lỗi kết nối: ${e.message}")
            }
        }
    }
}