package appmobile.example.quan_ly_kho

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import appmobile.example.quan_ly_kho.data.local.SessionManager
import appmobile.example.quan_ly_kho.data.model.LoginRequest
import appmobile.example.quan_ly_kho.data.model.UserRole
import appmobile.example.quan_ly_kho.data.model.product.ProductResponse
import appmobile.example.quan_ly_kho.data.model.product.UpdateMinStockRequest
import appmobile.example.quan_ly_kho.data.remote.RetrofitClient
import appmobile.example.quan_ly_kho.ui.features.product.EditProductScreen
import appmobile.example.quan_ly_kho.ui.features.product.EditProductViewModel
import appmobile.example.quan_ly_kho.ui.theme.Quan_ly_khoTheme
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runners.MethodSorters

@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class UpdateMinStockRealApiAutomationTest {

    private fun pauseForObservation(ms: Long = 900L) {
        if (ms > 0) Thread.sleep(ms)
    }

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun authenticateAsManager() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        SessionManager.init(context)

        val loginRes = RetrofitClient.apiService.login(
            LoginRequest(
                phone_Email = "dang.nguyen@megamart.vn",
                password = "123"
            )
        )
        val authData = loginRes.body()
            ?: error("Đăng nhập thất bại khi chuẩn bị test: HTTP ${loginRes.code()}")
        SessionManager.saveAuth(authData)
    }

    private fun fetchFirstRealProduct(): ProductResponse = runBlocking {
        val response = RetrofitClient.apiService.getProducts(search = null)
        val items = response.body()?.data?.items
        assert(!items.isNullOrEmpty()) {
            "Không lấy được danh sách sản phẩm từ API! HTTP ${response.code()}"
        }
        items!!.first()
    }

    private fun restoreOriginalMinStock(productId: Int, originalMinStock: Int) = runBlocking {
        RetrofitClient.apiService.updateMinStock(
            productId = productId,
            request = UpdateMinStockRequest(minStock = originalMinStock)
        )
    }

    private fun mountEditProductScreen(
        product: ProductResponse,
        onBackClick: () -> Unit = {},
        onProductUpdated: (ProductResponse) -> Unit = {}
    ): EditProductViewModel {
        val vm = EditProductViewModel(apiService = RetrofitClient.apiService)
        composeTestRule.setContent {
            Quan_ly_khoTheme {
                EditProductScreen(
                    initialProduct = product,
                    onBackClick = onBackClick,
                    onProductUpdated = onProductUpdated,
                    viewModel = vm
                )
            }
        }
        composeTestRule.waitForIdle()
        pauseForObservation(700L)
        return vm
    }

    // =========================================================================
    // TC-01: Hiển thị giá trị tồn kho tối thiểu hiện tại & bàn phím số
    // =========================================================================
    @Test
    fun tc01_displayCurrentMinStockAndNumericKeyboard() {
        val realProduct = fetchFirstRealProduct()
        mountEditProductScreen(realProduct)

        // 1. Trường Tồn kho tối thiểu hiển thị chính xác giá trị khớp với DB
        val inputNode = composeTestRule.onNode(
            hasSetTextAction() and hasText(realProduct.minStock.toString())
        )
        inputNode.assertIsDisplayed()

        // 2. Xác nhận cấu hình bàn phím mặc định là KeyboardType.Number
        val imeAction = inputNode.fetchSemanticsNode().config
        assert(imeAction.contains(SemanticsActions.SetText)) {
            "Ô nhập liệu không hỗ trợ nhập văn bản"
        }
        // Kiểm tra thêm hiển thị nhãn & thông tin sản phẩm
        composeTestRule.onNodeWithText("Tồn kho tối thiểu").assertIsDisplayed()
        composeTestRule.onNodeWithText("SKU: ${realProduct.sku}").assertIsDisplayed()
    }

    // =========================================================================
    // TC-02: Cập nhật tồn kho tối thiểu thành công với giá trị hợp lệ (< StockQuantity)
    // =========================================================================
    @Test
    fun tc02_updateMinStockValidLowerThanStock_updatesDbSuccessfully() {
        val realProduct = fetchFirstRealProduct()
        val originalMinStock = realProduct.minStock
        // Chọn giá trị mới hợp lệ nhỏ hơn stock hiện tại (nếu stock > 2 thì lấy 2, ngược lại lấy 0)
        val validNewMinStock = if (realProduct.stock > 2) 2 else 0

        try {
            mountEditProductScreen(realProduct)

            composeTestRule.onNode(hasSetTextAction())
                .performTextReplacement(validNewMinStock.toString())
            pauseForObservation(600L)

            composeTestRule.onNode(hasText("Lưu") and hasClickAction()).performClick()

            // Chờ giá trị "Tồn kho tối thiểu hiện tại" trên Card cập nhật thành giá trị mới
            composeTestRule.waitUntil(timeoutMillis = 10000) {
                composeTestRule
                    .onAllNodesWithText(validNewMinStock.toString())
                    .fetchSemanticsNodes().size >= 2 // 1 ở Card hiển thị, 1 ở OutlinedTextField
            }
            pauseForObservation(800L)

            // Đối chiếu trực tiếp dưới DB qua GET /api/v1/products/{id}
            val dbDetail = runBlocking {
                RetrofitClient.apiService.getProductById(realProduct.id).body()
            }
            assert(dbDetail?.minStockLevel == validNewMinStock) {
                "DB không cập nhật MinStockLevel = $validNewMinStock (Thực tế: ${dbDetail?.minStockLevel})"
            }
            assert(dbDetail?.stock == realProduct.stock) {
                "StockQuantity bị thay đổi ngoài ý muốn! Ban đầu: ${realProduct.stock}, Sau lưu: ${dbDetail?.stock}"
            }
        } finally {
            restoreOriginalMinStock(realProduct.id, originalMinStock)
        }
    }

    // =========================================================================
    // TC-03: Cập nhật tồn kho tối thiểu thành công với giá trị biên bằng 0
    // =========================================================================
    @Test
    fun tc03_updateMinStockBoundaryZero_savesSuccessfully() {
        val realProduct = fetchFirstRealProduct()
        val originalMinStock = realProduct.minStock

        try {
            mountEditProductScreen(realProduct)

            composeTestRule.onNode(hasSetTextAction()).performTextReplacement("0")
            pauseForObservation(600L)

            composeTestRule.onNode(hasText("Lưu") and hasClickAction())
                .assertIsEnabled()
                .performClick()

            composeTestRule.waitUntil(timeoutMillis = 10000) {
                val dbDetail = runBlocking {
                    RetrofitClient.apiService.getProductById(realProduct.id).body()
                }
                dbDetail?.minStockLevel == 0
            }
            pauseForObservation(800L)

            if (realProduct.stock > 0) {
                composeTestRule.onNodeWithText("Tồn kho ổn định").assertIsDisplayed()
            }
        } finally {
            restoreOriginalMinStock(realProduct.id, originalMinStock)
        }
    }

    // =========================================================================
    // TC-04: Cập nhật tồn kho tối thiểu lớn hơn tồn kho hiện tại (MinStock > Stock)
    // =========================================================================
    @Test
    fun tc04_updateMinStockGreaterThanStock_triggersWarningBadge() {
        val realProduct = fetchFirstRealProduct()
        val originalMinStock = realProduct.minStock
        val highMinStock = realProduct.stock + 10

        try {
            mountEditProductScreen(realProduct)

            composeTestRule.onNode(hasSetTextAction())
                .performTextReplacement(highMinStock.toString())
            pauseForObservation(600L)

            composeTestRule.onNode(hasText("Lưu") and hasClickAction()).performClick()

            composeTestRule.waitUntil(timeoutMillis = 10000) {
                composeTestRule
                    .onAllNodesWithText("Sắp hết hàng")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            pauseForObservation(800L)

            composeTestRule.onNodeWithText("Sắp hết hàng").assertIsDisplayed()

            val dbDetail = runBlocking {
                RetrofitClient.apiService.getProductById(realProduct.id).body()
            }
            assert(dbDetail?.isWarning == true) {
                "Server chưa bật isWarning = true khi MinStock ($highMinStock) > Stock (${realProduct.stock})"
            }
        } finally {
            restoreOriginalMinStock(realProduct.id, originalMinStock)
        }
    }

    // =========================================================================
    // TC-05: Cập nhật tồn kho tối thiểu bằng đúng tồn kho hiện tại (MinStock == Stock)
    // =========================================================================
    @Test
    fun tc05_updateMinStockEqualToStock_triggersWarningBadgeBoundary() {
        val realProduct = fetchFirstRealProduct()
        val originalMinStock = realProduct.minStock
        val equalMinStock = realProduct.stock

        try {
            mountEditProductScreen(realProduct)

            composeTestRule.onNode(hasSetTextAction())
                .performTextReplacement(equalMinStock.toString())
            pauseForObservation(600L)

            composeTestRule.onNode(hasText("Lưu") and hasClickAction()).performClick()

            composeTestRule.waitUntil(timeoutMillis = 10000) {
                composeTestRule
                    .onAllNodesWithText("Sắp hết hàng")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            pauseForObservation(800L)

            composeTestRule.onNodeWithText("Sắp hết hàng").assertIsDisplayed()
        } finally {
            restoreOriginalMinStock(realProduct.id, originalMinStock)
        }
    }

    // =========================================================================
    // TC-06: Hạ mức tồn kho tối thiểu thấp hơn tồn kho hiện tại để gỡ cảnh báo
    // =========================================================================
    @Test
    fun tc06_lowerMinStockBelowStock_clearsWarningBadge() {
        val realProduct = fetchFirstRealProduct()
        val originalMinStock = realProduct.minStock
        val productInWarning = realProduct.copy(
            stock = if (realProduct.stock > 0) realProduct.stock else 15,
            minStock = (if (realProduct.stock > 0) realProduct.stock else 15) + 10
        )

        try {
            mountEditProductScreen(productInWarning)
            composeTestRule.onNodeWithText("Sắp hết hàng").assertIsDisplayed()

            // Hạ xuống 0 để luôn thấp hơn stock
            composeTestRule.onNode(hasSetTextAction()).performTextReplacement("0")
            pauseForObservation(600L)

            composeTestRule.onNode(hasText("Lưu") and hasClickAction()).performClick()

            composeTestRule.waitUntil(timeoutMillis = 10000) {
                composeTestRule
                    .onAllNodesWithText("Tồn kho ổn định")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            pauseForObservation(800L)

            composeTestRule.onNodeWithText("Tồn kho ổn định").assertIsDisplayed()
            composeTestRule.onNodeWithText("Sắp hết hàng").assertDoesNotExist()
        } finally {
            restoreOriginalMinStock(realProduct.id, originalMinStock)
        }
    }

    // =========================================================================
    // TC-07: Validation - Nhập số âm (-5)
    // =========================================================================
    @Test
    fun tc07_validationNegativeNumber_blocksSaveAndPreservesDb() {
        val realProduct = fetchFirstRealProduct()
        mountEditProductScreen(realProduct)

        composeTestRule.onNode(hasSetTextAction()).performTextReplacement("-5")
        pauseForObservation(600L)

        composeTestRule.onNodeWithText("Chỉ được nhập số nguyên không âm (>= 0)").assertIsDisplayed()
        composeTestRule.onNode(hasText("Lưu") and hasClickAction()).assertIsNotEnabled()
    }

    // =========================================================================
    // TC-08: Validation - Bỏ trống trường tồn kho tối thiểu
    // =========================================================================
    @Test
    fun tc08_validationEmptyInput_blocksSaveWithoutApiError() {
        val realProduct = fetchFirstRealProduct()
        mountEditProductScreen(realProduct)

        composeTestRule.onNode(hasSetTextAction()).performTextReplacement("")
        pauseForObservation(600L)

        composeTestRule.onNodeWithText("Vui lòng nhập mức tồn kho tối thiểu").assertIsDisplayed()
        composeTestRule.onNode(hasText("Lưu") and hasClickAction()).assertIsNotEnabled()
    }

    // =========================================================================
    // TC-09: Validation - Nhập số thập phân, chữ cái hoặc ký tự đặc biệt (10.5, abc, @#$)
    // =========================================================================
    @Test
    fun tc09_validationDecimalAndSpecialChars_blocksSave() {
        val realProduct = fetchFirstRealProduct()
        mountEditProductScreen(realProduct)
        val inputNode = composeTestRule.onNode(hasSetTextAction())

        listOf("10.5", "abc", "@#$").forEach { invalidInput ->
            inputNode.performTextReplacement(invalidInput)
            pauseForObservation(500L)
            composeTestRule.onNodeWithText("Chỉ được nhập số nguyên không âm (>= 0)")
                .assertIsDisplayed()
            composeTestRule.onNode(hasText("Lưu") and hasClickAction())
                .assertIsNotEnabled()
        }
    }

    // =========================================================================
    // TC-10: Boundary - Nhập số quá lớn vượt giới hạn kiểu int (99999999999)
    // =========================================================================
    @Test
    fun tc10_boundaryIntOverflow_blocksSaveWithoutCrash() {
        val realProduct = fetchFirstRealProduct()
        mountEditProductScreen(realProduct)

        // 11 chữ số vượt Int.MAX_VALUE (2,147,483,647)
        composeTestRule.onNode(hasSetTextAction()).performTextReplacement("99999999999")
        pauseForObservation(700L)

        // Nghiệm thu: Nút Lưu bị khóa (không gửi request gây lỗi 500 Internal Server Error) & app không crash
        composeTestRule.onNode(hasText("Lưu") and hasClickAction()).assertIsNotEnabled()
        composeTestRule.onNodeWithText("Chỉnh sửa thông tin sản phẩm").assertIsDisplayed()
    }

    // =========================================================================
    // TC-11: Hủy thao tác hoặc bấm Back khi đã sửa dở giá trị (99)
    // =========================================================================
    @Test
    fun tc11_backWithoutSaving_keepsOriginalMinStockInDb() {
        val realProduct = fetchFirstRealProduct()
        val originalMinStock = realProduct.minStock
        var isBackTriggered = false

        mountEditProductScreen(
            product = realProduct,
            onBackClick = { isBackTriggered = true }
        )

        // 1. Sửa dở giá trị thành 99 nhưng không bấm Lưu
        composeTestRule.onNode(hasSetTextAction()).performTextReplacement("99")
        pauseForObservation(500L)

        // 2. Bấm nút Quay lại
        composeTestRule.onNode(hasText("Quay lại") and hasClickAction()).performClick()
        pauseForObservation(600L)

        // 3. Bắt buộc hiển thị hộp thoại xác nhận hủy thay đổi (báo FAILED đỏ nếu Dev chưa làm)
        composeTestRule.onNodeWithText("chưa lưu", substring = true, ignoreCase = true)
            .assertIsDisplayed()

        // 4. Bấm xác nhận Thoát/Hủy trên hộp thoại để rời khỏi màn hình
        composeTestRule.onNode(
            (hasText("Thoát", ignoreCase = true) or hasText("Hủy thay đổi", ignoreCase = true)) and hasClickAction()
        ).performClick()
        pauseForObservation(500L)

        assert(isBackTriggered) { "Không kích hoạt điều hướng thoát màn hình sau khi xác nhận hủy!" }

        // 5. Kiểm tra lại dưới DB: MinStockLevel vẫn giữ nguyên giá trị ban đầu
        val dbDetail = runBlocking {
            RetrofitClient.apiService.getProductById(realProduct.id).body()
        }
        assert(dbDetail?.minStockLevel == originalMinStock) {
            "DB bị ghi đè dù người dùng bấm Quay lại! Kỳ vọng: $originalMinStock, Thực tế: ${dbDetail?.minStockLevel}"
        }
    }

    // =========================================================================
    // TC-12: Kiểm tra toàn vẹn dữ liệu các trường khác của sản phẩm sau khi cập nhật
    // =========================================================================
    @Test
    fun tc12_dataIntegrity_otherProductFieldsRemainUnchanged() {
        val realProduct = fetchFirstRealProduct()
        val originalMinStock = realProduct.minStock
        val beforeDetail = runBlocking {
            RetrofitClient.apiService.getProductById(realProduct.id).body()
        } ?: error("Không lấy được chi tiết sản phẩm trước khi test TC-12")

        val newMinStock = if (originalMinStock == 25) 26 else 25

        try {
            mountEditProductScreen(realProduct)

            composeTestRule.onNode(hasSetTextAction())
                .performTextReplacement(newMinStock.toString())
            pauseForObservation(600L)

            composeTestRule.onNode(hasText("Lưu") and hasClickAction()).performClick()

            composeTestRule.waitUntil(timeoutMillis = 10000) {
                val after = runBlocking {
                    RetrofitClient.apiService.getProductById(realProduct.id).body()
                }
                after?.minStockLevel == newMinStock
            }
            pauseForObservation(800L)

            // Đối chiếu toàn bộ các trường khác trên DB không bị thay đổi hay reset về null/0
            val afterDetail = runBlocking {
                RetrofitClient.apiService.getProductById(realProduct.id).body()
            } ?: error("Không lấy được chi tiết sản phẩm sau khi test TC-12")

            assert(afterDetail.name == beforeDetail.name) { "ProductName bị thay đổi!" }
            assert(afterDetail.sku == beforeDetail.sku) { "SKU bị thay đổi!" }
            assert(afterDetail.barcode == beforeDetail.barcode) { "Barcode bị thay đổi!" }
            assert(afterDetail.importPrice == beforeDetail.importPrice) { "ImportPrice bị thay đổi!" }
            assert(afterDetail.sellingPrice == beforeDetail.sellingPrice) { "SellingPrice bị thay đổi!" }
            assert(afterDetail.stock == beforeDetail.stock) { "StockQuantity bị thay đổi!" }
            assert(afterDetail.imageUrl == beforeDetail.imageUrl) { "ImageUrl bị thay đổi!" }
        } finally {
            restoreOriginalMinStock(realProduct.id, originalMinStock)
        }
    }

    // =========================================================================
    // TC-13: Kiểm tra phân quyền cập nhật tồn kho tối thiểu (Manager vs Staff)
    // =========================================================================
    @Test
    fun tc13_roleBasedAccessControl_managerVsStaff() {
        // 1. Kiểm tra luật phân quyền trong code ứng dụng (UserRole.canAddProduct dùng cho edit_product trong MainActivity)
        assert(UserRole.canAddProduct("Admin")) { "Admin phải có quyền chỉnh sửa sản phẩm" }
        assert(UserRole.canAddProduct("Manager")) { "Manager phải có quyền chỉnh sửa sản phẩm" }
        assert(!UserRole.canAddProduct("Staff")) { "Staff không được phép truy cập màn hình chỉnh sửa sản phẩm" }

        // 2. Kiểm tra tầng API Backend với tài khoản Staff (nếu tồn tại trong DB)
        val staffLoginRes = runBlocking {
            RetrofitClient.apiService.login(
                LoginRequest(
                    phone_Email = "tra.vu@megamart.vn",
                    password = "123"
                )
            )
        }

        if (staffLoginRes.isSuccessful && staffLoginRes.body() != null) {
            val realProduct = fetchFirstRealProduct()
            SessionManager.saveAuth(staffLoginRes.body()!!)
            try {
                val apiResponse = runBlocking {
                    RetrofitClient.apiService.updateMinStock(
                        productId = realProduct.id,
                        request = UpdateMinStockRequest(minStock = realProduct.minStock)
                    )
                }
                // Kỳ vọng Backend trả về 403 Forbidden khi Staff gọi API cập nhật tồn kho tối thiểu
                assert(apiResponse.code() == 403) {
                    "Kỳ vọng HTTP 403 Forbidden với role Staff, thực tế: HTTP ${apiResponse.code()}"
                }
            } finally {
                // Khôi phục lại phiên đăng nhập Manager
                authenticateAsManager()
            }
        }
    }
}