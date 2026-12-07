using System;
using System.Collections.Generic;
using System.Text;
using System.Text.Json;
using Microsoft.AspNetCore.Hosting;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using Microsoft.Extensions.FileProviders;
using SupermarketAPI.Controllers.Products;
using SupermarketAPI.Dbcontext;
using SupermarketAPI.DTOs.Product;
using SupermarketAPI.Models;

namespace SupermarketAPI.Tests.Epic2
{
    public class ProductsSearchByBarcodeUnitTests
    {
        private sealed class FakeWebHostEnvironment : IWebHostEnvironment
        {
            public string EnvironmentName { get; set; } = "Testing";
            public string ApplicationName { get; set; } = "SupermarketAPI";
            public string WebRootPath { get; set; } = Path.GetTempPath();
            public IFileProvider WebRootFileProvider { get; set; } = new NullFileProvider();
            public string ContentRootPath { get; set; } = Path.GetTempPath();
            public IFileProvider ContentRootFileProvider { get; set; } = new NullFileProvider();
        }

        private static MegaMartInventoryDbContext CreateInMemoryContext()
        {
            var options = new DbContextOptionsBuilder<MegaMartInventoryDbContext>()
                .UseInMemoryDatabase(databaseName: Guid.NewGuid().ToString())
                .Options;

            var context = new MegaMartInventoryDbContext(options);

            context.Categories.Add(new Category
            {
                CategoryId = 1,
                CategoryName = "Hóa mỹ phẩm"
            });

            context.Products.AddRange(
                // SP 1: Có đầy đủ thông tin, tồn kho an toàn (15 > 5)
                new Product
                {
                    ProductId = 1,
                    CategoryId = 1,
                    ProductName = "Sữa tắm Dove",
                    Sku = "SKU-DOVE-01",
                    Barcode = "4800888210401",
                    Unit = "Tuýp",
                    ImportPrice = 11000m,
                    SellingPrice = 12000m,
                    StockQuantity = 15,
                    MinStockLevel = 5,
                    ImageUrl = "/uploads/products/dove.jpg",
                    Status = true,
                    CreatedAt = DateTime.UtcNow,
                    UpdatedAt = DateTime.UtcNow
                },
// SP 2: Không có barcode, tồn kho thấp (3 <= 10), Unit = null, Category không tồn tại
// SP 2: Không có barcode, tồn kho thấp (3 <= 10), Unit = null
new Product
{
    ProductId = 2,
    CategoryId = 1,
    ProductName = "Bàn chải đánh răng",
    Sku = "SKU-NO-BARCODE",
    Barcode = null,
    Unit = null,
    ImportPrice = 5000m,
    SellingPrice = 8000m,
    StockQuantity = 3,
    MinStockLevel = 10,
    Status = true,
    CreatedAt = DateTime.UtcNow,
    UpdatedAt = DateTime.UtcNow
},
                // SP 3: Đã ngừng kinh doanh (Status = false)
                new Product
                {
                    ProductId = 3,
                    CategoryId = 1,
                    ProductName = "Sản phẩm ngừng bán",
                    Sku = "SKU-INACTIVE-03",
                    Barcode = "4800888210499",
                    Unit = "Hộp",
                    ImportPrice = 10000m,
                    SellingPrice = 15000m,
                    StockQuantity = 20,
                    MinStockLevel = 5,
                    Status = false,
                    CreatedAt = DateTime.UtcNow,
                    UpdatedAt = DateTime.UtcNow
                }
            );

            context.SaveChanges();
            return context;
        }

        private static ProductsController CreateController(MegaMartInventoryDbContext context)
        {
            return new ProductsController(context, new FakeWebHostEnvironment());
        }

        // =========================================================================
        // NHÓM 1: UNIT TEST CHO API TRA CỨU MÃ VẠCH (GET /api/v1/products/by-barcode)
        // =========================================================================

        [Theory]
        [InlineData("")]
        [InlineData("   ")]
        [InlineData(null!)]
        public async Task UT_2_04_01_GetProductByBarcode_WhenCodeIsNullOrWhitespace_ReturnsBadRequest(string? code)
        {
            // Arrange
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);

            // Act
            var result = await controller.GetProductByBarcode(code!);

            // Assert
            var badRequest = Assert.IsType<BadRequestObjectResult>(result);
            using var json = JsonDocument.Parse(JsonSerializer.Serialize(badRequest.Value));
            Assert.Equal("Mã vạch không được để trống.", json.RootElement.GetProperty("message").GetString());
        }

        [Fact]
        public async Task UT_2_04_02_GetProductByBarcode_WhenBarcodeExists_ReturnsOkWithFullProductDetails()
        {
            // Arrange
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);

            // Act
            var result = await controller.GetProductByBarcode("4800888210401");

