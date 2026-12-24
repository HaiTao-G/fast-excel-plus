---
title: 条件样式
outline: [2, 3]
---

# 条件样式

`@ConditionalStyle` 根据单元格的实际值自动应用不同的单元格样式（背景色、前景色、字体颜色、加粗、字号、对齐方式等），适用于成绩预警、任务状态高亮、销售额分级等场景。

## 实体类配置示例

```java
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ConditionalStyleDTO {

    @ExcelProperty("学生姓名")
    private String studentName;

    @ExcelProperty("考试分数")
    @ConditionalStyle(conditions = {
        @Condition(value = ">=90", style = @CellStyleDef(backgroundColor = "#00FF00", bold = true)),
        @Condition(value = ">=60", style = @CellStyleDef(backgroundColor = "#FFFF00")),
        @Condition(value = "<60",  style = @CellStyleDef(backgroundColor = "#FF0000", fontColor = "#FFFFFF"))
    })
    private Integer score;

    @ExcelProperty("任务状态")
    @ConditionalStyle(conditions = {
        @Condition(value = "已完成", style = @CellStyleDef(backgroundColor = "#00FF00", fontColor = "#FFFFFF")),
        @Condition(value = "进行中", style = @CellStyleDef(backgroundColor = "#FFFF00")),
        @Condition(value = "已取消", style = @CellStyleDef(backgroundColor = "#808080", fontColor = "#FFFFFF"))
    })
    private String status;

    @ExcelProperty("销售额")
    @ConditionalStyle(conditions = {
        @Condition(value = ">=10000", style = @CellStyleDef(backgroundColor = "#FFD700", bold = true)),
        @Condition(value = ">=5000",  style = @CellStyleDef(backgroundColor = "#87CEEB"))
    })
    private BigDecimal salesAmount;

    @ExcelProperty("等级")
    @ConditionalStyle(conditions = {
        @Condition(value = "regex:^A.*", style = @CellStyleDef(backgroundColor = "#00FF00", bold = true)),
        @Condition(value = "regex:^B.*", style = @CellStyleDef(backgroundColor = "#FFFF00")),
        @Condition(value = "regex:^C.*", style = @CellStyleDef(backgroundColor = "#FFA500"))
    })
    private String grade;
}
```

## 条件表达式支持

| 表达式类型 | 格式 | 示例 |
| :--- | :--- | :--- |
| 精确匹配 | 直接写目标值 | `"已完成"` |
| 大于 / 大于等于 | `>值` / `>=值` | `">100"`、`">=90"` |
| 小于 / 小于等于 | `<值` / `<=值` | `"<60"`、`<=90` |
| 区间范围 | `[min,max]` 或 `(min,max)` | `"[60,90]"` |
| 正则表达式 | `regex:表达式` | `"regex:^A.*"` |
| SpEL 表达式 | `spel:表达式` | `"spel:#value > 100 and #value < 200"` |

## 导出调用方式

### 1. 声明式注解（`@ExportExcel`）

在 Controller 方法上标注 `@ExportExcel`（也可显式在 `writeHandler` 中指定 `ConditionalStyleWriteHandler.class`）：

```java
@GetMapping("/conditional-style")
@ExportExcel(
    name = "条件样式示例",
    sheets = @Sheet(sheetName = "条件样式示例"),
    writeHandler = { ConditionalStyleWriteHandler.class }
)
public List<ConditionalStyleDTO> conditionalStyleExport() {
    return testDataService.generateConditionalStyleData(20);
}
```

### 2. 编程式导出（`FastExcelPlus.export()`）

`ExcelExportEngine` 会自动检测实体字段上的 `@ConditionalStyle` 注解并注册 `ConditionalStyleWriteHandler`，直接调用即可：

```java
FastExcelPlus.export(dataList)
    .dataClass(ConditionalStyleDTO.class)
    .sheetName("条件样式示例")
    .writeTo(outputStream);
```

## 注解属性说明

### `@ConditionalStyle`

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `conditions` | 条件与对应样式的配置数组 | `Condition[]` | 必填 |
| `enabled` | 是否启用条件样式，设为 `false` 可临时禁用 | `boolean` | `true` |

### `@Condition`

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `value` | 条件匹配表达式（支持精确匹配、`>`、`<`、`>=`、`<=`、区间、正则 `regex:`、SpEL `spel:`） | `String` | 必填 |
| `style` | 满足条件时应用的单元格样式定义 | `CellStyleDef` | 必填 |
| `priority` | 条件优先级，多条件同时满足时生效；数值越小优先级越高 | `int` | `0` |

### `@CellStyleDef`

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `foregroundColor` | 前景色，十六进制格式（如 `"#FF0000"`），空字符串表示不设置 | `String` | `""` |
| `backgroundColor` | 背景色，十六进制格式（如 `"#00FF00"`），空字符串表示不设置 | `String` | `""` |
| `fillPattern` | 填充模式，对应 POI `FillPatternType` 编码（`1` 为 `SOLID_FOREGROUND`） | `short` | `1` |
| `fontColor` | 字体颜色，十六进制格式（如 `"#FFFFFF"`），空字符串表示不设置 | `String` | `""` |
| `bold` | 字体是否加粗 | `boolean` | `false` |
| `fontSize` | 字体大小（磅），`-1` 表示使用默认字号 | `short` | `-1` |
| `horizontalAlignment` | 水平对齐方式（POI 编码：`1`=LEFT、`2`=CENTER、`3`=RIGHT，`-1` 不设置） | `short` | `-1` |
| `verticalAlignment` | 垂直对齐方式（POI 编码：`0`=TOP、`1`=CENTER、`2`=BOTTOM，`-1` 不设置） | `short` | `-1` |
