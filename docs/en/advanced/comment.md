---
title: Cell Comments
outline: [2, 3]
---

# Cell Comments

`@ExcelComment` adds Excel comments to header cells or data cells (displaying a small red triangle in the top-right corner of the cell, visible on hover or permanently). It is ideal for import template instructions, field definitions, and dynamic per-row remarks.

## Entity Configuration Example

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CommentDataDTO {

    @ExcelProperty(value = "Product ID", index = 0)
    @ExcelComment(
        headerComment = "Unique product identifier\nFormat: P + 4 digits",
        author = "System Admin"
    )
    private String productId;

    @ExcelProperty(value = "Product Name", index = 1)
    @ExcelComment(
        headerComment = "Official product name\nMust be unique",
        author = "Product Manager"
    )
    private String productName;

    @ExcelProperty(value = "Price (USD)", index = 2)
    @ExcelComment(
        headerComment = "Retail price in US Dollars\nIncludes taxes",
        author = "Finance Dept",
        width = 4,
        height = 3
    )
    private BigDecimal price;

    @ExcelProperty(value = "Stock", index = 3)
    @ExcelComment(
        headerComment = "Current inventory\nUpdated daily",
        dataComment = "Current stock: {value} (Row {row})",
        author = "Warehouse",
        visible = false,
        applyToAll = true
    )
    private Integer stock;
}
```

::: tip Dynamic Placeholder Support
`dataComment` supports the following built-in placeholders:
- `{value}`: The value of the current cell
- `{row}`: The current row number
- `{col}`: The current column letter (e.g., `A`, `B`)
:::

## Export Usage

When any field on an entity is annotated with `@ExcelComment`, `ExcelExportEngine` **automatically detects and registers `ExcelCommentWriteHandler`** and switches to `inMemory(true)` mode to support writing comments to `XSSFSheet`—no manual handler registration is required.

### 1. Declarative Annotation (`@ExportExcel`)

```java
@GetMapping("/comment")
@ExportExcel(
    name = "Product-List-With-Comments",
    sheets = @Sheet(sheetName = "Product Catalog")
)
public List<CommentDataDTO> commentExport() {
    return productService.listComments();
}
```

### 2. Programmatic Export (`FastExcelPlus.export()`)

```java
FastExcelPlus.export(products)
    .dataClass(CommentDataDTO.class)
    .sheetName("Product Catalog")
    .writeTo(outputStream);
```

## `@ExcelComment` Attributes

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `headerComment` | Comment text for the header cell; leave blank to omit the header comment | `String` | `""` |
| `dataComment` | Comment template for data cells, supporting `{value}`, `{row}`, and `{col}` placeholders; leave blank to omit data comments | `String` | `""` |
| `author` | Comment author name | `String` | `"System"` |
| `width` | Comment box width (in columns) | `int` | `2` |
| `height` | Comment box height (in rows) | `int` | `3` |
| `visible` | Whether the comment is always visible (`false` shows on hover only; `true` keeps it permanently visible) | `boolean` | `false` |
| `applyToAll` | Whether to apply `dataComment` to all data rows; when `false`, applies only to `startRow` ~ `endRow` | `boolean` | `false` |
| `startRow` | Starting data row for comments (1-based, excluding header); only effective when `applyToAll = false` | `int` | `1` |
| `endRow` | Ending data row for comments (1-based, excluding header); `-1` means through the last row; only effective when `applyToAll = false` | `int` | `-1` |
