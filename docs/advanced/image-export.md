# 图片导出

通过 `@ExcelImage` 注解，可以将 URL、本地文件路径、Base64 字符串或 `byte[]` 字节数组直接作为真实图片嵌入到 Excel 单元格中，同时支持**同一单元格水平排列多张图片**与**自动调整行高列宽**。

## 基本使用

```java
@Data
public class ProductExportDTO {

    @ExcelProperty("商品名称")
    private String name;

    // 1. 网络 URL 图片（自定义尺寸）
    @ExcelProperty("商品主图")
    @ExcelImage(width = 120, height = 120, type = ExcelImage.ImageType.URL)
    private String imageUrl;

    // 2. 本地文件路径
    @ExcelProperty("本地图片")
    @ExcelImage(type = ExcelImage.ImageType.FILE)
    private String localPath;

    // 3. Base64 字符串（支持带 data:image/png;base64, 前缀或纯 Base64）
    @ExcelProperty("二维码")
    @ExcelImage(type = ExcelImage.ImageType.BASE64, width = 80, height = 80)
    private String qrCodeBase64;

    // 4. 字节数组
    @ExcelProperty("头像")
    @ExcelImage(type = ExcelImage.ImageType.BYTES)
    private byte[] avatarBytes;

    // 5. 同一单元格导出多张图片（自动水平排列）
    @ExcelProperty("商品图集")
    @ExcelImage(width = 80, height = 80)
    private List<String> galleryUrls;
}
```

## `@ExcelImage` 属性说明

| 属性 | 类型 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- |
| `width` | `int` | `100` | 图片渲染宽度（像素） |
| `height` | `int` | `100` | 图片渲染高度（像素） |
| `type` | `ImageType` | `ImageType.AUTO` | 图片来源：`AUTO`（自动识别）、`URL`、`FILE`、`BYTES`、`BASE64` |
| `showPlaceholderOnError` | `boolean` | `true` | 图片加载失败时是否在单元格显示 `"图片加载失败"` 占位文本 |
| `position` | `ImagePosition` | `ImagePosition.CENTER` | 图片位置枚举：`CENTER`、`LEFT`、`RIGHT`、`TOP`、`BOTTOM` |

::: tip 说明
- 实体类标注 `@ExcelImage` 后，无论是 `@ExportExcel` 注解导出还是 `FastExcelPlus.export(...)` 编程式导出，引擎都会自动注册 `ImageWriteHandler`。
- 如需将导出后的 Excel 图片再次导入回系统，请查看 [图片导入](/import/image-import)。
:::
