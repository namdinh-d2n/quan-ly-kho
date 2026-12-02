package appmobile.example.quan_ly_kho.ui.features.product

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import appmobile.example.quan_ly_kho.data.model.product.ProductResponse
import appmobile.example.quan_ly_kho.data.remote.RetrofitClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface ProductListUiState {
    object Loading : ProductListUiState
    data class Success(val products: List<ProductResponse>) : ProductListUiState
    data class Error(val message: String) : ProductListUiState
}

class ProductListViewModel : ViewModel() {

    private val _uiState = MutableStateFlow<ProductListUiState>(ProductListUiState.Loading)
    val uiState: StateFlow<ProductListUiState> = _uiState

    init {
        fetchProducts()
    }

    fun fetchProducts(searchQuery: String? = null) {
        viewModelScope.launch {
            _uiState.value = ProductListUiState.Loading
            try {
                val query = searchQuery?.takeIf { it.isNotBlank() }
                val response = RetrofitClient.apiService.getProducts(search = query)

                if (response.isSuccessful && response.body()?.success == true) {
                    val productList = response.body()?.data?.items ?: emptyList()
                    _uiState.value = ProductListUiState.Success(productList)
                } else {
                    val errorMsg = response.body()?.message ?: "Không thể tải danh sách sản phẩm"
                    _uiState.value = ProductListUiState.Error(errorMsg)
                }
            } catch (e: Exception) {
                _uiState.value = ProductListUiState.Error("Lỗi kết nối: ${e.localizedMessage}")
            }
        }
    }
    fun searchProductByBarcode(
        code: String,
        onFound: (Int) -> Unit,       // Trả về productId để điều hướng sang trang chi tiết
        onNotFound: (String) -> Unit  // Hiển thị thông báo nếu không tìm thấy
    ) {
        val cleanCode = code.trim()
        if (cleanCode.isEmpty()) {
            onNotFound("Mã vạch không hợp lệ.")
            return
        }

        viewModelScope.launch {
            try {
                val response = RetrofitClient.apiService.getProductByBarcode(cleanCode)
                if (response.isSuccessful && response.body() != null) {
                    val product = response.body()!!
                    onFound(product.id) // Đổi .id theo tên trường khóa chính trong model của bạn
                } else if (response.code() == 404) {
                    onNotFound("Không tìm thấy sản phẩm có mã: $cleanCode")
                } else {
                    onNotFound("Lỗi hệ thống (${response.code()})")
                }
            } catch (e: Exception) {
                onNotFound("Không thể kết nối máy chủ: ${e.message}")
            }
        }
    }
}