            // Assert
            var okResult = Assert.IsType<OkObjectResult>(result);
            using var json = JsonDocument.Parse(JsonSerializer.Serialize(okResult.Value));
            var root = json.RootElement;

            Assert.Equal(1, root.GetProperty("id").GetInt32());
            Assert.Equal("Sữa tắm Dove", root.GetProperty("name").GetString());
            Assert.Equal("SKU-DOVE-01", root.GetProperty("sku").GetString());
            Assert.Equal("4800888210401", root.GetProperty("barcode").GetString());
            Assert.Equal("Hóa mỹ phẩm", root.GetProperty("categoryName").GetString());
            Assert.Equal("Tuýp", root.GetProperty("unit").GetString());
            Assert.Equal(12000m, root.GetProperty("sellingPrice").GetDecimal());
            Assert.Equal(15, root.GetProperty("stock").GetInt32());
            Assert.False(root.GetProperty("isWarning").GetBoolean());
        }

        [Fact]
        public async Task UT_2_04_03_GetProductByBarcode_WhenCodeHasLeadingAndTrailingSpaces_TrimsAndReturnsProduct()
        {
            // Arrange
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);

            // Act
            var result = await controller.GetProductByBarcode("  4800888210401  ");

            // Assert
            var okResult = Assert.IsType<OkObjectResult>(result);
            using var json = JsonDocument.Parse(JsonSerializer.Serialize(okResult.Value));
            Assert.Equal("Sữa tắm Dove", json.RootElement.GetProperty("name").GetString());
        }

        [Fact]
        public async Task UT_2_04_04_GetProductByBarcode_WhenMatchedBySkuWithNullFields_ReturnsFallbackDefaults()
        {
            // Arrange
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);

            // Act: Tìm theo SKU của sản phẩm không có barcode
            var result = await controller.GetProductByBarcode("SKU-NO-BARCODE");

            // Assert
            var okResult = Assert.IsType<OkObjectResult>(result);
            using var json = JsonDocument.Parse(JsonSerializer.Serialize(okResult.Value));
            var root = json.RootElement;

            Assert.Equal(2, root.GetProperty("id").GetInt32());
            Assert.Equal("Bàn chải đánh răng", root.GetProperty("name").GetString());
            Assert.Equal("Hóa mỹ phẩm", root.GetProperty("categoryName").GetString());
            Assert.Equal("Cái", root.GetProperty("unit").GetString());
        }

        [Fact]
        public async Task UT_2_04_05_GetProductByBarcode_WhenStockLessThanOrEqualMinStock_SetsIsWarningTrue()
        {
            // Arrange 
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);

            // Act: SP 2 có StockQuantity = 3 <= MinStockLevel = 10
            var result = await controller.GetProductByBarcode("SKU-NO-BARCODE");

            // Assert
            var okResult = Assert.IsType<OkObjectResult>(result);
            using var json = JsonDocument.Parse(JsonSerializer.Serialize(okResult.Value));
            Assert.True(json.RootElement.GetProperty("isWarning").GetBoolean());
        }

        [Fact]
        public async Task UT_2_04_06_GetProductByBarcode_WhenCodeNotFound_ReturnsNotFound()
        {
            // Arrange
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);
            var unknownCode = "9999999999999";

            // Act
            var result = await controller.GetProductByBarcode(unknownCode);

            // Assert
            var notFound = Assert.IsType<NotFoundObjectResult>(result);
            using var json = JsonDocument.Parse(JsonSerializer.Serialize(notFound.Value));
            Assert.Equal($"Không tìm thấy sản phẩm với mã: {unknownCode}", json.RootElement.GetProperty("message").GetString());
        }

        // =========================================================================
        // NHÓM 2: UNIT TEST CHO TÌM KIẾM MÃ VẠCH TRÊN DANH SÁCH (GET /api/v1/products)
        // =========================================================================

        [Fact]
        public async Task UT_2_04_07_GetProducts_WhenSearchByBarcode_ReturnsOnlyActiveMatchingProducts()
        {
            // Arrange
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);

            // Act: Tìm theo tiền tố "4800888" (khớp cả SP 1 đang bán và SP 3 đã ngừng bán)
            var result = await controller.GetProducts("  4800888  ");

            // Assert
            var okResult = Assert.IsType<OkObjectResult>(result);
            var response = Assert.IsType<ApiResponse<object>>(okResult.Value);
            Assert.True(response.Success);

            using var json = JsonDocument.Parse(JsonSerializer.Serialize(response.Data));
            Assert.Equal(1, json.RootElement.GetProperty("totalItems").GetInt32());

            var firstItem = json.RootElement.GetProperty("items")[0];
            Assert.Equal("4800888210401", firstItem.GetProperty("Barcode").GetString());
        }
    }
}
