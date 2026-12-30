---
title: Image Export
outline: [2, 3]
---

# Image Export

Using the `@ExcelImage` annotation, you can embed network URLs, local file paths, Base64 strings, or `byte[]` arrays directly as real images into Excel cells. It supports **horizontally arranging multiple images in the same cell**, **self-signed HTTPS certificates and timeout controls**, and **image anchor modes (`AnchorType`)** introduced in v2.2.

## Basic Usage

Reference example `ProductWithImageDTO`:

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductWithImageDTO {

    @ExcelProperty("Product ID")
    private Long productId;

    @ExcelProperty("Product Name")
    private String productName;

    @ExcelProperty("Price")
    private BigDecimal price;

    // 1. Single main image (supports URL, local file path, or Base64; defaults to ImageType.AUTO)
    @ExcelProperty("Main Image")
    @ExcelImage(width = 80, height = 80)
    private String mainImage;

    // 2. Multiple images in the same cell (automatically arranged horizontally with ImageListConverter)
    @ExcelProperty(value = "Image Gallery", converter = ImageListConverter.class)
    @ExcelImage(width = 60, height = 60)
    private List<String> imageList;

    // 3. Byte array format (e.g., dynamically generated QR code)
    @ExcelProperty("QR Code")
    @ExcelImage(width = 100, height = 100, type = ExcelImage.ImageType.BYTES)
    private byte[] qrCode;

    @ExcelProperty("Stock")
    private Integer stock;

    @ExcelProperty("Description")
    private String description;
}
```

## Image Anchor Modes & Network Download Enhancements (v2.2)

When resizing rows/columns or sorting/filtering in Excel, how an image follows its cell is controlled by `anchorType`. For internal self-signed HTTPS object storage (such as private MinIO / OSS) and slow image sources, you can also fine-tune `ignoreSsl`, `connectTimeout`, and `readTimeout`.

### Entity Example (`ImageAnchorDemoDTO`)

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
@ContentRowHeight(75)
public class ImageAnchorDemoDTO {

    @ExcelProperty(value = "SKU", index = 0)
    @ColumnWidth(14)
    private String sku;

    @ExcelProperty(value = "Product Name", index = 1)
    @ColumnWidth(20)
    private String name;

    @ExcelProperty(value = "Move Don't Resize (Default)", index = 2, converter = ImageStringConverter.class)
    @ExcelImage(
        width = 80,
        height = 80,
        anchorType = ExcelImage.AnchorType.MOVE_DONT_RESIZE,
        ignoreSsl = true,
        connectTimeout = 5000,
        readTimeout = 10000
    )
    @ColumnWidth(18)
    private String moveDontResizeImage;

    @ExcelProperty(value = "Move & Resize", index = 3, converter = ImageStringConverter.class)
    @ExcelImage(
        width = 80,
        height = 80,
        anchorType = ExcelImage.AnchorType.MOVE_AND_RESIZE
    )
    @ColumnWidth(18)
    private String moveAndResizeImage;

    @ExcelProperty(value = "Fixed Position & Size", index = 4, converter = ImageStringConverter.class)
    @ExcelImage(
        width = 80,
        height = 80,
        anchorType = ExcelImage.AnchorType.DONT_MOVE_AND_RESIZE
    )
    @ColumnWidth(18)
    private String fixedAnchorImage;
}
```

### Programmatic Export Example (`ProgrammaticExportController#imageAnchorExport`)

```java
@GetMapping("/api/programmatic/export/image-anchor")
public void imageAnchorExport(HttpServletResponse response) throws IOException {
    List<ImageAnchorDemoDTO> rows = Arrays.asList(
        new ImageAnchorDemoDTO("SKU-001", "Anchor Comparison - Row 1", b64Img1, b64Img2, b64Img3),
        new ImageAnchorDemoDTO("SKU-002", "Anchor Comparison - Row 2", b64Img4, b64Img5, b64Img6)
    );

    FastExcelWeb.writeTo(
        FastExcelPlus.export(rows)
            .fileName("Image-Anchor-Comparison-v2.2")
            .sheetName("Anchor Comparison")
            .dataClass(ImageAnchorDemoDTO.class),
        response
    );
}
```

### Comparison of `AnchorType` Modes

| Enum Value | Excel Behavior | Use Case |
| :--- | :--- | :--- |
| `MOVE_DONT_RESIZE` (default) | Moves with the cell but does not resize | **Recommended default**: images follow their cells when resizing other rows/columns or sorting/filtering, while preserving their aspect ratio |
| `MOVE_AND_RESIZE` | Moves and resizes with the cell | Scales the image proportionally when dragging to enlarge or shrink its containing cell |
| `DONT_MOVE_AND_RESIZE` | Fixed size and position | Positioned absolutely relative to the top-left of the worksheet; unaffected by row/column changes |

## `@ExcelImage` Attribute Reference

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `width` | Rendered image width (in pixels) | `int` | `100` |
| `height` | Rendered image height (in pixels) | `int` | `100` |
| `type` | Image source type: `AUTO` (auto-detect), `URL` (network URL), `FILE` (local path), `BYTES` (byte array), `BASE64` (Base64 string) | `ExcelImage.ImageType` | `ImageType.AUTO` |
| `showPlaceholderOnError` | Whether to display placeholder text (`"图片加载失败"`) in the cell if image loading fails | `boolean` | `true` |
| `position` | Image alignment inside the cell: `CENTER`, `LEFT`, `RIGHT`, `TOP`, `BOTTOM` | `ExcelImage.ImagePosition` | `ImagePosition.CENTER` |
| `ignoreSsl` | Whether to skip SSL certificate and hostname verification when downloading HTTPS images (scoped to the current connection only; does not modify global JVM settings) | `boolean` | `false` |
| `connectTimeout` | Connection timeout when downloading network images (in milliseconds) | `int` | `5000` |
| `readTimeout` | Read timeout when downloading network images (in milliseconds) | `int` | `10000` |
| `anchorType` | Anchor mode controlling how the image moves/resizes with its cell: `MOVE_DONT_RESIZE`, `MOVE_AND_RESIZE`, `DONT_MOVE_AND_RESIZE` | `ExcelImage.AnchorType` | `AnchorType.MOVE_DONT_RESIZE` |

::: tip Note
- Once an entity class is annotated with `@ExcelImage`, the engine automatically registers the image write handler for both `@ExportExcel` annotation exports and `FastExcelPlus.export(...)` programmatic exports.
- To import embedded Excel images back into your application, see [Image Import](/en/import/image-import).
:::
