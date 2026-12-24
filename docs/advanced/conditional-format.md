---
title: 条件格式
outline: [2, 3]
---

# 条件格式

`@ConditionalFormat` 用于为 Excel 列应用原生条件格式规则，支持图标集（红绿灯、箭头、旗帜、五格评分等）、数据条、色阶、高于/低于平均值、Top/Bottom N 及自定义公式。该注解支持 `@Repeatable`（容器注解为 `@ConditionalFormats`），可在同一字段上叠加多条规则。

## 实体类配置示例

### 1. 图标集（`ICON_SET`）示例

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PerformanceDataDTO {

    @ExcelProperty(value = "Employee", index = 0)
    private String employeeName;

    @ExcelProperty(value = "Department", index = 1)
    private String department;

    // 1. 三色红绿灯图标集
    @ExcelProperty(value = "Score", index = 2)
    @ConditionalFormat(
        type = ConditionalFormat.FormatType.ICON_SET,
        iconSet = ConditionalFormat.IconSetType.THREE_TRAFFIC_LIGHTS_1
    )
    private Integer score;

    // 2. 三色趋势箭头图标集
    @ExcelProperty(value = "Sales Amount", index = 3)
    @ConditionalFormat(
        type = ConditionalFormat.FormatType.ICON_SET,
        iconSet = ConditionalFormat.IconSetType.THREE_ARROWS
    )
    private BigDecimal sales;

    // 3. 三色旗帜图标集
    @ExcelProperty(value = "Completion Rate", index = 4)
    @ConditionalFormat(
        type = ConditionalFormat.FormatType.ICON_SET,
        iconSet = ConditionalFormat.IconSetType.THREE_FLAGS
    )
    private Double completionRate;

    // 4. 五档四分圆图标集
    @ExcelProperty(value = "Rating", index = 5)
    @ConditionalFormat(
        type = ConditionalFormat.FormatType.ICON_SET,
        iconSet = ConditionalFormat.IconSetType.FIVE_QUARTERS
    )
    private Integer rating;
}
```

### 2. 多规则叠加（`@ConditionalFormats` 可重复注解）

同一个字段可以直接标注多个 `@ConditionalFormat`（或显式包裹在 `@ConditionalFormats` 中）：

```java
@ExcelProperty("营收")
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

## 导出调用方式

### 1. 声明式注解（`@ExportExcel`）

在 Controller 方法上标注 `@ExportExcel`（并在 `writeHandler` 中指定 `ConditionalFormatWriteHandler.class`）：

```java
@GetMapping("/conditional-format")
@ExportExcel(
    name = "员工绩效-条件格式",
    sheets = @Sheet(sheetName = "员工绩效"),
    writeHandler = { ConditionalFormatWriteHandler.class }
)
public List<PerformanceDataDTO> conditionalFormatExport() {
    return testDataService.generatePerformanceData(15);
}
```

### 2. 编程式导出（`FastExcelPlus.export()`）

`ExcelExportEngine` 会自动检测实体字段上的 `@ConditionalFormat` / `@ConditionalFormats` 注解并在 Workbook 级别自动注册 `ConditionalFormatWriteHandler`：

```java
FastExcelPlus.export(performanceData)
    .dataClass(PerformanceDataDTO.class)
    .sheetName("员工绩效")
    .writeTo(outputStream);
```

## `@ConditionalFormat` 属性说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `type` | 条件格式类型：`DATA_BAR`、`COLOR_SCALE`、`ICON_SET`、`ABOVE_AVERAGE`、`BELOW_AVERAGE`、`TOP_N`、`BOTTOM_N`、`TOP_PERCENT`、`BOTTOM_PERCENT`、`DUPLICATE_VALUES`、`UNIQUE_VALUES`、`FORMULA` | `ConditionalFormat.FormatType` | 必填 |
| `applyToAll` | 是否应用到当前列的所有数据行；为 `false` 时仅应用于 `startRow` ~ `endRow` 范围 | `boolean` | `true` |
| `startRow` | 起始行（从 `1` 开始，不含表头），仅在 `applyToAll = false` 时生效 | `int` | `1` |
| `endRow` | 结束行（从 `1` 开始，不含表头），`-1` 表示至最后一行，仅在 `applyToAll = false` 时生效 | `int` | `-1` |
| `color` | 数据条颜色（十六进制 `#RRGGBB`），用于 `DATA_BAR` | `String` | `"#4472C4"` |
| `showBarOnly` | 是否仅显示数据条而隐藏单元格数值，用于 `DATA_BAR` | `boolean` | `false` |
| `minColor` | 最小值颜色（十六进制 `#RRGGBB`），用于 `COLOR_SCALE` | `String` | `"#F8696B"` |
| `midColor` | 中间值颜色（十六进制 `#RRGGBB`）；留空表示双色色阶，用于 `COLOR_SCALE` | `String` | `"#FFEB84"` |
| `maxColor` | 最大值颜色（十六进制 `#RRGGBB`），用于 `COLOR_SCALE` | `String` | `"#63BE7B"` |
| `iconSet` | 图标集样式，用于 `ICON_SET`（支持 17 种内置图标集，详见下表） | `ConditionalFormat.IconSetType` | `IconSetType.THREE_ARROWS` |
| `reverseIcons` | 是否反转图标集顺序，用于 `ICON_SET` | `boolean` | `false` |
| `showIconOnly` | 是否仅显示图标而隐藏单元格数值，用于 `ICON_SET` | `boolean` | `false` |
| `fillColor` | 高亮填充色（十六进制 `#RRGGBB`），用于平均值/Top-Bottom/重复值/公式等高亮规则 | `String` | `"#FFEB9C"` |
| `fontColor` | 高亮字体颜色（十六进制 `#RRGGBB`） | `String` | `"#9C6500"` |
| `rank` | 排名数量或百分比数值，用于 `TOP_N`、`BOTTOM_N`、`TOP_PERCENT`、`BOTTOM_PERCENT` | `int` | `10` |
| `formula` | 自定义条件格式公式（如 `"AND($B2>100, $C2<50)"`），用于 `FORMULA` | `String` | `""` |

### `@ConditionalFormats` 容器注解

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `value` | 同一字段上的多个 `@ConditionalFormat` 规则数组 | `ConditionalFormat[]` | 必填 |

## 常用 `IconSetType` 枚举值

- **3 图标**：`THREE_ARROWS`、`THREE_ARROWS_GRAY`、`THREE_FLAGS`、`THREE_TRAFFIC_LIGHTS_1`（无边框红绿灯）、`THREE_TRAFFIC_LIGHTS_2`（带边框红绿灯）、`THREE_SIGNS`、`THREE_SYMBOLS`、`THREE_SYMBOLS_2`
- **4 图标**：`FOUR_ARROWS`、`FOUR_ARROWS_GRAY`、`FOUR_RATING`、`FOUR_RED_TO_BLACK`、`FOUR_TRAFFIC_LIGHTS`
- **5 图标**：`FIVE_ARROWS`、`FIVE_ARROWS_GRAY`、`FIVE_RATING`、`FIVE_QUARTERS`

::: warning Apache POI 兼容性说明
受限于底层 Apache POI 对部分 OOXML 高级条件格式（如 `DATA_BAR` 数据条和 `COLOR_SCALE` 色阶）的兼容实现差异，实际生产环境中推荐使用 `ICON_SET`（如 `THREE_TRAFFIC_LIGHTS_1`、`THREE_ARROWS`、`THREE_FLAGS`、`FIVE_QUARTERS`）以获得在 Excel / WPS 中最稳定的视觉呈现效果。
:::
