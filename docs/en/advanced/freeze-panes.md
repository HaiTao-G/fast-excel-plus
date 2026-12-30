---
title: Sheet Styles & Freeze Panes
outline: [2, 3]
---

# Sheet Styles & Freeze Panes

With the class-level annotation `@ExcelSheetStyle`, you can configure **freeze panes**, **header auto-filter**, **default column width**, **zoom scale**, and **gridline visibility** for an exported Sheet in one place—without writing any Apache POI code.

## Basic Usage

Place `@ExcelSheetStyle` on your export entity class (inheritance from a superclass is also supported):

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
@ExcelSheetStyle(
    freezeRow = 1,              // Freeze the 1st row (header row)
    freezeColumn = 2,           // Freeze the first 2 columns
    autoFilter = true,          // Enable header dropdown auto-filter
    autoFilterStartRow = 0,     // Auto-filter start row (0-based)
    defaultColumnWidth = 18,    // Default column width (in characters)
    zoomScale = 110,            // View zoom scale (10 ~ 400)
    showGridLines = true        // Show gridlines
)
public class EmployeeData {

    @ExcelProperty(value = "Employee ID", index = 0)
    private String employeeId;

    @ExcelProperty(value = "Name", index = 1)
    private String name;

    @ExcelProperty(value = "Department", index = 2)
    private String department;

    @ExcelProperty(value = "Salary", index = 3)
    private BigDecimal salary;
}
```

Common minimal configuration (freeze header row + enable auto-filter + set default column width):

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
@ExcelSheetStyle(
    freezeRow = 1,
    autoFilter = true,
    defaultColumnWidth = 15
)
public class FormulaDataDTO {
    @ExcelProperty(value = "Product Name", index = 0)
    private String productName;

    @ExcelProperty(value = "Unit Price", index = 1)
    private BigDecimal unitPrice;

    @ExcelProperty(value = "Quantity", index = 2)
    private Integer quantity;
}
```

## Export Invocation

Whether using declarative `@ExportExcel` or programmatic `FastExcelPlus.export()`, as long as the entity class (or its superclass) is annotated with `@ExcelSheetStyle`, `ExcelExportEngine` **automatically detects and registers `ExcelSheetStyleWriteHandler`**—no manual handler registration is required.

### 1. Declarative Annotation (`@ExportExcel`)

```java
@GetMapping("/sheet-style")
@ExportExcel(
    name = "Data List - Freeze & Filter",
    sheets = @Sheet(sheetName = "Data List")
)
public List<FormulaDataDTO> sheetStyleExport() {
    return testDataService.generateFormulaData(20);
}
```

### 2. Programmatic Export (`FastExcelPlus.export()`)

```java
FastExcelPlus.export(dataList)
    .dataClass(FormulaDataDTO.class)
    .sheetName("Data List")
    .writeTo(outputStream);
```

## `@ExcelSheetStyle` Attribute Reference

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `freezeRow` | Number of rows to freeze from the top (`0` = none, `1` = freeze header row, `2` = freeze top 2 rows) | `int` | `0` |
| `freezeColumn` | Number of columns to freeze from the left (`0` = none, `1` = freeze 1st column, `2` = freeze first 2 columns) | `int` | `0` |
| `autoFilter` | Whether to enable Excel auto-filter dropdown arrows on the header row | `boolean` | `false` |
| `autoFilterStartRow` | Starting row index for auto-filter (0-based); only effective when `autoFilter = true` | `int` | `0` |
| `defaultColumnWidth` | Global default column width in characters (Excel default is ~8.43; `-1` keeps default behavior) | `int` | `-1` |
| `zoomScale` | Default worksheet view zoom percentage, ranging from `10` to `400` | `int` | `100` |
| `showGridLines` | Whether to display worksheet gridlines (`true` to show, `false` to hide) | `boolean` | `true` |
