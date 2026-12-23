# 图片导入

Excel 中的嵌入式图片以悬浮 Drawing 对象存储，传统流式读取框架很难将图片准确关联到具体数据行。`fast-excel-plus` 内置了 **`HybridImageReadListener` + `POIImageExtractor`** 混合读取机制，将 FastExcel 的高性能文本读取与 POI 的 Drawing 坐标范围匹配结合起来，实现开箱即用的图片导入。

## 核心能力

- **三种读取模式**（`ImportExcel.ImageReadMode`）：
  - `AUTO`（默认）：优先提取 Excel 中的真实 Drawing 图片，若单元格无 Drawing 图片则自动兼容读取单元格中的 Base64 文本。
  - `DRAWING`：强制使用 POI + FastExcel 混合模式提取真实嵌入图片。
  - `BASE64`：仅从单元格文本读取 Base64 字符串（无需预读整个文件到内存，适合超大文件纯文本场景）。
- **智能坐标范围匹配**：支持精确匹配左上角锚点，也支持图片略微横跨或遮挡单元格时的范围覆盖匹配。
- **多字段类型支持**：支持 `String`（自动转为 `data:image/xxx;base64,...`）、`byte[]`（原始图片字节）以及 `List<String>`（同一单元格多张图片）。

## 实体类定义

只需在图片字段上标注 `@ExcelImage` 即可自动触发混合图片读取：

```java
@Data
public class ProductImportDTO {
    @ExcelProperty(value = "商品名称", index = 0)
    private String name;

    // 方式 1：接收为 Base64 字符串（带 data:image/png;base64, 前缀）
    @ExcelProperty(value = "主图", index = 1)
    @ExcelImage
    private String mainImage;

    // 方式 2：接收为原始字节数组，可直接写入文件或上传 OSS
    @ExcelProperty(value = "缩略图", index = 2)
    @ExcelImage
    private byte[] thumbnailBytes;

    // 方式 3：同一单元格包含多张图片
    @ExcelProperty(value = "详情图集", index = 3)
    @ExcelImage
    private List<String> galleryImages;
}
```

## 注解式导入

```java
@PostMapping("/import-products")
public ResponseEntity<?> importProducts(
        @ImportExcel(imageReadMode = ImportExcel.ImageReadMode.AUTO)
        List<ProductImportDTO> products) {
    productService.saveBatch(products);
    return ResponseEntity.ok("导入成功，共 " + products.size() + " 条");
}
```

## 编程式导入

```java
ImportResult<ProductImportDTO> result = FastExcelPlus.read(inputStream, ProductImportDTO.class)
    .imageReadMode(ImportExcel.ImageReadMode.AUTO)
    .doReadWithResult();

List<ProductImportDTO> products = result.getData();
```

::: warning 内存提示
`DRAWING` 和 `AUTO` 模式需要将上传的 Excel 文件预读为 `byte[]` 供 POI 提取 Drawing 图形，导入包含大量高清大图的 Excel 时请注意合理控制单次上传文件大小。
:::
