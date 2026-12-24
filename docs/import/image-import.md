---
title: 图片导入
outline: [2, 3]
---

# 图片导入

Excel 中的嵌入式图片以悬浮 Drawing 对象存储，传统流式读取框架难以将图片准确关联到具体数据行。`fast-excel-plus` 内置了 **`HybridImageReadListener` + `POIImageExtractor`** 混合读取机制，将 FastExcel 的高性能文本读取与 POI 的 Drawing 坐标范围匹配结合起来，实现开箱即用的图片导入。

> 如需了解图片导出与锚点模式配置，请参阅 [图片导出](/advanced/image-export)。

## 实体类定义

在图片字段上标注 `@ExcelImage` 即可自动触发混合图片读取。支持 `String`、`byte[]` 和 `List<String>` 三种字段类型：

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductImageDTO {

    @ExcelProperty("商品ID")
    private Long id;

    @ExcelProperty("商品名称")
    private String name;

    @ExcelProperty("商品价格")
    private BigDecimal price;

    // 1. 单张图片（导入时读取为带 data:image/...;base64, 前缀的 Base64 字符串）
    @ExcelProperty(value = "商品主图", converter = ImageStringConverter.class)
    @ExcelImage(width = 120, height = 120)
    private String mainImage;

    // 2. 单张图片（导入时直接读取为原始 byte[]，便于写入文件或上传 OSS）
    @ExcelProperty("商品缩略图")
    @ExcelImage(width = 80, height = 80, type = ExcelImage.ImageType.BYTES)
    private byte[] thumbnail;

    // 3. 同一单元格多张图片（导入时读取为 Base64 字符串列表）
    @ExcelProperty(value = "商品图集", converter = ImageListConverter.class)
    @ExcelImage(width = 100, height = 100)
    private List<String> imageList;

    @ExcelProperty("库存数量")
    private Integer stock;

    @ExcelProperty("商品描述")
    private String description;
}
```

## 导入调用方式

### 1. 声明式注解（`@ImportExcel`）

通过 `@ImportExcel(imageReadMode = ...)` 指定读取模式（默认为 `AUTO`）：

```java
// 自动模式（默认优先提取 Drawing 真实图片，无 Drawing 时兼容 Base64 文本）
@PostMapping("/import")
public ResponseEntity<?> importWithImages(@ImportExcel List<ProductImageDTO> products) {
    return ResponseEntity.ok(products);
}

// Drawing 模式（强制提取 Excel 内嵌真实图片）
@PostMapping("/import/drawing")
public ResponseEntity<?> importWithDrawingImages(
        @ImportExcel(imageReadMode = ImportExcel.ImageReadMode.DRAWING)
        List<ProductImageDTO> products) {
    return ResponseEntity.ok(products);
}

// Base64 模式（仅读取单元格中的 Base64 文本，无需预读整个文件）
@PostMapping("/import/base64")
public ResponseEntity<?> importWithBase64Images(
        @ImportExcel(imageReadMode = ImportExcel.ImageReadMode.BASE64)
        List<ProductImageDTO> products) {
    return ResponseEntity.ok(products);
}
```

### 2. 编程式导入（`FastExcelPlus.read()`）

```java
ImportResult<ProductImageDTO> result = FastExcelPlus.read(inputStream, ProductImageDTO.class)
    .imageReadMode(ImportExcel.ImageReadMode.AUTO)
    .doReadWithResult();

List<ProductImageDTO> products = result.getData();
```

## `@ImportExcel` 图片配置属性

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `@ImportExcel(imageReadMode)` | 图片读取模式：`AUTO`（自动检测，优先提取 Drawing 真实图片并兼容 Base64 文本）、`DRAWING`（读取 Excel 真实 Drawing 嵌入图片）、`BASE64`（仅读取单元格中的 Base64 文本） | `ImportExcel.ImageReadMode` | `ImageReadMode.AUTO` |
| `FastExcelImportBuilder.imageReadMode(...)` | 编程式设置图片读取模式（`AUTO` / `DRAWING` / `BASE64`） | `ImportExcel.ImageReadMode` | `ImageReadMode.AUTO` |

## 支持的图片字段类型

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| 单图 Base64 字段 | 导入时自动转换为带 `data:image/xxx;base64,...` 前缀的字符串（配合 `ImageStringConverter`） | `String` | `null` |
| 单图二进制字段 | 导入时直接填充原始图片字节数组，适合直接落盘或上传对象存储（框架自动注册 `ImageBytesConverter`） | `byte[]` | `null` |
| 多图列表字段 | 同一单元格包含多张图片时，按顺序读取为 Base64 字符串列表（配合 `ImageListConverter`） | `List<String>` | `null` |

::: warning 内存提示
`DRAWING` 和 `AUTO` 模式需要将上传的 Excel 文件预读为 `byte[]` 供 POI 提取 Drawing 图形对象，导入包含大量高清大图的 Excel 时请注意合理控制单次上传文件大小；若文件仅包含 Base64 文本，建议显式指定 `ImageReadMode.BASE64`。
:::
