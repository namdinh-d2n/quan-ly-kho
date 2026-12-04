using System.ComponentModel.DataAnnotations;

namespace SupermarketAPI.DTOs.InventoryReceipt
{
    public class ExportReceiptItemDto
    {
        [Required]
        public int ProductId { get; set; }

        [Range(1, int.MaxValue, ErrorMessage = "Số lượng xuất phải lớn hơn 0")]
        public int Quantity { get; set; }
    }

    public class CreateExportReceiptRequest
    {
        [Required(ErrorMessage = "Vui lòng chọn Khu vực / Quầy kệ nhận hàng")]
        public string DestinationArea { get; set; } = string.Empty;

        public string? Note { get; set; }

        [MinLength(1, ErrorMessage = "Phiếu xuất kho phải có ít nhất 1 mặt hàng")]
        public List<ExportReceiptItemDto> Items { get; set; } = new();
    }
}