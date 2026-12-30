---
title: Multi-Sheet Export
outline: [2, 3]
---

# 📑 Multi-Sheet Export

To export multiple sheets, configure multiple `@Sheet` entries inside `@ExportExcel(sheets = { ... })` and return `List<List<?>>` from the controller method. Each element in the outer list corresponds in order to the data for one sheet.

## Basic Usage

```java
@GetMapping("/multi-sheet")
@ExportExcel(
    name = "ComprehensiveReport",
    sheets = {
        @Sheet(sheetName = "User Info", clazz = UserDTO.class),
        @Sheet(sheetName = "Order Info", clazz = OrderDTO.class)
    }
)
public List<List<?>> multiSheetExport(
    @RequestParam(defaultValue = "10") int userCount,
    @RequestParam(defaultValue = "20") int orderCount
) {
    List<UserDTO> users = testDataService.generateUsers(userCount);
    List<OrderDTO> orders = testDataService.generateOrders(orderCount);
    return Arrays.asList(users, orders);
}
```

## Multi-Sheet Export with Empty Data

When some or all sheets have no data, as long as `clazz` is configured on the corresponding `@Sheet`, the empty sheets will still generate complete headers:

```java
@GetMapping("/multi-sheet-empty")
@ExportExcel(
    name = "ComprehensiveReport-Empty",
    sheets = {
        @Sheet(sheetName = "User Info", clazz = UserDTO.class),
        @Sheet(sheetName = "Order Info", clazz = OrderDTO.class)
    }
)
public List<List<?>> multiSheetEmptyExport() {
    return Arrays.asList(
        Collections.emptyList(), // Empty user data, headers preserved
        Collections.emptyList()  // Empty order data, headers preserved
    );
}
```

## Per-Sheet Custom Behavior

Each `@Sheet` can independently control included/excluded fields, auto-merge, annotated-only export, and data validation row ranges. Sheet-level settings take precedence over global `@ExportExcel` settings:

```java
@GetMapping("/multi-sheet-custom")
@ExportExcel(
    name = "DepartmentReport",
    sheets = {
        @Sheet(
            sheetNo = 0,
            sheetName = "Employee Info",
            clazz = EmployeeDTO.class,
            autoMerge = true,
            excludes = {"remark"}
        ),
        @Sheet(
            sheetNo = 1,
            sheetName = "Validation Template",
            clazz = DataValidationDTO.class,
            onlyExcelProperty = true,
            validationStartRow = 1,
            validationEndRow = 1000
        )
    }
)
public List<List<?>> customMultiSheet() {
    return Arrays.asList(
        testDataService.generateEmployees(20),
        testDataService.generateDataValidationData(10)
    );
}
```

## `@Sheet` Annotation Parameters

For the full list of global `@ExportExcel` parameters, see [Basic Export](/en/export/basic-export). Below is a summary of commonly used `@Sheet` attributes in multi-sheet scenarios:

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `sheetNo` | Sheet index (0-based; `-1` assigns automatically in declaration order) | `int` | `-1` |
| `sheetName` | Sheet name | `String` | Required |
| `clazz` | Data entity class (required to generate headers when exporting empty data) | `Class<?>` | `Void.class` |
| `includes` | Array of field names to include in this sheet | `String[]` | `{}` |
| `excludes` | Array of field names to exclude from this sheet | `String[]` | `{}` |
| `headGenerateClass` | Custom header generator for this sheet | `Class<? extends HeadGenerator>` | `HeadGenerator.class` |
| `onlyExcelProperty` | Whether to export only fields annotated with `@ExcelProperty` in this sheet | `boolean` | `false` |
| `autoMerge` | Whether to automatically merge cells with identical values annotated with `@ExcelMerge` in this sheet | `boolean` | `false` |
| `validationStartRow` | Starting row for data validation (0-based; `-1` uses the default first data row) | `int` | `-1` |
| `validationEndRow` | Ending row for data validation (0-based; `-1` uses the default last row) | `int` | `-1` |

::: tip Advanced Usage
If you need to export master-detail structures with automatic cross-sheet hyperlinks, see [Multi-Sheet Linked Export](/en/advanced/multi-sheet-linked).
:::
