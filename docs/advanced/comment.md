---
title: 单元格批注
outline: [2, 3]
---

# 单元格批注

`@ExcelComment` 用于为表头单元格或数据单元格添加 Excel 批注（单元格右上角显示红色小三角，鼠标悬停或常驻显示说明文本），适用于导入模板填写说明、字段口径解释、数据动态备注等场景。

## 实体类配置示例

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
        dataComment = "当前库存：{value}（第 {row} 行）",
        author = "Warehouse",
        visible = false,
        applyToAll = true
    )
    private Integer stock;
}
```

::: tip 动态占位符支持
`dataComment` 支持以下内置占位符：
- `{value}`：当前单元格的值
- `{row}`：当前行号
- `{col}`：当前列字母（如 `A`、`B`）
:::

## 导出调用方式

当实体字段上标注了 `@ExcelComment` 时，`ExcelExportEngine` 会**自动检测并注册 `ExcelCommentWriteHandler`**，同时自动切换为 `inMemory(true)` 模式以支持 `XSSFSheet` 批注写入，无需手动注册处理器。

### 1. 声明式注解（`@ExportExcel`）

```java
@GetMapping("/comment")
@ExportExcel(
    name = "商品清单-带批注",
    sheets = @Sheet(sheetName = "商品目录")
)
public List<CommentDataDTO> commentExport() {
    return productService.listComments();
}
```

### 2. 编程式导出（`FastExcelPlus.export()`）

```java
FastExcelPlus.export(products)
    .dataClass(CommentDataDTO.class)
    .sheetName("商品目录")
    .writeTo(outputStream);
```

## `@ExcelComment` 属性说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `headerComment` | 表头单元格的批注内容；留空则不为表头添加批注 | `String` | `""` |
| `dataComment` | 数据单元格的批注模板，支持 `{value}`、`{row}`、`{col}` 占位符；留空则不添加数据批注 | `String` | `""` |
| `author` | 批注作者名称 | `String` | `"System"` |
| `width` | 批注框宽度（单位：列数） | `int` | `2` |
| `height` | 批注框高度（单位：行数） | `int` | `3` |
| `visible` | 批注是否始终可见（`false` 仅鼠标悬停显示，`true` 常驻显示） | `boolean` | `false` |
| `applyToAll` | 是否将 `dataComment` 应用到所有数据行；为 `false` 时仅应用于 `startRow` ~ `endRow` 范围 | `boolean` | `false` |
| `startRow` | 数据批注起始行（从 `1` 开始，不含表头），仅在 `applyToAll = false` 时生效 | `int` | `1` |
| `endRow` | 数据批注结束行（从 `1` 开始，不含表头），`-1` 表示至最后一行，仅在 `applyToAll = false` 时生效 | `int` | `-1` |
