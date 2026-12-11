package appmobile.example.quan_ly_kho.ui.features.stocktake

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import appmobile.example.quan_ly_kho.data.model.stocktake.CreateStocktakeRequest
import appmobile.example.quan_ly_kho.data.model.stocktake.StocktakeSessionItem
import appmobile.example.quan_ly_kho.data.remote.RetrofitClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import appmobile.example.quan_ly_kho.data.model.UserInfoResponse
data class StaffItem(
    val id: Int,
    val name: String
)

data class CategoryScopeItem(
    val id: Int?,
    val label: String
)

data class CreateStocktakeFormState(
    val code: String = "Tự động tạo",
    val staffOptions: List<StaffItem> = emptyList(),
    val selectedStaff: StaffItem? = null,
    val categoryOptions: List<CategoryScopeItem> = listOf(CategoryScopeItem(null, "Toàn bộ kho")),
    val selectedCategory: CategoryScopeItem = CategoryScopeItem(null, "Toàn bộ kho"),
    val note: String = "",
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val isCreatedSuccess: Boolean = false
)

sealed interface StocktakeListUiState {
    object Loading : StocktakeListUiState
    data class Success(val sessions: List<StocktakeSessionItem>) : StocktakeListUiState
    data class Error(val message: String) : StocktakeListUiState
}

class StocktakeViewModel : ViewModel() {

    private val _listUiState = MutableStateFlow<StocktakeListUiState>(StocktakeListUiState.Loading)
    val listUiState: StateFlow<StocktakeListUiState> = _listUiState

    private val _createFormState = MutableStateFlow(CreateStocktakeFormState())
    val createFormState: StateFlow<CreateStocktakeFormState> = _createFormState

    private var currentStatusFilter: String = "Tất cả"

    init {
        fetchSessions()
    }

    fun fetchSessions(statusLabel: String = currentStatusFilter) {
        currentStatusFilter = statusLabel
        val statusParam = when (statusLabel) {
            "Đang kiểm" -> "Open"
            "Đã chốt" -> "Closed"
            else -> null
        }

        viewModelScope.launch {
            _listUiState.value = StocktakeListUiState.Loading
            try {
                val response = RetrofitClient.apiService.getStocktakeSessions(status = statusParam)
                if (response.isSuccessful && response.body() != null) {
                    _listUiState.value = StocktakeListUiState.Success(response.body()!!)
                } else {
                    val errMsg = response.errorBody()?.string()?.takeIf { it.isNotBlank() }
                        ?: "Không thể tải danh sách kỳ kiểm kho (${response.code()})"
                    _listUiState.value = StocktakeListUiState.Error(errMsg)
                }
            } catch (e: Exception) {
                _listUiState.value =
                    StocktakeListUiState.Error("Lỗi kết nối: ${e.localizedMessage}")
            }
        }
    }

    fun openCreateForm() {
        _createFormState.value = CreateStocktakeFormState(
            code = "Tự động tạo",
            staffOptions = emptyList(),
            selectedStaff = null,
            categoryOptions = listOf(CategoryScopeItem(null, "Toàn bộ kho")),
            selectedCategory = CategoryScopeItem(null, "Toàn bộ kho"),
            note = "",
            isSubmitting = false,
            errorMessage = null,
            isCreatedSuccess = false
        )

        // 1. Lấy mã kỳ kiểm kho tiếp theo
        viewModelScope.launch {
            try {
                val response = RetrofitClient.apiService.getNextStocktakeCode()
                if (response.isSuccessful && response.body() != null) {
                    _createFormState.value = _createFormState.value.copy(
                        code = response.body()!!.code
                    )
                }
            } catch (_: Exception) {
            }
        }

        // 2. Lấy danh sách danh mục sản phẩm cho "Phạm vi kiểm kê"
        viewModelScope.launch {
            try {
                val response = RetrofitClient.apiService.getCategories()
                val rawCategories = response.body()?.data.orEmpty()
                if (response.isSuccessful && rawCategories.isNotEmpty()) {
                    val mappedCategories = rawCategories.map { cat ->
                        CategoryScopeItem(
                            id = cat.categoryId,
                            label = cat.categoryName
                        )
                    }
                    _createFormState.value = _createFormState.value.copy(
                        categoryOptions = listOf(
                            CategoryScopeItem(null, "Toàn bộ kho")
                        ) + mappedCategories
                    )
                }
            } catch (_: Exception) {
            }
        }

        // 3. Lấy danh sách Thủ kho từ API
        viewModelScope.launch {
            try {
                val response = RetrofitClient.apiService.getUsers()
                val rawUsers = response.body()?.data.orEmpty()
                if (response.isSuccessful) {
                    val mappedStaffs = rawUsers
                        .filter { it.status }
                        .map { user ->
                            StaffItem(
                                id = user.userID,
                                name = user.fullName
                            )
                        }
                    _createFormState.value = _createFormState.value.copy(
                        staffOptions = mappedStaffs,
                        selectedStaff = mappedStaffs.firstOrNull()
                    )
                } else {
                    _createFormState.value = _createFormState.value.copy(
                        errorMessage = "Không thể tải danh sách thủ kho (${response.code()})"
                    )
                }
            } catch (e: Exception) {
                _createFormState.value = _createFormState.value.copy(
                    errorMessage = "Lỗi kết nối khi tải danh sách thủ kho: ${e.localizedMessage}"
                )
            }
        }
    } // <-- Đóng hàm openCreateForm() tại đây

    fun onStaffSelected(staff: StaffItem) {
        _createFormState.value = _createFormState.value.copy(selectedStaff = staff)
    }

    fun onCategorySelected(category: CategoryScopeItem) {
        _createFormState.value = _createFormState.value.copy(selectedCategory = category)
    }

    fun onNoteChanged(note: String) {
        _createFormState.value = _createFormState.value.copy(note = note)
    }

    fun submitCreateSession() {
        val current = _createFormState.value
        if (current.isSubmitting) return

        viewModelScope.launch {
            _createFormState.value = current.copy(isSubmitting = true, errorMessage = null)
            try {
                val request = CreateStocktakeRequest(
                    name = null,
                    assignedTo = current.selectedStaff?.id,
                    categoryId = current.selectedCategory.id,
                    note = current.note.trim().ifBlank { null }
                )
                val response = RetrofitClient.apiService.createStocktakeSession(request)
                if (response.isSuccessful) {
                    _createFormState.value = _createFormState.value.copy(
                        isSubmitting = false,
                        isCreatedSuccess = true
                    )
                    fetchSessions(currentStatusFilter)
                } else {
                    val msg = when (response.code()) {
                        403 -> "Bạn không có quyền tạo kỳ kiểm kho (chỉ dành cho Quản lý)."
                        400 -> "Dữ liệu không hợp lệ hoặc không có sản phẩm trong phạm vi kiểm kê."
                        else -> "Không thể tạo kỳ kiểm kho (${response.code()})."
                    }
                    _createFormState.value = _createFormState.value.copy(
                        isSubmitting = false,
                        errorMessage = msg
                    )
                }
            } catch (e: Exception) {
                _createFormState.value = _createFormState.value.copy(
                    isSubmitting = false,
                    errorMessage = "Lỗi kết nối: ${e.localizedMessage}"
                )
            }
        }
    }

    fun consumeSuccessEvent() {
        _createFormState.value = _createFormState.value.copy(isCreatedSuccess = false)
    }

    fun consumeErrorEvent() {
        _createFormState.value = _createFormState.value.copy(errorMessage = null)
    }
}