---
title: In-Memory Round-Trip Testing Guide
outline: [2, 3]
---

# In-Memory Round-Trip Testing Guide

In JUnit integration tests or CI regression suites, repeatedly reading and writing temporary files on disk is slow and prone to leaving behind leftover files. With `FastExcelPlus` in-memory stream I/O (`writeTo(ByteArrayOutputStream)` -> `read(byte[], ...)` / `readSheets(byte[])`), you can achieve **end-to-end in-memory round-trip verification with zero disk I/O**.

Based on `ProgrammaticImportController#roundTripDemo` in the sample project, this guide demonstrates three typical round-trip verification scenarios:
1. Encrypted multi-sheet export -> decrypted multi-sheet import round-trip
2. Streaming batch import (`doReadBatch`) batch count and total row verification
3. Multi-row embedded image export -> import binary-level verification **preventing cross-row image leakage**

## Complete JUnit 5 Round-Trip Test Example

```java
class ExcelRoundTripIntegrationTest {

    @Test
    void testEncryptedMultiSheetAndBatchRoundTrip() {
        List<UserDTO> users = generateUsers(7);
        List<ProductDTO> products = generateProducts(5);

        // 1. Export encrypted multi-sheet workbook to an in-memory byte array (zero disk I/O)
        ByteArrayOutputStream multiOut = new ByteArrayOutputStream();
        FastExcelPlus.export()
            .password("secret-2026")
            .sheet("Users", UserDTO.class, users).sheetNo(0)
            .sheet("Products", ProductDTO.class, products).sheetNo(1)
            .writeTo(multiOut);
        byte[] encryptedBytes = multiOut.toByteArray();

        // 2. Decrypt and import multiple sheets for round-trip verification
        AtomicInteger readUsers = new AtomicInteger();
        AtomicInteger readProducts = new AtomicInteger();
        FastExcelPlus.readSheets(encryptedBytes)
            .password("secret-2026")
            .sheet("Users", UserDTO.class, r -> readUsers.set(r.getSuccessCount()))
            .sheet("Products", ProductDTO.class, r -> readProducts.set(r.getSuccessCount()))
            .doRead();

        assertEquals(users.size(), readUsers.get());
        assertEquals(products.size(), readProducts.get());

        // 3. Verify streaming batch import (batch size 3 -> 7 rows split into 3 batches: 3 + 3 + 1)
        AtomicInteger batches = new AtomicInteger();
        long batchTotal = FastExcelPlus.read(encryptedBytes, UserDTO.class)
            .password("secret-2026")
            .sheetName("Users")
            .doReadBatch(3, batch -> batches.incrementAndGet());

        assertEquals(users.size(), batchTotal);
        assertEquals(3, batches.get());
    }

    @Test
    void testMultiRowEmbeddedImageNoCrossRowLeak() throws IOException {
        // Generate two distinct colored PNG byte arrays
        byte[] redPng = createColorPng(new Color(220, 53, 69));
        byte[] greenPng = createColorPng(new Color(40, 167, 69));
        String b64Red = "data:image/png;base64," + Base64.getEncoder().encodeToString(redPng);
        String b64Green = "data:image/png;base64," + Base64.getEncoder().encodeToString(greenPng);

        List<ImageAnchorDemoDTO> imgRows = Arrays.asList(
            new ImageAnchorDemoDTO("IMG-1", "Red Row", b64Red, b64Red, b64Red),
            new ImageAnchorDemoDTO("IMG-2", "Green Row", b64Green, b64Green, b64Green)
        );

        // 1. Export multi-row embedded images in memory
        ByteArrayOutputStream imgOut = new ByteArrayOutputStream();
        FastExcelPlus.export(imgRows)
            .sheetName("Image Test")
            .dataClass(ImageAnchorDemoDTO.class)
            .writeTo(imgOut);

        // 2. Import in memory and compare raw bytes row by row and column by column to ensure no cross-row leakage across anchor modes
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

## Key API Reference

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `FastExcelPlus.export().writeTo(OutputStream)` | Writes export output to any stream (pass `ByteArrayOutputStream` for pure in-memory export) | `void` | — |
| `FastExcelPlus.read(byte[], Class)` | Builds a single-sheet importer from an in-memory byte array; supports `.password(...)`, `.doReadWithResult()`, and `.doReadBatch(batchSize, consumer)` | `FastExcelImportBuilder` | — |
| `FastExcelPlus.readSheets(byte[])` | Builds a multi-sheet importer from an in-memory byte array, invoking each sheet's callback in a single pass | `FastExcelMultiImportBuilder` | — |
| `doReadBatch(int batchSize, Consumer)` | Streams rows in batches of `batchSize`, returning total rows consumed | `long` | — |
| `ImageUtils.base64ToBytes(String)` | Decodes an imported Base64 image (with or without a `data:image/xxx;base64,` prefix) back into raw bytes for exact assertions | `byte[]` | — |
| `ImageUtils.bytesToBase64(byte[])` | Auto-detects image format from bytes and encodes as a prefixed Base64 string | `String` | — |
| `ImageUtils.detectImageFormat(byte[])` | Detects image format from magic bytes (`png`, `jpeg`, `gif`, `bmp`, `webp`) | `String` | `"png"` |

::: tip CI & Smoke Self-Check Practices
- Beyond JUnit tests, you can expose an internal self-check endpoint like `GET /api/programmatic/import/roundtrip-demo` in the sample project to verify encryption, multi-sheet, streaming batch, and image embedding pipelines in one click after releases or dependency upgrades.
- In **non-Spring environments**, the programmatic API automatically falls back to default engines (`new ExcelExportEngine()` / `new ExcelImportEngine()`), so unit tests execute in milliseconds without booting a full Spring Boot context.
:::
