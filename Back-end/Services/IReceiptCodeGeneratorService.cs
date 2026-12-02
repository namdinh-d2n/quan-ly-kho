using System;
using System.Threading.Tasks;

namespace SupermarketAPI.Services
{
    public interface IReceiptCodeGeneratorService
    {
        /// <summary>
        /// Sinh mã phiếu tự động theo định dạng PNK-YYYYMMDD-XXX (INBOUND) hoặc PXK-YYYYMMDD-XXX (OUTBOUND).
        /// </summary>
        Task<string> GenerateReceiptCodeAsync(string receiptType, DateTime? date = null);
    }
}
