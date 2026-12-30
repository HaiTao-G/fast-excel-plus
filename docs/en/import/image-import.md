---
title: Image Import
outline: [2, 3]
---

# Image Import

Embedded images in Excel are stored as floating Drawing objects, making it difficult for traditional streaming readers to associate images accurately with specific data rows. `fast-excel-plus` provides a built-in **`HybridImageReadListener` + `POIImageExtractor`** hybrid reading mechanism that combines FastExcel's high-performance text reading with POI's Drawing coordinate-range matching for out-of-the-box image import.

> For image export and anchor mode configuration, see [Image Export](/en/advanced/image-export).

## Entity Class Definition

Annotate image fields with `@ExcelImage` to automatically trigger hybrid image reading. Three field types are supported: `String`, `byte[]`, and `List<String>`:

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductImageDTO {

    @ExcelProperty("Product ID")
    private Long id;

    @ExcelProperty("Product Name")
    private String name;

    @ExcelProperty("Price")
    private BigDecimal price;

    // 1. Single image (read as a Base64 string with a data:image/...;base64, prefix)
    @ExcelProperty(value = "Main Image", converter = ImageStringConverter.class)
    @ExcelImage(width = 120, height = 120)
    private String mainImage;

    // 2. Single image (read directly as raw byte[] for saving to disk or uploading to OSS)
    @ExcelProperty("Thumbnail")
    @ExcelImage(width = 80, height = 80, type = ExcelImage.ImageType.BYTES)
    private byte[] thumbnail;

    // 3. Multiple images in the same cell (read as a list of Base64 strings)
    @ExcelProperty(value = "Gallery", converter = ImageListConverter.class)
    @ExcelImage(width = 100, height = 100)
    private List<String> imageList;

    @ExcelProperty("Stock")
    private Integer stock;

    @ExcelProperty("Description")
    private String description;
}
```

## How to Import

### 1. Declarative Annotation (`@ImportExcel`)

Specify the read mode via `@ImportExcel(imageReadMode = ...)` (defaults to `AUTO`):

```java
// AUTO mode (prefers extracting real Drawing images; falls back to Base64 text when no Drawings exist)
@PostMapping("/import")
public ResponseEntity<?> importWithImages(@ImportExcel List<ProductImageDTO> products) {
    return ResponseEntity.ok(products);
}

// DRAWING mode (forces extraction of real embedded Excel images)
@PostMapping("/import/drawing")
public ResponseEntity<?> importWithDrawingImages(
        @ImportExcel(imageReadMode = ImportExcel.ImageReadMode.DRAWING)
        List<ProductImageDTO> products) {
    return ResponseEntity.ok(products);
}

// BASE64 mode (reads only Base64 text in cells without pre-reading the entire file)
@PostMapping("/import/base64")
public ResponseEntity<?> importWithBase64Images(
        @ImportExcel(imageReadMode = ImportExcel.ImageReadMode.BASE64)
        List<ProductImageDTO> products) {
    return ResponseEntity.ok(products);
}
```

### 2. Programmatic Import (`FastExcelPlus.read()`)

```java
ImportResult<ProductImageDTO> result = FastExcelPlus.read(inputStream, ProductImageDTO.class)
    .imageReadMode(ImportExcel.ImageReadMode.AUTO)
    .doReadWithResult();

List<ProductImageDTO> products = result.getData();
```

## `@ImportExcel` Image Configuration Attributes

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `@ImportExcel(imageReadMode)` | Image read mode: `AUTO` (auto-detect, prefers extracting real Drawing images while remaining compatible with Base64 text), `DRAWING` (reads real embedded Excel Drawing images), `BASE64` (reads only Base64 text from cells) | `ImportExcel.ImageReadMode` | `ImageReadMode.AUTO` |
| `FastExcelImportBuilder.imageReadMode(...)` | Programmatically configures the image read mode (`AUTO` / `DRAWING` / `BASE64`) | `ImportExcel.ImageReadMode` | `ImageReadMode.AUTO` |

## Supported Image Field Types

| Field Type | Description | Java Type | Default |
| :--- | :--- | :--- | :--- |
| Single Base64 image | Automatically converted to a string prefixed with `data:image/xxx;base64,...` during import (paired with `ImageStringConverter`) | `String` | `null` |
| Single binary image | Populated directly with raw image bytes, ideal for writing to disk or uploading to object storage (`ImageBytesConverter` is registered automatically) | `byte[]` | `null` |
| Multi-image list | When a cell contains multiple images, reads them in order into a list of Base64 strings (paired with `ImageListConverter`) | `List<String>` | `null` |

::: warning Memory Notice
`DRAWING` and `AUTO` modes pre-read the uploaded Excel file into a `byte[]` so POI can extract Drawing objects. Keep upload file sizes reasonable when importing workbooks with many high-resolution images; if the workbook only contains Base64 text, explicitly specify `ImageReadMode.BASE64`.
:::
