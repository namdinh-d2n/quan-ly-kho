package appmobile.example.quan_ly_kho.data.model.supplier

import com.google.gson.annotations.SerializedName

data class SupplierResponse(
    @SerializedName("supplierId") val supplierId: Int,
    @SerializedName("supplierName") val supplierName: String,
    @SerializedName("contactName") val contactName: String? = null,
    @SerializedName("phone") val phone: String? = null,
    @SerializedName("address") val address: String? = null
)
