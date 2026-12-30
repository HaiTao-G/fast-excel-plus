---
title: Watermark
outline: [2, 3]
---

# Watermark

Automatically tile semi-transparent watermarks across exported Excel worksheets to help prevent internal report leaks. Supports both annotation mode (`@ExportExcel(watermark = @ExcelWatermark(...))`) and programmatic configuration (`WatermarkConfig`).

## Basic Usage

### 1. Annotation Mode

Configure the watermark via the `watermark` attribute on `@ExportExcel`, and the framework will automatically apply it to all Sheets:

```java
@GetMapping("/export-watermark")
@ExportExcel(
    name = "Watermarked Report",
    sheets = @Sheet(sheetName = "Data"),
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

### 2. Programmatic Mode (`WatermarkConfig`)

When using `FastExcelPlus.export(...)`, build a `WatermarkConfig` fluently and pass it to `.watermark(...)` (reference: `ProgrammaticExportController#watermarkAndChartExport`):

```java
WatermarkConfig watermark = new WatermarkConfig()
    .setText("fast-excel-plus CONFIDENTIAL")
    .setFontName("Arial")
    .setFontSize(36)
    .setColor("#CCCCCC")
    .setRotation(-30)
    .setOpacity(0.35)
    .setHorizontalSpacing(200)
    .setVerticalSpacing(150);

FastExcelWeb.writeTo(
    FastExcelPlus.export(chartData)
        .fileName("Programmatic Watermark Report")
        .sheetName("Sales Trend")
        .dataClass(ChartDataDTO.class)
        .watermark(watermark),
    response
);
```

## `@ExcelWatermark` Attribute Reference

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `text` | Watermark text; supports placeholders (`${user.name}`, `${date}`, `${time}`, `${datetime}`) and SpEL expressions | `String` | Required |
| `enabled` | Whether the watermark is enabled (`false` in `@ExportExcel`'s default annotation) | `boolean` | `true` |
| `fontName` | Font family name | `String` | `"Arial"` |
| `fontSize` | Font size | `int` | `48` |
| `color` | Watermark font color (RGB hex format, e.g. `#FF0000`) | `String` | `"#D3D3D3"` |
| `rotation` | Rotation angle in degrees (range: `-90` to `90`) | `int` | `-45` |
| `opacity` | Opacity (`0.0` = fully transparent, `1.0` = fully opaque) | `double` | `0.3` |
| `horizontalSpacing` | Horizontal spacing between tiled watermarks (in pixels) | `int` | `200` |
| `verticalSpacing` | Vertical spacing between tiled watermarks (in pixels) | `int` | `150` |
| `startRow` | Starting row index for the watermark | `int` | `0` |
| `startColumn` | Starting column index for the watermark | `int` | `0` |

::: tip Tip
- When rendering Chinese watermarks, ensure the corresponding Chinese font is installed in your runtime environment and explicitly specified in `fontName` (e.g., `"Microsoft YaHei"` or `"SimSun"`) to avoid garbled boxes in Linux containers lacking CJK fonts.
- Watermark rendering is based on Apache POI `XSSFSheet` (`.xlsx` format).
:::
