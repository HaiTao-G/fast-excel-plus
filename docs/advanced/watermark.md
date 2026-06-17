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
        alpha = 0.3,
        rotation = 45
    )
)
public List<UserDTO> exportWithWatermark() {
    return userService.findAll();
}
```

## 水印属性

| 属性 | 类型 | 说明 | 默认值 |
|------|------|------|--------|
| text | String | 水印文本 | - |
| color | String | 水印颜色（#RRGGBB） | "#CCCCCC" |
| alpha | float | 透明度（0-1） | 0.3 |
| rotation | int | 旋转角度 | 45 |

