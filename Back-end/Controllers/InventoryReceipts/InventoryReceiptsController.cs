using System;
using System.Collections.Generic;
using System.Linq;
using System.Security.Claims;
using System.Threading.Tasks;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using SupermarketAPI.Dbcontext;
using SupermarketAPI.DTOs.InventoryReceipt;
using SupermarketAPI.DTOs.Product;
using SupermarketAPI.Models;
using SupermarketAPI.Services;

namespace SupermarketAPI.Controllers.InventoryReceipts
{
    [ApiController]
    [Route("api/v1/inventory-receipts")]
    [Authorize]
    public class InventoryReceiptsController : ControllerBase
    {
        private readonly MegaMartInventoryDbContext _context;
        private readonly IReceiptCodeGeneratorService _codeGenerator;

        public InventoryReceiptsController(
            MegaMartInventoryDbContext context,
            IReceiptCodeGeneratorService codeGenerator)
        {
            _context = context;
            _codeGenerator = codeGenerator;
        }

        /// <summary>
        /// ST-3.01.4: Tạo phiếu nhập/xuất kho ở trạng thái PENDING (Chờ duyệt), chưa tác động tồn kho thực tế.
        /// </summary>
        [HttpPost]
        public async Task<IActionResult> CreateReceipt([FromBody] CreateInventoryReceiptRequest dto)
        {
            if (!ModelState.IsValid)
            {
                var validationErrors = ModelState
                    .Where(x => x.Value?.Errors.Count > 0)
                    .Select(x => new
                    {
                        field = x.Key,
                        message = x.Value?.Errors.FirstOrDefault()?.ErrorMessage
                    });

                return BadRequest(ApiResponse<object>.ErrorResult(
                    "Dữ liệu nhập vào không hợp lệ!",
                    validationErrors,
                    400
                ));
            }

            var userIdClaim = User?.FindFirst(ClaimTypes.NameIdentifier)?.Value
                           ?? User?.FindFirst("nameid")?.Value
                           ?? User?.FindFirst("sub")?.Value;

            if (string.IsNullOrEmpty(userIdClaim) || !int.TryParse(userIdClaim, out int currentUserId))
            {
                return Unauthorized(ApiResponse<object>.ErrorResult(
                    "Token không hợp lệ hoặc không xác định được người tạo phiếu!", null, 401
                ));
            }

            var userExists = await _context.Users.AnyAsync(u => u.UserId == currentUserId && u.Status);
            if (!userExists)
            {
                return Unauthorized(ApiResponse<object>.ErrorResult(
                    "Tài khoản người tạo không tồn tại hoặc đã bị khóa!", null, 401
                ));
            }

            var receiptType = dto.ReceiptType.Trim().ToUpperInvariant();
            if (receiptType != "INBOUND" && receiptType != "OUTBOUND")
            {
                return BadRequest(ApiResponse<object>.ErrorResult(
                    "Loại phiếu không hợp lệ! Chỉ chấp nhận INBOUND hoặc OUTBOUND.", null, 400
                ));
            }

            string? supplierName = null;
            if (receiptType == "INBOUND")
            {
                if (!dto.SupplierId.HasValue || dto.SupplierId.Value <= 0)
                {
                    return BadRequest(ApiResponse<object>.ErrorResult(
                        "Vui lòng chọn nhà cung cấp cho phiếu nhập kho!", null, 400
                    ));
                }

                var supplier = await _context.Suppliers
                    .AsNoTracking()
                    .FirstOrDefaultAsync(s => s.SupplierId == dto.SupplierId.Value);

                if (supplier == null)
                {
                    return BadRequest(ApiResponse<object>.ErrorResult(
                        $"Nhà cung cấp với ID {dto.SupplierId.Value} không tồn tại!", null, 400
                    ));
                }

                supplierName = supplier.SupplierName;
            }
            else if (dto.SupplierId.HasValue && dto.SupplierId.Value > 0)
            {
                var supplier = await _context.Suppliers
                    .AsNoTracking()
                    .FirstOrDefaultAsync(s => s.SupplierId == dto.SupplierId.Value);

                if (supplier == null)
                {
                    return BadRequest(ApiResponse<object>.ErrorResult(
                        $"Nhà cung cấp với ID {dto.SupplierId.Value} không tồn tại!", null, 400
                    ));
                }

                supplierName = supplier.SupplierName;
            }

            var detailEntities = new List<ReceiptDetail>();
            foreach (var item in dto.Details)
            {
                Models.Product? product = null;

                if (item.ProductId > 0)
                {
                    product = await _context.Products
                        .AsNoTracking()
                        .FirstOrDefaultAsync(p => p.ProductId == item.ProductId && p.Status);
                }
                else if (!string.IsNullOrWhiteSpace(item.Sku))
                {
                    var normalizedSku = item.Sku.Trim();
                    product = await _context.Products
                        .AsNoTracking()
                        .FirstOrDefaultAsync(p => p.Sku == normalizedSku && p.Status);
                }

                if (product == null)
                {
                    return BadRequest(ApiResponse<object>.ErrorResult(
                        $"Sản phẩm (ID: {item.ProductId}, SKU: '{item.Sku}') không tồn tại hoặc đã ngừng kinh doanh!",
                        null,
                        400
                    ));
                }

                if (receiptType == "OUTBOUND" && item.Quantity > product.StockQuantity)
                {
                    return BadRequest(ApiResponse<object>.ErrorResult(
                        $"Sản phẩm '{product.ProductName}' (SKU: {product.Sku}) chỉ còn {product.StockQuantity} trong kho, không đủ để xuất {item.Quantity}!",
                        null,
                        400
                    ));
                }

                detailEntities.Add(new ReceiptDetail
                {
                    ProductId = product.ProductId,
                    Sku = product.Sku,
                    ProductName = product.ProductName,
                    Quantity = item.Quantity,
                    UnitPrice = item.UnitPrice ?? (receiptType == "INBOUND" ? product.ImportPrice : product.SellingPrice),
                    ExpiryDate = item.ExpiryDate,
                    AvailableStock = product.StockQuantity
                });
            }

            var now = DateTime.Now;
            var receiptCode = await _codeGenerator.GenerateReceiptCodeAsync(receiptType, now);

            var receipt = new InventoryReceipt
            {
                ReceiptCode = receiptCode,
                ReceiptType = receiptType,
                Status = "PENDING",
                SupplierId = dto.SupplierId,
                DestinationLocation = string.IsNullOrWhiteSpace(dto.DestinationLocation) ? null : dto.DestinationLocation.Trim(),
                CreatedBy = currentUserId,
                Note = string.IsNullOrWhiteSpace(dto.Note) ? null : dto.Note.Trim(),
                TotalItems = detailEntities.Count,
                TotalQuantity = detailEntities.Sum(d => d.Quantity),
                CreatedAt = now,
                UpdatedAt = now,
                ReceiptDetails = detailEntities
            };

            _context.InventoryReceipts.Add(receipt);
            await _context.SaveChangesAsync();

            var responseDto = new InventoryReceiptResponse
            {
                Id = receipt.Id,
                ReceiptCode = receipt.ReceiptCode,
                ReceiptType = receipt.ReceiptType,
                Status = receipt.Status,
                SupplierId = receipt.SupplierId,
                SupplierName = supplierName,
                DestinationLocation = receipt.DestinationLocation,
                CreatedBy = receipt.CreatedBy,
                Note = receipt.Note,
                TotalItems = receipt.TotalItems,
                TotalQuantity = receipt.TotalQuantity,
                CreatedAt = receipt.CreatedAt,
                UpdatedAt = receipt.UpdatedAt,
                Details = receipt.ReceiptDetails.Select(d => new ReceiptDetailResponse
                {
                    Id = d.Id,
                    ProductId = d.ProductId,
                    Sku = d.Sku,
                    ProductName = d.ProductName,
                    Quantity = d.Quantity,
                    UnitPrice = d.UnitPrice,
                    ExpiryDate = d.ExpiryDate,
                    AvailableStock = d.AvailableStock
                }).ToList()
            };

            return StatusCode(201, ApiResponse<InventoryReceiptResponse>.SuccessResult(
                responseDto,
                "Tạo phiếu kho ở trạng thái PENDING thành công!",
                201
            ));
        }
    }
}
