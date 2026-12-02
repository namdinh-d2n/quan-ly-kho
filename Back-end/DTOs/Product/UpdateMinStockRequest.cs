using System.ComponentModel.DataAnnotations;

namespace SupermarketAPI.DTOs.Product
{
    public class UpdateMinStockRequest
    {
        [Required(ErrorMessage = "Mức tồn kho tối thiểu là bắt buộc")]
        [Range(0, int.MaxValue, ErrorMessage = "Mức tồn kho tối thiểu phải là số nguyên không âm (>= 0)")]
        public int? MinStock { get; set; }
    }
}
