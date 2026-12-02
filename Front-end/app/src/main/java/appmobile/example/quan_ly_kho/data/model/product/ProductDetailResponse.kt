package appmobile.example.quan_ly_kho.data.model.product


data class ProductDetailResponse(
    val id: Int,
    val name: String,
    val sku: String,
    val barcode: String?,
    val categoryName: String?,
    val unit: String?,
    val importPrice: Double?,
    val sellingPrice: Double,
    val stock: Int,
    val minStockLevel: Int,
    val imageUrl: String?,
    val isWarning: Boolean
)