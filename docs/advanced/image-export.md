# 图片导出

支持将图片嵌入到 Excel 单元格中。

## 基本使用

```java
@Data
public class ProductDTO {
    @ExcelProperty("商品名称")
    private String name;

    @ExcelProperty("商品图片")
    @ExcelImage
    private String imageUrl;  // 支持 URL

    @ExcelProperty("本地图片")
    @ExcelImage
    private String localPath;  // 支持本地路径

    @ExcelProperty("字节图片")
    @ExcelImage
    private byte[] imageBytes;  // 支持字节数组
}
```

::: tip 说明
- 支持 URL、本地路径、字节数组三种图片来源
- 图片会自动缩放以适应单元格大小
:::

