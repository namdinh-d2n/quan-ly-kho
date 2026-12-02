package appmobile.example.quan_ly_kho

import appmobile.example.quan_ly_kho.data.model.product.ProductResponse
import appmobile.example.quan_ly_kho.data.model.supplier.SupplierResponse
import appmobile.example.quan_ly_kho.ui.features.receipt.CreateInboundReceiptViewModel
import appmobile.example.quan_ly_kho.ui.features.receipt.CreateInboundUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CreateInboundReceiptViewModelTest {

    private val sampleProduct1 = ProductResponse(
        id = 1,
        name = "Sữa tươi Vinamilk 1L",
        sku = "SKU-VNM-001",
        categoryId = 1,
        price = 25000.0,
        stock = 50
    )

    private val sampleProduct2 = ProductResponse(
        id = 2,
        name = "Nước suối Aquafina 500ml",
        sku = "SKU-AQF-002",
        categoryId = 1,
        price = 5000.0,
        stock = 120
    )

    @Test
    fun addOrAccumulateProduct_accumulatesQuantityForSameProduct() {
        val viewModel = CreateInboundReceiptViewModel(autoLoad = false)

        viewModel.addOrAccumulateProduct(sampleProduct1, quantityToAdd = 2)
        viewModel.addOrAccumulateProduct(sampleProduct2, quantityToAdd = 3)
        viewModel.addOrAccumulateProduct(sampleProduct1, quantityToAdd = 5)

        val items = viewModel.selectedItems.value
        assertEquals(2, items.size)

        val item1 = items.first { it.productId == 1 }
        assertEquals(7, item1.quantity)
        assertEquals(25000.0, item1.unitPrice, 0.01)

        val item2 = items.first { it.productId == 2 }
        assertEquals(3, item2.quantity)
    }

    @Test
    fun incrementDecrementAndRemove_updatesItemListCorrectly() {
        val viewModel = CreateInboundReceiptViewModel(autoLoad = false)
        viewModel.addOrAccumulateProduct(sampleProduct1, quantityToAdd = 1)

        viewModel.incrementItemQuantity(1)
        assertEquals(2, viewModel.selectedItems.value.first().quantity)

        viewModel.decrementItemQuantity(1)
        assertEquals(1, viewModel.selectedItems.value.first().quantity)

        // Decrementing when quantity == 1 removes the item
        viewModel.decrementItemQuantity(1)
        assertTrue(viewModel.selectedItems.value.isEmpty())
    }

    @Test
    fun submitInboundReceipt_validatesSupplierAndItems() {
        val viewModel = CreateInboundReceiptViewModel(autoLoad = false)

        viewModel.submitInboundReceipt()
        assertTrue(viewModel.uiState.value is CreateInboundUiState.Error)

        viewModel.clearStatus()
        viewModel.selectSupplier(SupplierResponse(supplierId = 1, supplierName = "Vinamilk"))
        viewModel.submitInboundReceipt()
        assertTrue(viewModel.uiState.value is CreateInboundUiState.Error)
    }
}
