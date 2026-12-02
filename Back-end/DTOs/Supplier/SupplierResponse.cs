namespace SupermarketAPI.DTOs.Supplier
{
    public class SupplierResponse
    {
        public int SupplierId { get; set; }
        public string SupplierName { get; set; } = string.Empty;
        public string? ContactName { get; set; }
        public string? Phone { get; set; }
        public string? Address { get; set; }
    }
}
