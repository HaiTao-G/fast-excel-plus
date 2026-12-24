---
title: 图片导出
outline: [2, 3]
---

# 图片导出

通过 `@ExcelImage` 注解，可以将网络 URL、本地文件路径、Base64 字符串或 `byte[]` 字节数组直接作为真实图片嵌入到 Excel 单元格中，支持**同一单元格水平排列多张图片**、**HTTPS 自签名证书与超时控制**以及 v2.2 新增的**图片锚点模式（`AnchorType`）**。

## 基本使用

参考示例 `ProductWithImageDTO`：

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductWithImageDTO {

    @ExcelProperty("商品ID")
    private Long productId;

    @ExcelProperty("商品名称")
    private String productName;

    @ExcelProperty("商品价格")
    private BigDecimal price;

    // 1. 单张主图（支持网络 URL、本地文件路径或 Base64，默认 ImageType.AUTO 自动识别）
    @ExcelProperty("商品主图")
    @ExcelImage(width = 80, height = 80)
    private String mainImage;

    // 2. 同一单元格导出多张图片（配合 ImageListConverter 自动水平排列）
    @ExcelProperty(value = "商品图集", converter = ImageListConverter.class)
    @ExcelImage(width = 60, height = 60)
    private List<String> imageList;

    // 3. 字节数组形式（如动态生成的二维码）
    @ExcelProperty("商品二维码")
    @ExcelImage(width = 100, height = 100, type = ExcelImage.ImageType.BYTES)
    private byte[] qrCode;

    @ExcelProperty("库存数量")
    private Integer stock;

    @ExcelProperty("商品描述")
    private String description;
}
```

## 图片锚点模式与网络下载增强（v2.2）

在 Excel 中调整行高、列宽或排序筛选时，图片的跟随行为由 `anchorType` 控制；同时，针对企业内网自签名 HTTPS 对象存储（如私有 MinIO / OSS）与慢速图片源，可以通过 `ignoreSsl`、`connectTimeout`、`readTimeout` 进行精细控制。

### 实体类示例（`ImageAnchorDemoDTO`）

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
@ContentRowHeight(75)
public class ImageAnchorDemoDTO {

    @ExcelProperty(value = "商品编号", index = 0)
    @ColumnWidth(14)
    private String sku;

    @ExcelProperty(value = "商品名称", index = 1)
    @ColumnWidth(20)
    private String name;

    @ExcelProperty(value = "随格移动不变形(默认)", index = 2, converter = ImageStringConverter.class)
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

    @ExcelProperty(value = "随格移动且缩放", index = 3, converter = ImageStringConverter.class)
    @ExcelImage(
        width = 80,
        height = 80,
        anchorType = ExcelImage.AnchorType.MOVE_AND_RESIZE
    )
    @ColumnWidth(18)
    private String moveAndResizeImage;

    @ExcelProperty(value = "固定位置与大小", index = 4, converter = ImageStringConverter.class)
    @ExcelImage(
        width = 80,
        height = 80,
        anchorType = ExcelImage.AnchorType.DONT_MOVE_AND_RESIZE
    )
    @ColumnWidth(18)
    private String fixedAnchorImage;
}
```

### 编程式导出示例（`ProgrammaticExportController#imageAnchorExport`）

```java
@GetMapping("/api/programmatic/export/image-anchor")
public void imageAnchorExport(HttpServletResponse response) throws IOException {
    List<ImageAnchorDemoDTO> rows = Arrays.asList(
        new ImageAnchorDemoDTO("SKU-001", "锚点对比-行1", b64Img1, b64Img2, b64Img3),
        new ImageAnchorDemoDTO("SKU-002", "锚点对比-行2", b64Img4, b64Img5, b64Img6)
    );

    FastExcelWeb.writeTo(
        FastExcelPlus.export(rows)
            .fileName("图片锚点模式对比-v2.2")
            .sheetName("锚点模式对比")
            .dataClass(ImageAnchorDemoDTO.class),
        response
    );
}
```

### `AnchorType` 三种模式对比

| 枚举值 | Excel 行为说明 | 适用场景 |
| :--- | :--- | :--- |
| `MOVE_DONT_RESIZE`（默认） | 随单元格改变位置，但不改变大小 | **默认推荐**：调整其他行列宽高或排序/筛选时图片跟随单元格移动，且保持原比例不变形 |
| `MOVE_AND_RESIZE` | 随单元格改变位置和大小 | 拖拽放大或缩小图片所在单元格时，图片随之同步缩放 |
| `DONT_MOVE_AND_RESIZE` | 大小和位置均固定 | 相对于工作表左上角绝对定位，不随行列宽高变化移动 |

## `@ExcelImage` 属性说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `width` | 图片渲染宽度（像素） | `int` | `100` |
| `height` | 图片渲染高度（像素） | `int` | `100` |
| `type` | 图片来源类型：`AUTO`（自动检测）、`URL`（网络 URL）、`FILE`（本地路径）、`BYTES`（字节数组）、`BASE64`（Base64 编码） | `ExcelImage.ImageType` | `ImageType.AUTO` |
| `showPlaceholderOnError` | 图片加载失败时是否在单元格显示 `"图片加载失败"` 占位文本 | `boolean` | `true` |
| `position` | 图片在单元格中的排列位置：`CENTER`、`LEFT`、`RIGHT`、`TOP`、`BOTTOM` | `ExcelImage.ImagePosition` | `ImagePosition.CENTER` |
| `ignoreSsl` | 下载 HTTPS 网络图片时是否跳过 SSL 证书与主机名校验（仅对当前连接生效，不修改 JVM 全局配置） | `boolean` | `false` |
| `connectTimeout` | 下载网络图片时的连接超时时间（毫秒） | `int` | `5000` |
| `readTimeout` | 下载网络图片时的读取超时时间（毫秒） | `int` | `10000` |
| `anchorType` | 图片随单元格移动/缩放的锚点模式：`MOVE_DONT_RESIZE`、`MOVE_AND_RESIZE`、`DONT_MOVE_AND_RESIZE` | `ExcelImage.AnchorType` | `AnchorType.MOVE_DONT_RESIZE` |

::: tip 说明
- 实体类标注 `@ExcelImage` 后，无论是 `@ExportExcel` 注解导出还是 `FastExcelPlus.export(...)` 编程式导出，引擎都会自动注册图片写入处理器。
- 如需将导出后的 Excel 图片再次导入回系统，请查看 [图片导入](/import/image-import)。
:::
