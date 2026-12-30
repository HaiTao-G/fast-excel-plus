---
title: Conditional Formatting
outline: [2, 3]
---

# Conditional Formatting

`@ConditionalFormat` applies native Excel conditional formatting rules to columns, supporting icon sets (traffic lights, arrows, flags, five-quarter ratings, etc.), data bars, color scales, above/below average, Top/Bottom N, and custom formulas. The annotation supports `@Repeatable` (with container annotation `@ConditionalFormats`), allowing multiple rules to be stacked on the same field.

## Entity Configuration Examples

### 1. Icon Set (`ICON_SET`) Example

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PerformanceDataDTO {

    @ExcelProperty(value = "Employee", index = 0)
    private String employeeName;

    @ExcelProperty(value = "Department", index = 1)
    private String department;

    // 1. Three traffic lights icon set
    @ExcelProperty(value = "Score", index = 2)
    @ConditionalFormat(
        type = ConditionalFormat.FormatType.ICON_SET,
        iconSet = ConditionalFormat.IconSetType.THREE_TRAFFIC_LIGHTS_1
    )
    private Integer score;

    // 2. Three trend arrows icon set
    @ExcelProperty(value = "Sales Amount", index = 3)
    @ConditionalFormat(
        type = ConditionalFormat.FormatType.ICON_SET,
        iconSet = ConditionalFormat.IconSetType.THREE_ARROWS
    )
    private BigDecimal sales;

    // 3. Three flags icon set
    @ExcelProperty(value = "Completion Rate", index = 4)
    @ConditionalFormat(
        type = ConditionalFormat.FormatType.ICON_SET,
        iconSet = ConditionalFormat.IconSetType.THREE_FLAGS
    )
    private Double completionRate;

    // 4. Five quarters icon set
    @ExcelProperty(value = "Rating", index = 5)
    @ConditionalFormat(
        type = ConditionalFormat.FormatType.ICON_SET,
        iconSet = ConditionalFormat.IconSetType.FIVE_QUARTERS
    )
    private Integer rating;
}
```

### 2. Stacking Multiple Rules (`@ConditionalFormats` Repeatable Annotation)

You can annotate the same field with multiple `@ConditionalFormat` annotations directly (or wrap them explicitly in `@ConditionalFormats`):

```java
@ExcelProperty("Revenue")
@ConditionalFormat(
    type = ConditionalFormat.FormatType.ABOVE_AVERAGE,
    fillColor = "#C6EFCE",
    fontColor = "#006100"
)
@ConditionalFormat(
    type = ConditionalFormat.FormatType.TOP_PERCENT,
    rank = 10,
    fillColor = "#FFC7CE",
    fontColor = "#9C0006"
)
private BigDecimal revenue;
```

## Export Usage

### 1. Declarative Annotation (`@ExportExcel`)

Annotate the Controller method with `@ExportExcel` (and specify `ConditionalFormatWriteHandler.class` in `writeHandler`):

```java
@GetMapping("/conditional-format")
@ExportExcel(
    name = "Employee-Performance-Conditional-Format",
    sheets = @Sheet(sheetName = "Employee Performance"),
    writeHandler = { ConditionalFormatWriteHandler.class }
)
public List<PerformanceDataDTO> conditionalFormatExport() {
    return testDataService.generatePerformanceData(15);
}
```

### 2. Programmatic Export (`FastExcelPlus.export()`)

`ExcelExportEngine` automatically detects `@ConditionalFormat` / `@ConditionalFormats` annotations on entity fields and registers `ConditionalFormatWriteHandler` at the Workbook level:

```java
FastExcelPlus.export(performanceData)
    .dataClass(PerformanceDataDTO.class)
    .sheetName("Employee Performance")
    .writeTo(outputStream);
