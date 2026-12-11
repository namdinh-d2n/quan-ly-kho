using System.Security.Claims;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using SupermarketAPI.Dbcontext;
using SupermarketAPI.Models;
using SupermarketAPI.Models.Auth;

using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using SupermarketAPI.Dbcontext;
using SupermarketAPI.DTOs.StocktakeSession;
using SupermarketAPI.Models;
using System.Security.Claims;



[ApiController]
[Route("api/v1/stocktake-sessions")]
[Authorize]
public class StocktakeSessionsController : ControllerBase
{
    private readonly MegaMartInventoryDbContext _context;

    public StocktakeSessionsController(MegaMartInventoryDbContext context)
    {
        _context = context;
    }

    // 1. Lấy mã kỳ kiểm kho tự động tiếp theo (hiển thị preview trên Form Tạo mới)
    [HttpGet("next-code")]
    public async Task<IActionResult> GetNextCode()
    {
        var code = await GenerateNextCodeAsync();
        return Ok(new { code });
    }

    // 2. Lấy danh sách các kỳ kiểm kho (Hỗ trợ lọc theo status: Open / Closed và tháng/năm)
    [HttpGet]
    public async Task<IActionResult> GetAll([FromQuery] string? status, [FromQuery] int? month, [FromQuery] int? year)
    {
        var query = _context.StocktakeSessions
            .AsNoTracking()
            .Include(s => s.CreatedByNavigation)
            .Include(s => s.AssignedToNavigation)
            .AsQueryable();

        if (!string.IsNullOrWhiteSpace(status))
        {
            query = query.Where(s => s.Status == status);
        }

        if (month.HasValue)
        {
            query = query.Where(s => s.CreatedAt.Month == month.Value);
        }

        if (year.HasValue)
        {
            query = query.Where(s => s.CreatedAt.Year == year.Value);
        }

        var sessions = await query
            .OrderByDescending(s => s.CreatedAt)
            .Select(s => new StocktakeSessionResponseDto
            {
                SessionId = s.SessionId,
                Code = s.Code,
                Name = s.Name,
                Status = s.Status,
                CreatedBy = s.CreatedBy,
                CreatedByName = s.CreatedByNavigation.FullName,
                AssignedTo = s.AssignedTo,
                AssignedToName = s.AssignedToNavigation != null ? s.AssignedToNavigation.FullName : null,
                Note = s.Note,
                CreatedAt = s.CreatedAt,
                CompletedAt = s.CompletedAt,
                TotalItems = s.StocktakeDetails.Count
            })
            .ToListAsync();

        return Ok(sessions);
    }

    // 3. Lấy chi tiết 1 kỳ kiểm kho theo SessionId
    [HttpGet("{id:int}")]
    public async Task<IActionResult> GetById(int id)
    {
        var session = await _context.StocktakeSessions
            .AsNoTracking()
            .Include(s => s.CreatedByNavigation)
            .Include(s => s.AssignedToNavigation)
            .Where(s => s.SessionId == id)
            .Select(s => new StocktakeSessionResponseDto
            {
                SessionId = s.SessionId,
                Code = s.Code,
                Name = s.Name,
                Status = s.Status,
                CreatedBy = s.CreatedBy,
                CreatedByName = s.CreatedByNavigation.FullName,
                AssignedTo = s.AssignedTo,
                AssignedToName = s.AssignedToNavigation != null ? s.AssignedToNavigation.FullName : null,
                Note = s.Note,
                CreatedAt = s.CreatedAt,
                CompletedAt = s.CompletedAt,
                TotalItems = s.StocktakeDetails.Count
            })
            .FirstOrDefaultAsync();

        if (session == null)
        {
            return NotFound(new { message = "Không tìm thấy kỳ kiểm kho." });
        }

        return Ok(session);
    }

