---
title: Merge Cells
outline: [2, 3]
---

# Merge Cells

`@ExcelMerge` marks columns whose consecutive identical values should be vertically merged during export. It supports cascading dependencies via `dependOn` (e.g., Department → Name → Position), making it ideal for grouped detail reports.

## Entity Configuration

```java
@Data
public class EmployeeDTO {

    @ExcelProperty(value = "Department", index = 0)
    @ExcelMerge  // Mark field for vertical merging
    private String department;

    @ExcelProperty(value = "Name", index = 1)
    @ExcelMerge(dependOn = "department")  // Depends on department: merge name only when department is identical
    private String name;

    @ExcelProperty(value = "Position", index = 2)
    @ExcelMerge(dependOn = "name")  // Depends on name: merge position only when name is identical
    private String position;

    @ExcelProperty(value = "Salary", index = 3)
    private BigDecimal salary;

    @ExcelProperty(value = "Join Date", index = 4)
    private String joinDate;
}
```

### Example Export Result

| Department | Name | Position | Salary |
| :--- | :--- | :--- | :--- |
| Engineering | Alice | Java Engineer | 15000 |
| *(merged)* | *(merged)* | Frontend Engineer | 12000 |
| *(merged)* | Bob | Python Engineer | 14000 |
| Marketing | Charlie | Marketing Specialist | 8000 |

## Enabling Cell Merging

In addition to annotating entity fields with `@ExcelMerge`, you must enable the merge switch (`autoMerge = true`).

### 1. Declarative Annotations (`@ExportExcel` / `@Sheet`)

Enable `autoMerge = true` at the `@Sheet` level (recommended, applies only to the current sheet) or globally on `@ExportExcel`:

```java
@GetMapping("/merge")
@ExportExcel(
    name = "DepartmentEmployees",
    sheets = @Sheet(
        sheetName = "Employee Info",
        autoMerge = true  // Enable auto-merge at the sheet level
    )
)
public List<EmployeeDTO> mergeExport() {
    return testDataService.generateEmployees(20);
}
```

### 2. Programmatic Export (`FastExcelPlus.export()`)

For programmatic exports, enable merging with `.sheetAutoMerge(true)` (current sheet level) or `.autoMerge(true)` (global level):

```java
// Single-sheet programmatic merge
FastExcelPlus.export(employees)
    .dataClass(EmployeeDTO.class)
    .sheetName("Employee Info")
    .sheetAutoMerge(true)
    .writeTo(outputStream);

// Multi-sheet selective merge
FastExcelPlus.export()
    .sheet("Employee Info", EmployeeDTO.class, employees).sheetAutoMerge(true)
    .sheet("Summary Data", SummaryDTO.class, summaries)
    .writeTo(outputStream);
```

## `@ExcelMerge` Attributes

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `enabled` | Whether cell merging is enabled for this field; set to `false` to temporarily disable | `boolean` | `true` |
| `dependOn` | Array of dependent field names; this field is merged only when all dependent fields also have identical values in adjacent rows | `String[]` | `{}` |

## Merge Switch Configuration

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `@ExportExcel(autoMerge)` | Globally enables auto-merging for all sheets | `boolean` | `false` |
| `@Sheet(autoMerge)` | Enables auto-merging for the current sheet (takes precedence over `@ExportExcel`) | `boolean` | `false` |
| `FastExcelPlusBuilder.autoMerge(boolean)` | Programmatically enables auto-merging globally | `boolean` | `false` |
| `FastExcelPlusBuilder.sheetAutoMerge(boolean)` | Programmatically enables auto-merging for the current sheet | `boolean` | `false` |

::: warning Notes
Auto-merge only applies to **adjacent rows with identical values**. It is recommended to sort your export query by the merge fields in order (e.g., SQL `ORDER BY department, name`) so that identical groups are not split apart.
:::
