package appmobile.example.quan_ly_kho

import android.Manifest
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiSelector
import androidx.test.uiautomator.Until
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test

@FixMethodOrder(org.junit.runners.MethodSorters.NAME_ASCENDING)
class BarcodeScannerAutomationTest {
    private fun pauseForObservation(ms: Long = 1500L) {
        if (ms > 0) Thread.sleep(ms)
    }

    @get:Rule(order = 0)
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    // Tự động cấp quyền Camera để mở được giao diện quét mã vạch (TC-02)
    @get:Rule(order = 1)
    val cameraPermissionRule: GrantPermissionRule =
        GrantPermissionRule.grant(Manifest.permission.CAMERA)

    // Tự động dọn hộp thoại hệ thống trước mỗi test case
    @Before
    fun dismissSystemDialogsIfAny() {
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        val closeButton = device.findObject(UiSelector().textContains("Close app"))
        if (closeButton.exists()) {
            closeButton.click()
        }
    }

    // Bấm vào khung "Thêm ảnh *" và chọn thẳng tấm ảnh đầu tiên có sẵn trong thư mục Downloads
    private fun pickSampleProductImage() {
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

        // 1. Bấm vào khung "Thêm ảnh *" trên màn hình
        composeTestRule.onNodeWithText("Thêm ảnh", substring = true)
            .performScrollTo()
            .performClick()
        pauseForObservation()

        // 2. Chờ cửa sổ Downloads mở lên và bấm thẳng vào ảnh đầu tiên
        device.wait(Until.hasObject(By.pkg("com.google.android.documentsui")), 5000)

        val firstImage = device.findObject(
            UiSelector().resourceId("com.google.android.documentsui:id/icon_thumb").instance(0)
        )
        if (firstImage.exists()) {
            firstImage.click()
        } else {
            // Dự phòng nếu giao diện hiển thị dạng lưới theo tên file
            device.findObject(UiSelector().clickable(true).instance(3)).click()
        }
        pauseForObservation()
    }