    // 4. Tạo kỳ kiểm kho mới + Snapshot tồn kho hiện tại (Chỉ Quản lý / Admin)
    [HttpPost]
    [Authorize(Roles = "Admin")]
    public async Task<IActionResult> Create([FromBody] CreateStocktakeSessionRequest request)
    {
        var userIdClaim = User.FindFirst("userId")?.Value
                          ?? User.FindFirst(ClaimTypes.NameIdentifier)?.Value;

        if (!int.TryParse(userIdClaim, out var currentUserId))
        {
            return Unauthorized(new { message = "Không xác định được người dùng từ token." });
        }

        if (request.AssignedTo.HasValue)
        {
            var staffExists = await _context.Users.AnyAsync(u => u.UserId == request.AssignedTo.Value);
            if (!staffExists)
            {
                return BadRequest(new { message = "Thủ kho phụ trách không tồn tại." });
            }
        }

        await using var transaction = await _context.Database.BeginTransactionAsync();
        try
        {
            // Lọc danh sách sản phẩm theo phạm vi kiểm kê
            var productsQuery = _context.Products.AsNoTracking().AsQueryable();

            if (request.CategoryId.HasValue)
            {
                productsQuery = productsQuery.Where(p => p.CategoryId == request.CategoryId.Value);
            }

            var products = await productsQuery.ToListAsync();
            if (products.Count == 0)
            {
                return BadRequest(new { message = "Không có sản phẩm nào trong phạm vi kiểm kê đã chọn." });
            }

            var code = await GenerateNextCodeAsync();
            var now = DateTime.Now;

            var session = new StocktakeSession
            {
                Code = code,
                Name = string.IsNullOrWhiteSpace(request.Name) ? $"Kỳ kiểm kho {code}" : request.Name.Trim(),
                Status = "Open",
                CreatedBy = currentUserId,
                AssignedTo = request.AssignedTo,
                Note = request.Note?.Trim(),
                CreatedAt = now
            };

            _context.StocktakeSessions.Add(session);
            await _context.SaveChangesAsync();

            // Snapshot tồn kho lý thuyết tại thời điểm tạo kỳ
            var details = products.Select(p => new StocktakeDetail
            {
                SessionId = session.SessionId,
                ProductId = p.ProductId,
                Sku = p.Sku,
                ProductName = p.ProductName,
                SystemQuantity = p.StockQuantity, // Đổi theo tên cột tồn kho trong Model Product
                ActualQuantity = null,
                Note = null
            }).ToList();

            _context.StocktakeDetails.AddRange(details);
            await _context.SaveChangesAsync();

            await transaction.CommitAsync();

            var createdDto = new StocktakeSessionResponseDto
            {
                SessionId = session.SessionId,
                Code = session.Code,
                Name = session.Name,
                Status = session.Status,
                CreatedBy = session.CreatedBy,
                AssignedTo = session.AssignedTo,
                Note = session.Note,
                CreatedAt = session.CreatedAt,
                TotalItems = details.Count
            };

            return CreatedAtAction(nameof(GetById), new { id = session.SessionId }, createdDto);
        }
        catch (Exception ex)
        {
            await transaction.RollbackAsync();
            return StatusCode(500, new { message = "Lỗi khi tạo kỳ kiểm kho.", detail = ex.Message });
        }
    }

    private async Task<string> GenerateNextCodeAsync()
    {
        var prefix = $"KK-{DateTime.Now:yyyyMMdd}-";
        var existingCodes = await _context.StocktakeSessions
            .Where(s => s.Code.StartsWith(prefix))
            .Select(s => s.Code)
            .ToListAsync();

        var maxNumber = 0;
        foreach (var existingCode in existingCodes)
        {
            var suffix = existingCode.Substring(prefix.Length);
            if (int.TryParse(suffix, out var num) && num > maxNumber)
            {
                maxNumber = num;
            }
        }

        return $"{prefix}{(maxNumber + 1):D2}";
    }

    // Lấy danh sách Thủ kho / Quản lý đang hoạt động
    [HttpGet("managers")]
    public async Task<IActionResult> GetAvailableManagers()
    {
        var managers = await _context.Users
            .AsNoTracking()
            .Where(u => u.Status == true && (u.Role.ToLower() == "manager" ))
            .Select(u => new
            {
                userId = u.UserId,
                fullName = u.FullName,
                role = u.Role,
                status = u.Status
            })
            .ToListAsync();

        return Ok(new
        {
            success = true,
            data = managers
        });
    }
}