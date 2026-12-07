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
using Xunit;
namespace SupermarketAPI.Tests.Epic2
{
    public class ProductsBarcodeUnitTests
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

            // Seed dữ liệu Category & Product mẫu phục vụ test
            context.Categories.Add(new Category
            {
                CategoryId = 1,
                CategoryName = "Hóa mỹ phẩm"
            });

            context.Products.Add(new Product
            {
                ProductId = 1,
                CategoryId = 1,
                ProductName = "Sữa tắm Dove",
                Sku = "SKU-DOVE-01",
                Barcode = "4800888210401",
                Unit = "Tuýp",
                ImportPrice = 11000,
                SellingPrice = 12000,
                StockQuantity = 15,
                MinStockLevel = 5,
                Status = true,
                CreatedAt = DateTime.UtcNow,
                UpdatedAt = DateTime.UtcNow
            });

            context.SaveChanges();
            return context;
        }

        private static ProductsController CreateController(MegaMartInventoryDbContext context)
        {
            return new ProductsController(context, new FakeWebHostEnvironment());
        }

        // =========================================================================
        // NHÓM 1: UNIT TEST CHO API CHECK-BARCODE (ST-2.02.1)
        // =========================================================================

        [Theory]
        [InlineData("")]
        [InlineData("   ")]
        [InlineData(null!)]
        public async Task UT_2_02_01_CheckBarcode_WhenEmptyOrWhitespace_ReturnsBadRequest(string? barcode)
        {
            // Arrange
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);

            // Act
            var result = await controller.CheckBarcode(barcode!);

            // Assert
            var badRequest = Assert.IsType<BadRequestObjectResult>(result);
            var response = Assert.IsType<ApiResponse<object>>(badRequest.Value);
            Assert.False(response.Success);
            Assert.Equal("Mã vạch không được để trống!", response.Message);
        }

        [Fact]
        public async Task UT_2_02_02_CheckBarcode_WhenNotExists_ReturnsOkWithExistsFalse()
        {
            // Arrange
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);

            // Act
            var result = await controller.CheckBarcode("4800888210499");

            // Assert
            var okResult = Assert.IsType<OkObjectResult>(result);
            var response = Assert.IsType<ApiResponse<object>>(okResult.Value);
            Assert.True(response.Success);
            Assert.Equal("Mã vạch hợp lệ!", response.Message);

            using var json = JsonDocument.Parse(JsonSerializer.Serialize(response.Data));
            Assert.False(json.RootElement.GetProperty("exists").GetBoolean());
        }

        [Fact]
        public async Task UT_2_02_03_CheckBarcode_WhenAlreadyExists_ReturnsOkWithExistsTrueAndProductName()
        {
            // Arrange
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);

            // Act
            var result = await controller.CheckBarcode("4800888210401");

            // Assert
            var okResult = Assert.IsType<OkObjectResult>(result);
            var response = Assert.IsType<ApiResponse<object>>(okResult.Value);
            Assert.True(response.Success);

            using var json = JsonDocument.Parse(JsonSerializer.Serialize(response.Data));
            Assert.True(json.RootElement.GetProperty("exists").GetBoolean());
            Assert.Equal("Sữa tắm Dove", json.RootElement.GetProperty("productName").GetString());
        }

        [Fact]
        public async Task UT_2_02_04_CheckBarcode_WhenHasLeadingAndTrailingSpaces_TrimsAndDetectsDuplicate()
        {
            // Arrange
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);

            // Act
            var result = await controller.CheckBarcode("  4800888210401  ");

            // Assert
            var okResult = Assert.IsType<OkObjectResult>(result);
            var response = Assert.IsType<ApiResponse<object>>(okResult.Value);

            using var json = JsonDocument.Parse(JsonSerializer.Serialize(response.Data));
            Assert.True(json.RootElement.GetProperty("exists").GetBoolean());
            Assert.Equal("Sữa tắm Dove", json.RootElement.GetProperty("productName").GetString());
        }

        // =========================================================================
        // NHÓM 2: UNIT TEST CHO XỬ LÝ BARCODE KHI TẠO SẢN PHẨM (CREATEPRODUCT)
        // =========================================================================

        [Fact]
        public async Task UT_2_02_05_CreateProduct_WhenBarcodeValidWithSpacesAndLowercase_NormalizesToUppercaseAndReturns201()
        {
            // Arrange
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);
            var dto = new CreateRequest
            {
                CategoryId = 1,
                ProductName = "Dầu gội Clear",
                Sku = "SKU-CLEAR-01",
                Barcode = "  sp-barcode_01  ",
                Unit = "Chai",
                ImportPrice = 50000,
                SellingPrice = 65000,
                StockQuantity = 20,
                MinStockLevel = 5
            };

            // Act
            var result = await controller.CreateProduct(dto);

            // Assert
            var objectResult = Assert.IsType<ObjectResult>(result);
            Assert.Equal(201, objectResult.StatusCode);

            var savedProduct = await context.Products.FirstOrDefaultAsync(p => p.Sku == "SKU-CLEAR-01");
            Assert.NotNull(savedProduct);
            Assert.Equal("SP-BARCODE_01", savedProduct.Barcode);
        }

        [Fact]
        public async Task UT_2_02_06_CreateProduct_WhenBarcodeIsWhitespace_SavesNullToDatabase()
        {
            // Arrange
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);
            var dto = new CreateRequest
            {
                CategoryId = 1,
                ProductName = "Xà phòng Lifebuoy",
                Sku = "SKU-LIFE-01",
                Barcode = "    ", // Bỏ trống mã vạch
                Unit = "Cục",
                ImportPrice = 8000,
                SellingPrice = 12000,
                StockQuantity = 50,
                MinStockLevel = 10
            };

            // Act
            var result = await controller.CreateProduct(dto);

            // Assert
            var objectResult = Assert.IsType<ObjectResult>(result);
            Assert.Equal(201, objectResult.StatusCode);

            var savedProduct = await context.Products.FirstOrDefaultAsync(p => p.Sku == "SKU-LIFE-01");
            Assert.NotNull(savedProduct);
            Assert.Null(savedProduct.Barcode);
        }

        [Fact]
        public async Task UT_2_02_07_CreateProduct_WhenBarcodeContainsInvalidCharacters_ReturnsBadRequest()
        {
            // Arrange
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);
            var dto = new CreateRequest
            {
                CategoryId = 1,
                ProductName = "Nước rửa tay",
                Sku = "SKU-HAND-01",
                Barcode = "4800@888#", // Ký tự đặc biệt không hợp lệ
                Unit = "Chai",
                ImportPrice = 20000,
                SellingPrice = 30000,
                StockQuantity = 10,
                MinStockLevel = 5
            };

            // Act
            var result = await controller.CreateProduct(dto);

            // Assert
            var badRequest = Assert.IsType<BadRequestObjectResult>(result);
            var response = Assert.IsType<ApiResponse<object>>(badRequest.Value);
            Assert.False(response.Success);
            Assert.Contains("Mã vạch chỉ chấp nhận", response.Message);
        }

        [Fact]
        public async Task UT_2_02_08_CreateProduct_WhenBarcodeAlreadyExists_ReturnsBadRequest()
        {
            // Arrange
            using var context = CreateInMemoryContext();
            var controller = CreateController(context);
            var dto = new CreateRequest
            {
                CategoryId = 1,
                ProductName = "Sản phẩm trùng mã vạch",
                Sku = "SKU-NEW-99",
                Barcode = "4800888210401", // Trùng với Sữa tắm Dove
                Unit = "Hộp",
                ImportPrice = 15000,
                SellingPrice = 20000,
                StockQuantity = 10,
                MinStockLevel = 5
            };

            // Act
            var result = await controller.CreateProduct(dto);

            // Assert
            var badRequest = Assert.IsType<BadRequestObjectResult>(result);
            var response = Assert.IsType<ApiResponse<object>>(badRequest.Value);
            Assert.False(response.Success);
            Assert.Contains("đã tồn tại trong hệ thống", response.Message);
        }
    }
}
