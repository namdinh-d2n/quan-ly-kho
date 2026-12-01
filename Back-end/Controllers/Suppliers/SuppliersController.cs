using System.Collections.Generic;
using System.Linq;
using System.Threading.Tasks;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using SupermarketAPI.Dbcontext;
using SupermarketAPI.DTOs.Product;
using SupermarketAPI.DTOs.Supplier;

namespace SupermarketAPI.Controllers.Suppliers
{
    [ApiController]
    [Route("api/v1/suppliers")]
    [Authorize]
    public class SuppliersController : ControllerBase
    {
        private readonly MegaMartInventoryDbContext _context;

        public SuppliersController(MegaMartInventoryDbContext context)
        {
            _context = context;
        }

        /// <summary>
        /// ST-3.01.3: Lấy danh sách nhà cung cấp
        /// </summary>
        [HttpGet]
        public async Task<IActionResult> GetSuppliers([FromQuery] string? search = null)
        {
            var query = _context.Suppliers.AsNoTracking();

            if (!string.IsNullOrWhiteSpace(search))
            {
                var keyword = search.Trim();
                query = query.Where(s =>
                    s.SupplierName.Contains(keyword) ||
                    (s.ContactName != null && s.ContactName.Contains(keyword)) ||
                    (s.Phone != null && s.Phone.Contains(keyword)));
            }

            var suppliers = await query
                .OrderBy(s => s.SupplierName)
                .Select(s => new SupplierResponse
                {
                    SupplierId = s.SupplierId,
                    SupplierName = s.SupplierName,
                    ContactName = s.ContactName,
                    Phone = s.Phone,
                    Address = s.Address
                })
                .ToListAsync();

            return Ok(ApiResponse<List<SupplierResponse>>.SuccessResult(
                suppliers,
                "Lấy danh sách nhà cung cấp thành công!"
            ));
        }
    }
}
