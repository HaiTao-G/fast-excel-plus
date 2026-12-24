---
title: 内存闭环测试指南
outline: [2, 3]
---

# 内存闭环测试指南

在编写 JUnit 集成测试或 CI 自动化回归用例时，频繁读写本地磁盘临时文件不仅慢，还容易遗留垃圾文件。借助 `FastExcelPlus` 的内存流读写能力（`writeTo(ByteArrayOutputStream)` -> `read(byte[], ...)` / `readSheets(byte[])`），可以实现**零磁盘 I/O 的端到端内存闭环验证**。

本指南参考示例工程中的 `ProgrammaticImportController#roundTripDemo`，演示三个典型闭环校验场景：
1. 加密多 Sheet 导出 -> 解密多 Sheet 导入闭环
2. 分批流式导入（`doReadBatch`）批次与总数验证
3. 多行嵌入图片导出 -> 导入的**防跨行串图**二进制级校验

## 完整 JUnit 5 闭环测试示例

```java
class ExcelRoundTripIntegrationTest {

    @Test
    void testEncryptedMultiSheetAndBatchRoundTrip() {
        List<UserDTO> users = generateUsers(7);
        List<ProductDTO> products = generateProducts(5);

        // 1. 加密多 Sheet 导出到内存字节数组（零磁盘 I/O）
        ByteArrayOutputStream multiOut = new ByteArrayOutputStream();
        FastExcelPlus.export()
            .password("secret-2026")
            .sheet("用户", UserDTO.class, users).sheetNo(0)
            .sheet("产品", ProductDTO.class, products).sheetNo(1)
            .writeTo(multiOut);
        byte[] encryptedBytes = multiOut.toByteArray();

        // 2. 多 Sheet 解密导入闭环校验
        AtomicInteger readUsers = new AtomicInteger();
        AtomicInteger readProducts = new AtomicInteger();
        FastExcelPlus.readSheets(encryptedBytes)
            .password("secret-2026")
            .sheet("用户", UserDTO.class, r -> readUsers.set(r.getSuccessCount()))
            .sheet("产品", ProductDTO.class, r -> readProducts.set(r.getSuccessCount()))
            .doRead();

        assertEquals(users.size(), readUsers.get());
        assertEquals(products.size(), readProducts.get());

        // 3. 分批流式导入验证（每批 3 条，7 条应分成 3 批：3 + 3 + 1）
        AtomicInteger batches = new AtomicInteger();
        long batchTotal = FastExcelPlus.read(encryptedBytes, UserDTO.class)
            .password("secret-2026")
            .sheetName("用户")
            .doReadBatch(3, batch -> batches.incrementAndGet());

        assertEquals(users.size(), batchTotal);
        assertEquals(3, batches.get());
    }

    @Test
    void testMultiRowEmbeddedImageNoCrossRowLeak() throws IOException {
        // 构造两张不同颜色的 PNG 字节数组
        byte[] redPng = createColorPng(new Color(220, 53, 69));
        byte[] greenPng = createColorPng(new Color(40, 167, 69));
        String b64Red = "data:image/png;base64," + Base64.getEncoder().encodeToString(redPng);
        String b64Green = "data:image/png;base64," + Base64.getEncoder().encodeToString(greenPng);

        List<ImageAnchorDemoDTO> imgRows = Arrays.asList(
            new ImageAnchorDemoDTO("IMG-1", "红色行", b64Red, b64Red, b64Red),
            new ImageAnchorDemoDTO("IMG-2", "绿色行", b64Green, b64Green, b64Green)
        );

        // 1. 内存导出多行嵌入图片
        ByteArrayOutputStream imgOut = new ByteArrayOutputStream();
        FastExcelPlus.export(imgRows)
            .sheetName("图片测试")
            .dataClass(ImageAnchorDemoDTO.class)
            .writeTo(imgOut);

        // 2. 内存导入并逐行、逐列比对原始字节，确保不同锚点模式下均无相邻行串图
        ImportResult<ImageAnchorDemoDTO> imgImport = FastExcelPlus.read(imgOut.toByteArray(), ImageAnchorDemoDTO.class)
            .doReadWithResult();

        assertEquals(2, imgImport.getSuccessCount());
        assertArrayEquals(redPng, ImageUtils.base64ToBytes(imgImport.getData().get(0).getMoveDontResizeImage()));
        assertArrayEquals(greenPng, ImageUtils.base64ToBytes(imgImport.getData().get(1).getMoveDontResizeImage()));
        assertArrayEquals(redPng, ImageUtils.base64ToBytes(imgImport.getData().get(0).getMoveAndResizeImage()));
        assertArrayEquals(greenPng, ImageUtils.base64ToBytes(imgImport.getData().get(1).getMoveAndResizeImage()));
    }

    private byte[] createColorPng(Color color) throws IOException {
        BufferedImage img = new BufferedImage(40, 40, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(color);
        g.fillRect(0, 0, 40, 40);
        g.dispose();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        return baos.toByteArray();
    }
}
```

## 关键 API 说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `FastExcelPlus.export().writeTo(OutputStream)` | 将导出结果写入任意输出流（传入 `ByteArrayOutputStream` 即实现纯内存导出） | `void` | — |
| `FastExcelPlus.read(byte[], Class)` | 从内存字节数组构建单 Sheet 导入器，支持 `.password(...)`、`.doReadWithResult()`、`.doReadBatch(batchSize, consumer)` | `FastExcelImportBuilder` | — |
| `FastExcelPlus.readSheets(byte[])` | 从内存字节数组构建多 Sheet 导入器，一次遍历按顺序回调各 Sheet 结果 | `FastExcelMultiImportBuilder` | — |
| `doReadBatch(int batchSize, Consumer)` | 分批流式读取，每满 `batchSize` 条触发一次回调，返回总消费行数 | `long` | — |
| `ImageUtils.base64ToBytes(String)` | 将导入读取到的 Base64 图片（兼容带/不带 `data:image/xxx;base64,` 前缀）还原为原始字节数组用于精确断言 | `byte[]` | — |
| `ImageUtils.bytesToBase64(byte[])` | 将字节数组自动识别图片格式并编码为带前缀的 Base64 字符串 | `String` | — |
| `ImageUtils.detectImageFormat(byte[])` | 根据文件头魔数识别图片格式（`png`、`jpeg`、`gif`、`bmp`、`webp`） | `String` | `"png"` |

::: tip CI / 冒烟自检实践
- 除了 JUnit 测试，也可以像示例工程 `GET /api/programmatic/import/roundtrip-demo` 那样封装一个内部自检端点，在服务发版或升级依赖后一键验证加密、多 Sheet、流式分批与图片嵌入等核心链路是否正常。
- 编程式 API 在**非 Spring 环境**下会自动降级为默认导出/导入引擎（`new ExcelExportEngine()` / `new ExcelImportEngine()`），因此单元测试无需启动完整 Spring Boot 容器即可毫秒级执行。
:::