```

## `@ConditionalFormat` Attributes

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `type` | Conditional format type: `DATA_BAR`, `COLOR_SCALE`, `ICON_SET`, `ABOVE_AVERAGE`, `BELOW_AVERAGE`, `TOP_N`, `BOTTOM_N`, `TOP_PERCENT`, `BOTTOM_PERCENT`, `DUPLICATE_VALUES`, `UNIQUE_VALUES`, `FORMULA` | `ConditionalFormat.FormatType` | Required |
| `applyToAll` | Whether to apply to all data rows in the column; when `false`, applies only to `startRow` ~ `endRow` | `boolean` | `true` |
| `startRow` | Starting row (1-based, excluding header); only effective when `applyToAll = false` | `int` | `1` |
| `endRow` | Ending row (1-based, excluding header); `-1` means through the last row; only effective when `applyToAll = false` | `int` | `-1` |
| `color` | Data bar color (hex `#RRGGBB`), used for `DATA_BAR` | `String` | `"#4472C4"` |
| `showBarOnly` | Whether to show only the data bar and hide the cell value, used for `DATA_BAR` | `boolean` | `false` |
| `minColor` | Minimum value color (hex `#RRGGBB`), used for `COLOR_SCALE` | `String` | `"#F8696B"` |
| `midColor` | Midpoint value color (hex `#RRGGBB`); leave blank for a 2-color scale, used for `COLOR_SCALE` | `String` | `"#FFEB84"` |
| `maxColor` | Maximum value color (hex `#RRGGBB`), used for `COLOR_SCALE` | `String` | `"#63BE7B"` |
| `iconSet` | Icon set style, used for `ICON_SET` (supports 17 built-in icon sets, see below) | `ConditionalFormat.IconSetType` | `IconSetType.THREE_ARROWS` |
| `reverseIcons` | Whether to reverse the icon set order, used for `ICON_SET` | `boolean` | `false` |
| `showIconOnly` | Whether to show only the icon and hide the cell value, used for `ICON_SET` | `boolean` | `false` |
| `fillColor` | Highlight fill color (hex `#RRGGBB`), used for average/Top-Bottom/duplicate/formula highlight rules | `String` | `"#FFEB9C"` |
| `fontColor` | Highlight font color (hex `#RRGGBB`) | `String` | `"#9C6500"` |
| `rank` | Rank count or percentage value, used for `TOP_N`, `BOTTOM_N`, `TOP_PERCENT`, `BOTTOM_PERCENT` | `int` | `10` |
| `formula` | Custom conditional formatting formula (e.g., `"AND($B2>100, $C2<50)"`), used for `FORMULA` | `String` | `""` |

### `@ConditionalFormats` Container Annotation

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `value` | Array of multiple `@ConditionalFormat` rules on the same field | `ConditionalFormat[]` | Required |

## Common `IconSetType` Enum Values

- **3-Icon Sets**: `THREE_ARROWS`, `THREE_ARROWS_GRAY`, `THREE_FLAGS`, `THREE_TRAFFIC_LIGHTS_1` (unrimmed traffic lights), `THREE_TRAFFIC_LIGHTS_2` (rimmed traffic lights), `THREE_SIGNS`, `THREE_SYMBOLS`, `THREE_SYMBOLS_2`
- **4-Icon Sets**: `FOUR_ARROWS`, `FOUR_ARROWS_GRAY`, `FOUR_RATING`, `FOUR_RED_TO_BLACK`, `FOUR_TRAFFIC_LIGHTS`
- **5-Icon Sets**: `FIVE_ARROWS`, `FIVE_ARROWS_GRAY`, `FIVE_RATING`, `FIVE_QUARTERS`

::: warning Apache POI Compatibility Note
Due to compatibility differences in how Apache POI implements certain advanced OOXML conditional formats (such as `DATA_BAR` and `COLOR_SCALE`), it is recommended to use `ICON_SET` (e.g., `THREE_TRAFFIC_LIGHTS_1`, `THREE_ARROWS`, `THREE_FLAGS`, `FIVE_QUARTERS`) in production for the most consistent visual rendering across Excel and WPS.
:::