    // Hàm dùng chung: Tự kiểm tra trạng thái đăng nhập -> Vào tab Sản phẩm -> Mở form Thêm sản phẩm
    private fun navigateToAddProductScreen() {
        // 1. Chờ tối đa 15s cho đến khi app load xong màn hình Login HOẶC màn hình chính (có tab Sản phẩm)
        composeTestRule.waitUntil(timeoutMillis = 15000) {
            val hasLogin = composeTestRule
                .onAllNodesWithText("ĐĂNG NHẬP", substring = true, ignoreCase = true)
                .fetchSemanticsNodes().isNotEmpty()
            val hasProductTab = composeTestRule
                .onAllNodesWithText("Sản phẩm", substring = true, ignoreCase = true, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
            hasLogin || hasProductTab
        }
        pauseForObservation()

        // 2. Nếu đang ở màn hình Login thì thực hiện đăng nhập
        val isAtLoginScreen = composeTestRule
            .onAllNodesWithText("ĐĂNG NHẬP", substring = true, ignoreCase = true)
            .fetchSemanticsNodes().isNotEmpty()

        if (isAtLoginScreen) {
            composeTestRule.onNodeWithText("Số điện thoại / Email", substring = true)
                .performTextInput("dang.nguyen@megamart.vn")
            pauseForObservation(800L)
            composeTestRule.onNodeWithText("Mật khẩu", substring = true)
                .performTextInput("123")
            pauseForObservation(800L)

            androidx.test.espresso.Espresso.closeSoftKeyboard()
            pauseForObservation(500L)

            composeTestRule.onNode(
                hasText("ĐĂNG NHẬP", ignoreCase = true) and hasClickAction()
            ).performClick()
        }

        // 3. Chờ vào được màn hình chính và bấm vào tab Sản phẩm
        composeTestRule.waitUntil(timeoutMillis = 15000) {
            composeTestRule
                .onAllNodesWithText("Sản phẩm", substring = true, ignoreCase = true, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        pauseForObservation()

        composeTestRule.onAllNodesWithText("Sản phẩm", substring = true, ignoreCase = true, useUnmergedTree = true)
            .onFirst()
            .performClick()
        pauseForObservation()

        // 4. Chờ nút (+) "Add Product" xuất hiện và bấm vào
        composeTestRule.waitUntil(timeoutMillis = 15000) {
            composeTestRule
                .onAllNodesWithContentDescription("Add Product", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithContentDescription("Add Product", useUnmergedTree = true)
            .performClick()

        // 5. Chờ form Thêm sản phẩm hiển thị xong
        composeTestRule.waitUntil(timeoutMillis = 10000) {
            composeTestRule
                .onAllNodesWithTag("input_ten_sp")
                .fetchSemanticsNodes().isNotEmpty()
        }
        pauseForObservation()
    }

    // Hàm phụ trợ: Gõ chữ chính xác vào OutlinedTextField bên trong CustomInputField
    private fun typeIntoCustomField(tag: String, text: String) {
        composeTestRule.onNode(hasParent(hasTestTag(tag)) and hasSetTextAction())
            .performScrollTo()
            .performTextInput(text)
        pauseForObservation(900L)
    }

    // =========================================================================
    // PHẦN 1: KIỂM THỬ GIAO DIỆN QUÉT MÃ VẠCH
    // Kỳ vọng: PASS (Màu xanh)
    // =========================================================================

    @Test
    fun tc09_openBarcodeScanner_andCloseSafely() {
        navigateToAddProductScreen()

        // 1. Bấm vào nút quét mã vạch (testTag = "btn_scan_barcode" trong AddProductScreen)
        composeTestRule.onNodeWithTag("btn_scan_barcode")
            .performScrollTo()
            .performClick()
        pauseForObservation(2000L)

        // 2. Xác nhận màn hình Camera quét mã đã hiển thị
        composeTestRule.onNodeWithText("Đưa mã vạch vào trung tâm khung hình.", substring = true)
            .assertIsDisplayed()

        // 3. Bấm nút "(x) Đóng" qua testTag = "btn_close_scanner" trong BarcodeScannerDialog
        composeTestRule.onNodeWithTag("btn_close_scanner")
            .performClick()
        pauseForObservation()

        // 4. Xác nhận đã đóng camera và quay lại form Thêm sản phẩm an toàn
        composeTestRule.onNodeWithTag("input_barcode").assertExists()
    }

    // =========================================================================
    // PHẦN 2: KIỂM THỬ BUG VALIDATION BARCODE (Khớp TC-05, TC-06, TC-07 trong Excel)
    // Kỳ vọng: FAIL (Màu đỏ) khi chưa fix -> PASS (Màu xanh)
    // =========================================================================

    private fun fillRequiredFields(skuCode: String, productName: String = "Sản Phẩm Auto Test") {
        pickSampleProductImage()
        typeIntoCustomField("input_ten_sp", productName)

        composeTestRule.onNodeWithTag("dropdown_danh_muc")
            .performScrollTo()
            .performClick()
        pauseForObservation(1000L)
        composeTestRule.onAllNodesWithText("Đồ uống & Giải khát", substring = true, ignoreCase = true, useUnmergedTree = true)
            .onFirst()
            .performClick()
        pauseForObservation(800L)

        typeIntoCustomField("input_dvt", "Hộp")
        typeIntoCustomField("input_sku", skuCode)
        typeIntoCustomField("input_gia_nhap", "10000")
        typeIntoCustomField("input_gia_ban", "25000")
    }

    @Test
    fun tc05_barcodeWithVietnameseAccents_showsValidationError() {
        navigateToAddProductScreen()
        fillRequiredFields("SKU-AUTO-TC05")

        // Dữ liệu khớp TC-05 trong Excel: "mã vạch 1"
        typeIntoCustomField("input_barcode", "mã vạch 1")

        composeTestRule.onNodeWithText("LƯU SẢN PHẨM").performClick()
        pauseForObservation(2000L)

        // Nghiệm thu: Phải hiện thông báo lỗi bắt đầu bằng "Mã Barcode..."
        composeTestRule.onNodeWithText("Mã Barcode", substring = true, ignoreCase = true)
            .assertIsDisplayed()
    }

    @Test
    fun tc06_barcodeWithSpaces_showsValidationError() {
        navigateToAddProductScreen()
        fillRequiredFields("SKU-AUTO-TC06")

        // Dữ liệu khớp TC-06 trong Excel: "893 456 789"
        typeIntoCustomField("input_barcode", "893 456 789")

        composeTestRule.onNodeWithText("LƯU SẢN PHẨM").performClick()
        pauseForObservation(2000L)

        composeTestRule.onNodeWithText("Mã Barcode", substring = true, ignoreCase = true)
            .assertIsDisplayed()
    }

    @Test
    fun tc07_barcodeWithSpecialChars_showsValidationError() {
        navigateToAddProductScreen()
        fillRequiredFields("SKU-AUTO-TC07")

        // Dữ liệu khớp TC-07 trong Excel: "<script>@#"
        typeIntoCustomField("input_barcode", "<script>@#")

        composeTestRule.onNodeWithText("LƯU SẢN PHẨM").performClick()
        pauseForObservation(2000L)

        composeTestRule.onNodeWithText("Mã Barcode", substring = true, ignoreCase = true)
            .assertIsDisplayed()
    }

    // =========================================================================
    // PHẦN 3: QUÉT MÃ VẠCH TRỰC TIẾP QUA CAMERA (VIRTUAL SCENE) & LƯU DB
    // HAPPY PATH - Khớp TC-04 & TC-11 trong Excel
    // Kỳ vọng: PASS (Màu xanh)
    // =========================================================================

    @Test
    fun tc04_11_12_scanBarcodeFromVirtualScene_andSaveToDb() {
        navigateToAddProductScreen()

        // Tạo mã SKU và Tên SP duy nhất để không bị trùng khi chạy lại nhiều lần
        val uniqueSuffix = System.currentTimeMillis().toString().takeLast(6)
        val uniqueSku = "SKU-$uniqueSuffix"
        val productName = "Sữa Tươi Quét Mã $uniqueSuffix"

        // 1. Chọn ảnh + Điền đầy đủ các trường bắt buộc
        fillRequiredFields(uniqueSku, productName)

        // 2. Mở Camera quét mã vạch từ Virtual Scene
        composeTestRule.onNodeWithTag("btn_scan_barcode")
            .performScrollTo()
            .performClick()
        pauseForObservation(2000L)

        // 3. Chờ CameraX + ML Kit tự động nhận diện mã vạch và đóng Dialog
        composeTestRule.waitUntil(timeoutMillis = 15000) {
            composeTestRule
                .onAllNodesWithTag("btn_close_scanner")
                .fetchSemanticsNodes().isEmpty()
        }
        pauseForObservation(2000L)

        // 4. Nghiệm thu TC-04: Xác nhận ô input_barcode đã tự động được điền dữ liệu (khác rỗng)
        val barcodeNode = composeTestRule
            .onNode(hasParent(hasTestTag("input_barcode")) and hasSetTextAction())
            .fetchSemanticsNode()
        val scannedBarcode = barcodeNode.config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text

        assert(scannedBarcode.isNotBlank()) { "Lỗi TC-04: Camera đã đóng nhưng ô Barcode vẫn trống!" }
        println("==> Mã vạch quét được từ Virtual Scene: $scannedBarcode")

        // 5. Bấm LƯU SẢN PHẨM để đẩy xuống Backend API & SQL Server
        composeTestRule.onNodeWithText("LƯU SẢN PHẨM")
            .assertIsEnabled()
            .performClick()
        pauseForObservation(3000L)

        // 6. Nghiệm thu TC-11: Form Thêm sản phẩm đóng lại và quay về màn hình Danh sách sản phẩm
        composeTestRule.waitUntil(timeoutMillis = 15000) {
            composeTestRule
                .onAllNodesWithContentDescription("Add Product", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        pauseForObservation(1500L)

        // 7. Nghiệm thu vị trí đầu tiên trên danh sách TC-12
        composeTestRule.waitUntil(timeoutMillis = 10000) {
            composeTestRule
                .onAllNodesWithText(productName, substring = true, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }

        // Kiểm tra node chứa tên sản phẩm vừa tạo nằm ở đầu danh sách và đang hiển thị
        val firstMatchedProduct = composeTestRule
            .onAllNodesWithText(productName, substring = true, useUnmergedTree = true)
            .onFirst()
        firstMatchedProduct.assertIsDisplayed()

        // 8. Nhấn vào Card sản phẩm (node cha có hasClickAction) để mở ProductDetailScreen
        composeTestRule
            .onAllNodes(hasText(productName, substring = true) and hasClickAction())
            .onFirst()
            .performClick()
        pauseForObservation(1500L)

        // 9. Chờ màn hình Chi tiết sản phẩm load xong (TopAppBar hiện tiêu đề "Chi tiết sản phẩm")
        composeTestRule.waitUntil(timeoutMillis = 15000) {
            composeTestRule
                .onAllNodesWithText("Chi tiết sản phẩm", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }

        // Chờ API tải xong dữ liệu chi tiết (khối THÔNG TIN CHI TIẾT xuất hiện)
        composeTestRule.waitUntil(timeoutMillis = 15000) {
            composeTestRule
                .onAllNodesWithText("THÔNG TIN CHI TIẾT", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }

        // 10. Cuộn xuống dòng chứa mã Barcode đã quét và xác nhận hiển thị
        composeTestRule
            .onNodeWithText(scannedBarcode, substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        pauseForObservation(2000L)
    }
}