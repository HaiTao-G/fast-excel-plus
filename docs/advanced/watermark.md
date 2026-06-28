# 水印

为 Excel 添加水印保护。

## 基本使用

```java
@GetMapping("/export-watermark")
@ExportExcel(
    name = "带水印报表",
    sheets = @Sheet(sheetName = "数据"),
    watermark = @ExcelWatermark(
        text = "内部文件",
        color = "#CCCCCC",
        opacity = 0.3,       // ⭐ 属性名称为 opacity
        rotation = -45
    )
)
public List<UserDTO> exportWithWatermark() {
    return userService.findAll();
}
```

## 水印属性

| 属性 | 类型 | 说明 | 默认值 |
|------|------|------|--------|
| text | String | 水印文本（支持 `${user.name}`, `${datetime}` 等占位符） | - |
| enabled | boolean | 是否启用水印 | true |
| fontName | String | 字体名称 | "Arial" |
| fontSize | int | 字体大小 | 48 |
| color | String | 水印颜色（RGB 十六进制，如 `#D3D3D3`） | "#D3D3D3" |
| rotation | int | 旋转角度（-90 到 90 度） | -45 |
| opacity | double | 透明度（0.0 全透明，1.0 不透明） | 0.3 |
| horizontalSpacing | int | 水印之间的水平间距（像素） | 200 |
| verticalSpacing | int | 水印之间的垂直间距（像素） | 150 |
| startRow | int | 水印起始行 | 0 |
| startColumn | int | 水印起始列 | 0 |

