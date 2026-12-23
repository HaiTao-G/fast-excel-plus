# Sheet 样式与冻结窗格

通过类级注解 `@ExcelSheetStyle`，可以为导出的 Sheet 一键配置**冻结窗格**、**表头自动筛选**、**默认列宽**、**缩放比例**以及**网格线显隐**，无需编写任何 POI 代码。

## 基本使用

将 `@ExcelSheetStyle` 标注在导出实体类上：

```java
@Data
@ExcelSheetStyle(
    freezeRow = 1,          // 冻结第 1 行（表头行）
    freezeColumn = 2,       // 冻结前 2 列
    autoFilter = true,      // 开启表头下拉筛选
    defaultColumnWidth = 18,// 设置默认列宽（字符数）
    zoomScale = 100,        // 视图缩放比例（10 ~ 400）
    showGridLines = true    // 显示网格线
)
public class SalesReportDTO {

    @ExcelProperty("区域")
    private String region;

    @ExcelProperty("负责人")
    private String owner;

    @ExcelProperty("销售额")
    private BigDecimal sales;

    @ExcelProperty("同比增长")
    private String growthRate;
}
```

## `@ExcelSheetStyle` 属性说明

| 属性 | 类型 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- |
| `freezeRow` | `int` | `0` | 从顶部开始冻结的行数（`1` 表示冻结表头行） |
| `freezeColumn` | `int` | `0` | 从左侧开始冻结的列数（`1` 表示冻结第 1 列） |
| `autoFilter` | `boolean` | `false` | 是否为表头开启 Excel 自动筛选下拉箭头 |
| `autoFilterStartRow` | `int` | `0` | 自动筛选的起始行（从 `0` 开始） |
| `defaultColumnWidth` | `int` | `-1` | 默认列宽（单位为字符数，`-1` 保持默认） |
| `zoomScale` | `int` | `100` | 工作表默认显示缩放百分比（`10` ~ `400`） |
| `showGridLines` | `boolean` | `true` | 是否显示单元格网格线 |

::: tip 编程式同样生效
无论使用 `@ExportExcel` 注解导出还是 `FastExcelPlus.export(list)` 编程式导出，只要实体类标注了 `@ExcelSheetStyle`，底层引擎都会自动注册 `ExcelSheetStyleWriteHandler` 使其生效。
:::
