package appmobile.example.quan_ly_kho
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.runner.RunWith
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import appmobile.example.quan_ly_kho.ui.features.receipt.CreateOutboundReceiptScreen
import appmobile.example.quan_ly_kho.ui.features.receipt.CreateOutboundReceiptViewModel
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@RunWith(AndroidJUnit4::class)
class ExportReceiptAutomationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var viewModel: CreateOutboundReceiptViewModel

    @Before
    fun setUp() {
        viewModel = CreateOutboundReceiptViewModel()
        viewModel.resetForm()

        composeTestRule.setContent {
            MaterialTheme {
                CreateOutboundReceiptScreen(
                    onBackClick = {},
                    viewModel = viewModel
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    // Hàm thêm sản phẩm phục vụ kiểm thử
    private fun addProduct(
        id: Int,
        name: String,
        sku: String,
        stock: Int,
        quantity: Int
    ) {
        composeTestRule.runOnIdle {
            viewModel.addOrIncrementProduct(
                productId = id,
                productName = name,
                sku = sku,
                unit = "Cái",
                availableStock = stock
            )
            viewModel.updateItemQuantity(id, quantity)
        }

        composeTestRule.waitForIdle()

        composeTestRule
            .onNodeWithTag("input_quantity_$id")
            .performScrollTo()
    }

    // AT_ST303_001: Danh sách sản phẩm trống
    @Test
    fun AT_ST303_001_emptyProductList_disablesSubmit() {
        composeTestRule
            .onNodeWithText("DANH SÁCH SẢN PHẨM:")
            .performScrollTo()

        composeTestRule
            .onNodeWithTag("empty_cart_message")
            .assertExists()

        composeTestRule
            .onNodeWithTag("btn_submit_outbound")
            .assertIsNotEnabled()
    }

    // AT_ST303_002: Số lượng để trống
    @Test
    fun AT_ST303_002_emptyQuantity_showsError() {
        addProduct(2, "Phở bò Vifon", "SKU-VF-002", 400, 1)

        composeTestRule
            .onNodeWithTag("input_quantity_2")
            .performTextClearance()

        composeTestRule.waitForIdle()

        composeTestRule
            .onNodeWithText("Số lượng xuất phải lớn hơn 0!")
            .assertExists()

        composeTestRule
            .onNodeWithTag("btn_submit_outbound")
            .assertIsNotEnabled()
    }

    // AT_ST303_003: Số lượng bằng 0
    @Test
    fun AT_ST303_003_zeroQuantity_showsError() {
        addProduct(2, "Phở bò Vifon", "SKU-VF-002", 400, 1)

        composeTestRule
            .onNodeWithTag("input_quantity_2")
            .performTextClearance()

        composeTestRule
            .onNodeWithTag("input_quantity_2")
            .performTextInput("0")

        composeTestRule.waitForIdle()

        composeTestRule
            .onNodeWithText("Số lượng xuất phải lớn hơn 0!")
            .assertExists()

        composeTestRule
            .onNodeWithTag("btn_submit_outbound")
            .assertIsNotEnabled()
    }

    // AT_ST303_004: Số lượng vượt tồn kho
    @Test
    fun AT_ST303_004_overStock_disablesSubmit() {
        addProduct(
            13,
            "Chảo chống dính đáy từ Sunhouse 26cm",
            "SKU-SH-013",
            40,
            41
        )

        composeTestRule
            .onNodeWithText(
                "Số lượng xuất (41) vượt quá tồn kho khả dụng!"
            )
            .assertExists()

        composeTestRule
            .onNodeWithTag("btn_submit_outbound")
            .assertIsNotEnabled()
    }

    // AT_ST303_005: Số lượng nhỏ hơn tồn kho
    @Test
    fun AT_ST303_005_quantityBelowStock_enablesSubmit() {
        addProduct(
            13,
            "Chảo chống dính đáy từ Sunhouse 26cm",
            "SKU-SH-013",
            40,
            8
        )

        composeTestRule
            .onNodeWithText("Tồn kho khả dụng: 40")
            .assertExists()

        composeTestRule
            .onNodeWithTag("btn_submit_outbound")
            .assertIsEnabled()
    }

    // AT_ST303_006: Số lượng bằng tồn kho
    @Test
    fun AT_ST303_006_quantityEqualStock_enablesSubmit() {
        addProduct(
            14,
            "Bộ 3 hộp nhựa Lock&Lock",
            "SKU-LL-014",
            60,
            60
        )

        composeTestRule
            .onNodeWithText("Tồn kho khả dụng: 60")
            .assertExists()

        composeTestRule
            .onNodeWithTag("btn_submit_outbound")
            .assertIsEnabled()
    }

    // AT_ST303_007: Nhiều sản phẩm hợp lệ
    @Test
    fun AT_ST303_007_multipleValidProducts_enablesSubmit() {
        addProduct(2, "Phở bò Vifon", "SKU-VF-002", 400, 5)

        addProduct(
            13,
            "Chảo chống dính đáy từ Sunhouse 26cm",
            "SKU-SH-013",
            40,
            4
        )

        composeTestRule
            .onNodeWithText("Phở bò Vifon (SKU-VF-002)")
            .assertExists()

        composeTestRule
            .onNodeWithText(
                "Chảo chống dính đáy từ Sunhouse 26cm (SKU-SH-013)"
            )
            .assertExists()

        composeTestRule
            .onNodeWithTag("btn_submit_outbound")
            .assertIsEnabled()
    }

    // AT_ST303_008: Một sản phẩm vượt tồn trong danh sách nhiều sản phẩm
    @Test
    fun AT_ST303_008_oneInvalidProduct_disablesSubmit() {
        addProduct(2, "Phở bò Vifon", "SKU-VF-002", 400, 5)

        addProduct(
            13,
            "Chảo chống dính đáy từ Sunhouse 26cm",
            "SKU-SH-013",
            40,
            41
        )

        composeTestRule
            .onNodeWithText(
                "Số lượng xuất (41) vượt quá tồn kho khả dụng!"
            )
            .assertExists()

        composeTestRule
            .onNodeWithTag("btn_submit_outbound")
            .assertIsNotEnabled()
    }

    // AT_ST303_009: Không thêm sản phẩm có tồn kho bằng 0
    @Test
    fun AT_ST303_009_zeroStockProduct_isNotAdded() {
        composeTestRule.runOnIdle {
            viewModel.addOrIncrementProduct(
                productId = 17,
                productName = "Kẹo dẻo Chupa Chups 90g",
                sku = "SKU-CC-017",
                unit = "Gói",
                availableStock = 0
            )
        }

        composeTestRule.waitForIdle()

        composeTestRule
            .onNodeWithText("DANH SÁCH SẢN PHẨM:")
            .performScrollTo()

        composeTestRule
            .onNodeWithTag("empty_cart_message")
            .assertExists()

        composeTestRule
            .onNodeWithTag("btn_submit_outbound")
            .assertIsNotEnabled()
    }

    // AT_ST303_010: Mở chức năng thêm sản phẩm thủ công
    @Test
    fun AT_ST303_010_manualAddButton_opensDialog() {
        composeTestRule
            .onNodeWithTag("btn_add_manual_product")
            .performScrollTo()
            .performClick()

        composeTestRule.waitForIdle()

        composeTestRule
            .onNodeWithText("Chọn sản phẩm xuất kho")
            .assertExists()

        composeTestRule
            .onNodeWithTag("input_manual_product_search")
            .assertExists()
    }

    // AT_ST303_011: Sửa số lượng vượt tồn về số lượng hợp lệ
    @Test
    fun AT_ST303_011_correctQuantity_clearsError() {
        addProduct(2, "Phở bò Vifon", "SKU-VF-002", 400, 401)

        composeTestRule
            .onNodeWithText(
                "Số lượng xuất (401) vượt quá tồn kho khả dụng!"
            )
            .assertExists()

        composeTestRule.runOnIdle {
            viewModel.updateItemQuantity(2, 8)
        }

        composeTestRule.waitForIdle()

        composeTestRule
            .onNodeWithText(
                "Số lượng xuất (401) vượt quá tồn kho khả dụng!"
            )
            .assertDoesNotExist()

        composeTestRule
            .onNodeWithTag("btn_submit_outbound")
            .assertIsEnabled()
    }
}