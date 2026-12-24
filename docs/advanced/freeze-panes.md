---
title: Sheet 样式与冻结窗格
outline: [2, 3]
---

# Sheet 样式与冻结窗格

通过类级注解 `@ExcelSheetStyle`，可以为导出的 Sheet 一键配置**冻结窗格**、**表头自动筛选**、**默认列宽**、**缩放比例**以及**网格线显隐**，无需编写任何 POI 代码。

## 基本使用

将 `@ExcelSheetStyle` 标注在导出实体类上（也支持继承自父类）：

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
@ExcelSheetStyle(
    freezeRow = 1,              // 冻结第 1 行（表头行）
    freezeColumn = 2,           // 冻结前 2 列
    autoFilter = true,          // 开启表头下拉筛选
    autoFilterStartRow = 0,     // 自动筛选起始行（从 0 开始）
    defaultColumnWidth = 18,    // 默认列宽（字符数）
    zoomScale = 110,            // 视图缩放比例（10 ~ 400）
    showGridLines = true        // 显示网格线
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

常见精简配置（仅冻结表头 + 开启自动筛选 + 设定默认列宽）：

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

## 导出调用方式

无论使用声明式 `@ExportExcel` 还是编程式 `FastExcelPlus.export()`，只要实体类（或其父类）标注了 `@ExcelSheetStyle`，`ExcelExportEngine` 都会**自动检测并注册 `ExcelSheetStyleWriteHandler`**，无需手动注册处理器。

### 1. 声明式注解（`@ExportExcel`）

```java
@GetMapping("/sheet-style")
@ExportExcel(
    name = "数据列表-冻结筛选",
    sheets = @Sheet(sheetName = "数据列表")
)
public List<FormulaDataDTO> sheetStyleExport() {
    return testDataService.generateFormulaData(20);
}
```

### 2. 编程式导出（`FastExcelPlus.export()`）

```java
FastExcelPlus.export(dataList)
    .dataClass(FormulaDataDTO.class)
    .sheetName("数据列表")
    .writeTo(outputStream);
```

## `@ExcelSheetStyle` 属性说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `freezeRow` | 从顶部开始冻结的行数（`0` 不冻结，`1` 冻结表头行，`2` 冻结前 2 行） | `int` | `0` |
| `freezeColumn` | 从左侧开始冻结的列数（`0` 不冻结，`1` 冻结第 1 列，`2` 冻结前 2 列） | `int` | `0` |
| `autoFilter` | 是否在表头行开启 Excel 自动筛选下拉箭头 | `boolean` | `false` |
| `autoFilterStartRow` | 自动筛选的起始行索引（从 `0` 开始），仅当 `autoFilter = true` 时生效 | `int` | `0` |
| `defaultColumnWidth` | 全局默认列宽（单位为字符数，Excel 默认约 8.43；`-1` 表示保持默认行为） | `int` | `-1` |
| `zoomScale` | 工作表默认视图缩放百分比，取值范围 `10` ~ `400` | `int` | `100` |
| `showGridLines` | 是否显示工作表网格线（`true` 显示，`false` 隐藏） | `boolean` | `true` |
