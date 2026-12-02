using System;
using System.Collections.Generic;

namespace SupermarketAPI.DTOs.InventoryReceipt
{
    public class InventoryReceiptResponse
    {
        public long Id { get; set; }
        public string ReceiptCode { get; set; } = string.Empty;
        public string ReceiptType { get; set; } = string.Empty;
        public string Status { get; set; } = string.Empty;
        public int? SupplierId { get; set; }
        public string? SupplierName { get; set; }
        public string? DestinationLocation { get; set; }
        public int CreatedBy { get; set; }
        public string? Note { get; set; }
        public int TotalItems { get; set; }
        public int TotalQuantity { get; set; }
        public DateTime CreatedAt { get; set; }
        public DateTime UpdatedAt { get; set; }
        public List<ReceiptDetailResponse> Details { get; set; } = new();
    }

    public class ReceiptDetailResponse
    {
        public long Id { get; set; }
        public int ProductId { get; set; }
        public string Sku { get; set; } = string.Empty;
        public string ProductName { get; set; } = string.Empty;
        public int Quantity { get; set; }
        public decimal? UnitPrice { get; set; }
        public DateOnly? ExpiryDate { get; set; }
        public int? AvailableStock { get; set; }
    }
}
