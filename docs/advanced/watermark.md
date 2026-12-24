---
title: 水印
outline: [2, 3]
---

# 水印

为导出的 Excel 工作表自动平铺半透明水印保护，防止内部报表外泄。支持 `@ExportExcel(watermark = @ExcelWatermark(...))` 注解模式与 `WatermarkConfig` 编程式配置。

## 基本使用

### 1. 注解模式

在 `@ExportExcel` 中通过 `watermark` 属性配置水印，框架会自动为所有 Sheet 添加水印：

```java
@GetMapping("/export-watermark")
@ExportExcel(
    name = "带水印报表",
    sheets = @Sheet(sheetName = "数据"),
    watermark = @ExcelWatermark(
        text = "CONFIDENTIAL - ${user.name} - ${datetime}",
        fontName = "Arial",
        fontSize = 48,
        color = "#CCCCCC",
        rotation = -45,
        opacity = 0.3
    )
)
public List<UserDTO> exportWithWatermark() {
    return userService.findAll();
}
```

### 2. 编程式模式（`WatermarkConfig`）

使用 `FastExcelPlus.export(...)` 时，通过 `WatermarkConfig` 链式构造并调用 `.watermark(...)`（参考 `ProgrammaticExportController#watermarkAndChartExport`）：

```java
WatermarkConfig watermark = new WatermarkConfig()
    .setText("fast-excel-plus 内部机密")
    .setFontName("Arial")
    .setFontSize(36)
    .setColor("#CCCCCC")
    .setRotation(-30)
    .setOpacity(0.35)
    .setHorizontalSpacing(200)
    .setVerticalSpacing(150);

FastExcelWeb.writeTo(
    FastExcelPlus.export(chartData)
        .fileName("编程式水印报表")
        .sheetName("销售趋势")
        .dataClass(ChartDataDTO.class)
        .watermark(watermark),
    response
);
```

## `@ExcelWatermark` 属性说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `text` | 水印文本，支持占位符（`${user.name}`、`${date}`、`${time}`、`${datetime}`）与 SpEL 表达式 | `String` | 必填 |
| `enabled` | 是否启用水印（在 `@ExportExcel` 默认注解中为 `false`） | `boolean` | `true` |
| `fontName` | 字体名称 | `String` | `"Arial"` |
| `fontSize` | 字体大小 | `int` | `48` |
| `color` | 水印字体颜色（RGB 十六进制格式，如 `#FF0000`） | `String` | `"#D3D3D3"` |
| `rotation` | 旋转角度（范围 `-90` 到 `90` 度） | `int` | `-45` |
| `opacity` | 透明度（`0.0` 全透明，到 `1.0` 完全不透明） | `double` | `0.3` |
| `horizontalSpacing` | 水印之间的水平间距（像素） | `int` | `200` |
| `verticalSpacing` | 水印之间的垂直间距（像素） | `int` | `150` |
| `startRow` | 水印起始行索引 | `int` | `0` |
| `startColumn` | 水印起始列索引 | `int` | `0` |

::: tip 提示
- 渲染中文水印时，请确保运行环境已安装对应中文字体并在 `fontName` 中显式指定（如 `"Microsoft YaHei"` 或 `"SimSun"`），避免 Linux 容器环境缺少中文字体导致方块乱码。
- 水印绘制基于 POI `XSSFSheet`（`.xlsx` 格式）。
:::
