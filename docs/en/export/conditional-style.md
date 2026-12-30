---
title: Conditional Styling
outline: [2, 3]
---

# Conditional Styling

`@ConditionalStyle` automatically applies different cell styles (background color, foreground color, font color, bold, font size, alignment, etc.) based on actual cell values. It is ideal for scenarios such as grade alerts, task status highlighting, and sales tier indicators.

## Entity Configuration Example

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ConditionalStyleDTO {

    @ExcelProperty("Student Name")
    private String studentName;

    @ExcelProperty("Exam Score")
    @ConditionalStyle(conditions = {
        @Condition(value = ">=90", style = @CellStyleDef(backgroundColor = "#00FF00", bold = true)),
        @Condition(value = ">=60", style = @CellStyleDef(backgroundColor = "#FFFF00")),
        @Condition(value = "<60",  style = @CellStyleDef(backgroundColor = "#FF0000", fontColor = "#FFFFFF"))
    })
    private Integer score;

    @ExcelProperty("Task Status")
    @ConditionalStyle(conditions = {
        @Condition(value = "Completed", style = @CellStyleDef(backgroundColor = "#00FF00", fontColor = "#FFFFFF")),
        @Condition(value = "In Progress", style = @CellStyleDef(backgroundColor = "#FFFF00")),
        @Condition(value = "Cancelled", style = @CellStyleDef(backgroundColor = "#808080", fontColor = "#FFFFFF"))
    })
    private String status;

    @ExcelProperty("Sales Amount")
    @ConditionalStyle(conditions = {
        @Condition(value = ">=10000", style = @CellStyleDef(backgroundColor = "#FFD700", bold = true)),
        @Condition(value = ">=5000",  style = @CellStyleDef(backgroundColor = "#87CEEB"))
    })
    private BigDecimal salesAmount;

    @ExcelProperty("Grade")
    @ConditionalStyle(conditions = {
        @Condition(value = "regex:^A.*", style = @CellStyleDef(backgroundColor = "#00FF00", bold = true)),
        @Condition(value = "regex:^B.*", style = @CellStyleDef(backgroundColor = "#FFFF00")),
        @Condition(value = "regex:^C.*", style = @CellStyleDef(backgroundColor = "#FFA500"))
    })
    private String grade;
}
```

## Supported Condition Expressions

| Expression Type | Syntax | Example |
| :--- | :--- | :--- |
| Exact match | Target value directly | `"Completed"` |
| Greater than / Greater than or equal | `>value` / `>=value` | `">100"`, `">=90"` |
| Less than / Less than or equal | `<value` / `<=value` | `"<60"`, `"<=90"` |
| Range interval | `[min,max]` or `(min,max)` | `"[60,90]"` |
| Regular expression | `regex:pattern` | `"regex:^A.*"` |
| SpEL expression | `spel:expression` | `"spel:#value > 100 and #value < 200"` |

## Export Usage

### 1. Declarative Annotation (`@ExportExcel`)

Annotate the controller method with `@ExportExcel` (you may also explicitly specify `ConditionalStyleWriteHandler.class` in `writeHandler`):

```java
@GetMapping("/conditional-style")
@ExportExcel(
    name = "Conditional Style Example",
    sheets = @Sheet(sheetName = "Conditional Style Example"),
    writeHandler = { ConditionalStyleWriteHandler.class }
)
public List<ConditionalStyleDTO> conditionalStyleExport() {
    return testDataService.generateConditionalStyleData(20);
}
```

### 2. Programmatic Export (`FastExcelPlus.export()`)

`ExcelExportEngine` automatically detects `@ConditionalStyle` annotations on entity fields and registers `ConditionalStyleWriteHandler`, so you can export directly:

```java
FastExcelPlus.export(dataList)
    .dataClass(ConditionalStyleDTO.class)
    .sheetName("Conditional Style Example")
    .writeTo(outputStream);
```

## Annotation Attributes

### `@ConditionalStyle`

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `conditions` | Array of conditions and their corresponding style definitions | `Condition[]` | Required |
| `enabled` | Whether conditional styling is enabled; set to `false` to temporarily disable | `boolean` | `true` |

### `@Condition`

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `value` | Condition matching expression (supports exact match, `>`, `<`, `>=`, `<=`, ranges, regex `regex:`, and SpEL `spel:`) | `String` | Required |
| `style` | Cell style definition applied when the condition matches | `CellStyleDef` | Required |
| `priority` | Condition priority when multiple conditions match simultaneously; lower values have higher priority | `int` | `0` |

### `@CellStyleDef`

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `foregroundColor` | Foreground color in hex format (e.g., `"#FF0000"`); empty string leaves it unset | `String` | `""` |
| `backgroundColor` | Background color in hex format (e.g., `"#00FF00"`); empty string leaves it unset | `String` | `""` |
| `fillPattern` | Fill pattern corresponding to POI `FillPatternType` code (`1` = `SOLID_FOREGROUND`) | `short` | `1` |
| `fontColor` | Font color in hex format (e.g., `"#FFFFFF"`); empty string leaves it unset | `String` | `""` |
| `bold` | Whether the font is bold | `boolean` | `false` |
| `fontSize` | Font size in points; `-1` uses the default font size | `short` | `-1` |
| `horizontalAlignment` | Horizontal alignment (POI codes: `1`=LEFT, `2`=CENTER, `3`=RIGHT; `-1` leaves it unset) | `short` | `-1` |
| `verticalAlignment` | Vertical alignment (POI codes: `0`=TOP, `1`=CENTER, `2`=BOTTOM; `-1` leaves it unset) | `short` | `-1` |
