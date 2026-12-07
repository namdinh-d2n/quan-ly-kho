
package appmobile.example.quan_ly_kho

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider

import androidx.test.ext.junit.runners.AndroidJUnit4

import appmobile.example.quan_ly_kho.ui.features.product.ProductListViewModel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class BarcodeSearchAutomationTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    // Đăng nhập và mở màn hình Danh sách sản phẩm
    private fun loginAndOpenProductList() {

        // Bước 1: Kiểm tra màn hình đăng nhập
        val isLoginScreen =
            composeTestRule
                .onAllNodesWithText("Số điện thoại / Email")
                .fetchSemanticsNodes()
                .isNotEmpty()

        // Bước 2: Đăng nhập nếu chưa đăng nhập
        if (isLoginScreen) {

            composeTestRule
                .onNodeWithText("Số điện thoại / Email")
                .performTextInput("thuy.tran@megamart.vn")

            composeTestRule
                .onNodeWithText("Mật khẩu")
                .performTextInput("123")

            composeTestRule
                .onNodeWithText("ĐĂNG NHẬP")
                .performClick()
        }

        // Bước 3: Chờ màn hình sản phẩm xuất hiện
        composeTestRule.waitUntil(timeoutMillis = 20000) {

            composeTestRule
                .onAllNodesWithTag("btn_scan_search")
                .fetchSemanticsNodes()
                .isNotEmpty() ||

                    composeTestRule
                        .onAllNodesWithText(
                            "Sản phẩm",
                            substring = true,
                            ignoreCase = true,
                            useUnmergedTree = true
                        )
                        .fetchSemanticsNodes()
                        .isNotEmpty()
        }

        // Bước 4: Kiểm tra đã ở màn hình Danh sách sản phẩm chưa
        val alreadyProductScreen =
            composeTestRule
                .onAllNodesWithTag("btn_scan_search")
                .fetchSemanticsNodes()
                .isNotEmpty()

        // Bước 5: Điều hướng đến Danh sách sản phẩm nếu cần
        if (!alreadyProductScreen) {

            composeTestRule
                .onAllNodesWithText(
                    "Sản phẩm",
                    substring = true,
                    ignoreCase = true,
                    useUnmergedTree = true
                )
                .onFirst()
                .performClick()
        }

        // Bước 6: Chờ màn hình Danh sách sản phẩm
        composeTestRule.waitUntil(timeoutMillis = 15000) {

            composeTestRule
                .onAllNodesWithTag("btn_scan_search")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    // Lấy ViewModel để kiểm tra chức năng tìm kiếm
    private fun getProductViewModel(): ProductListViewModel {

        lateinit var productViewModel: ProductListViewModel

        composeTestRule.runOnUiThread {
            productViewModel =
                ViewModelProvider(composeTestRule.activity)
                    .get(ProductListViewModel::class.java)
        }

        return productViewModel
    }

    // =========================================
    // AT_US204_004: TÌM KIẾM THÀNH CÔNG BẰNG BARCODE
    // =========================================

    @Test
    fun AT_US204_004_searchProductByValidBarcode() {

        loginAndOpenProductList()

        val productViewModel = getProductViewModel()

        val latch = CountDownLatch(1)
        val foundProductId = AtomicInteger(-1)
        val errorMessage = AtomicReference<String?>(null)

        // Bước 1: Gửi Barcode hợp lệ đến ViewModel
        productViewModel.searchProductByBarcode(
            code = "8934561230002",

            onFound = { productId ->
                foundProductId.set(productId)
                latch.countDown()
            },

            onNotFound = { message ->
                errorMessage.set(message)
                latch.countDown()
            }
        )

        // Bước 2: Chờ API trả kết quả
        assertTrue(
            "Không nhận được kết quả từ API trong thời gian chờ",
            latch.await(30, TimeUnit.SECONDS)
        )

        // Bước 3: Kiểm tra tìm thấy sản phẩm ID 2
        assertEquals(
            "ID sản phẩm trả về không chính xác",
            2,
            foundProductId.get()
        )

        // Bước 4: Kiểm tra không có thông báo lỗi
        assertEquals(
            null,
            errorMessage.get()
        )
    }

    // =========================================
    // AT_US204_005: BARCODE KHÔNG TỒN TẠI
    // =========================================

    @Test
    fun AT_US204_005_searchProductByInvalidBarcode() {

        loginAndOpenProductList()

        val productViewModel = getProductViewModel()

        val latch = CountDownLatch(1)
        val foundProductId = AtomicInteger(-1)
        val errorMessage = AtomicReference<String?>(null)

        // Bước 1: Gửi Barcode không tồn tại
        productViewModel.searchProductByBarcode(
            code = "9902049999999",

            onFound = { productId ->
                foundProductId.set(productId)
                latch.countDown()
            },

            onNotFound = { message ->
                errorMessage.set(message)
                latch.countDown()
            }
        )

        // Bước 2: Chờ API trả kết quả
        assertTrue(
            "Không nhận được kết quả từ API trong thời gian chờ",
            latch.await(30, TimeUnit.SECONDS)
        )

        // Bước 3: Kiểm tra không tìm thấy sản phẩm
        assertEquals(
            "Không được trả về ID sản phẩm khi Barcode không tồn tại",
            -1,
            foundProductId.get()
        )

        // Bước 4: Kiểm tra thông báo lỗi
        assertTrue(
            "Thông báo không tìm thấy sản phẩm không chính xác",
            errorMessage.get()
                ?.contains("Không tìm thấy sản phẩm có mã:") == true
        )
    }
}
