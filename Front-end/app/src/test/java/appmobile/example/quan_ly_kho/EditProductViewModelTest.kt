package appmobile.example.quan_ly_kho

import appmobile.example.quan_ly_kho.data.model.product.ProductResponse
import appmobile.example.quan_ly_kho.ui.features.product.EditProductViewModel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditProductViewModelTest {

    private val sampleProduct = ProductResponse(
        id = 1,
        name = "Sữa tươi Vinamilk",
        sku = "SKU-VNM-001",
        categoryId = 1,
        price = 25000.0,
        stock = 15,
        minStock = 5
    )

    @Test
    fun clientValidation_blocksNegativeAndSpecialCharacters() {
        val viewModel = EditProductViewModel()
        viewModel.setProduct(sampleProduct)

        viewModel.onMinStockInputChange("-5")
        assertNotNull(viewModel.validationError.value)
        assertFalse(viewModel.isSaveEnabled())

        viewModel.onMinStockInputChange("12a")
        assertNotNull(viewModel.validationError.value)
        assertFalse(viewModel.isSaveEnabled())

        viewModel.onMinStockInputChange("12.5")
        assertNotNull(viewModel.validationError.value)
        assertFalse(viewModel.isSaveEnabled())

        viewModel.onMinStockInputChange("")
        assertNotNull(viewModel.validationError.value)
        assertFalse(viewModel.isSaveEnabled())

        viewModel.onMinStockInputChange("20")
        assertNull(viewModel.validationError.value)
        assertTrue(viewModel.isSaveEnabled())
    }
}
