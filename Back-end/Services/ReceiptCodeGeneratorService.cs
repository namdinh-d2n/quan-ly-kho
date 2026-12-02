using System;
using System.Linq;
using System.Threading.Tasks;
using Microsoft.EntityFrameworkCore;
using SupermarketAPI.Dbcontext;

namespace SupermarketAPI.Services
{
    public class ReceiptCodeGeneratorService : IReceiptCodeGeneratorService
    {
        private readonly MegaMartInventoryDbContext _context;

        public ReceiptCodeGeneratorService(MegaMartInventoryDbContext context)
        {
            _context = context;
        }

        public async Task<string> GenerateReceiptCodeAsync(string receiptType, DateTime? date = null)
        {
            var normalizedType = receiptType?.Trim().ToUpperInvariant();
            var prefix = normalizedType switch
            {
                "INBOUND" => "PNK",
                "OUTBOUND" => "PXK",
                _ => throw new ArgumentException("Loại phiếu phải là INBOUND hoặc OUTBOUND.", nameof(receiptType))
            };

            var targetDate = date ?? DateTime.Now;
            var prefixWithDate = $"{prefix}-{targetDate:yyyyMMdd}-";

            var latestCode = await _context.InventoryReceipts
                .AsNoTracking()
                .Where(r => r.ReceiptCode.StartsWith(prefixWithDate))
                .OrderByDescending(r => r.ReceiptCode)
                .Select(r => r.ReceiptCode)
                .FirstOrDefaultAsync();

            var nextSequence = 1;
            if (!string.IsNullOrEmpty(latestCode))
            {
                var suffix = latestCode.Substring(prefixWithDate.Length);
                if (int.TryParse(suffix, out var currentSequence) && currentSequence > 0)
                {
                    nextSequence = currentSequence + 1;
                }
            }

            return $"{prefixWithDate}{nextSequence:D3}";
        }
    }
}
