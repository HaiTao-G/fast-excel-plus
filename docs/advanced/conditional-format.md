# 条件格式

高级条件格式，支持数据条、色阶、图标集等。

## 基本使用

```java
@Data
public class PerformanceDTO {
    @ExcelProperty("员工姓名")
    private String name;

    @ExcelProperty("绩效分数")
    @ConditionalFormat(
        type = ConditionalFormat.FormatType.COLOR_SCALE,
        minColor = "#FF0000",
        midColor = "#FFFF00",
        maxColor = "#00FF00"
    )
    private Integer score;

    @ExcelProperty("完成率")
    @ConditionalFormat(
        type = ConditionalFormat.FormatType.DATA_BAR,
        color = "#4472C4"
    )
    private Double completionRate;
}
```

## 如何使用条件格式

在实体字段上配置了 `@ConditionalFormat` 后，需要注册 `ConditionalFormatWriteHandler` 处理器。

### 1. 注解模式

在 Controller 方法上标注 `@ExportExcel`，并在 `writeHandler` 属性中注册 `ConditionalFormatWriteHandler`：

```java
@GetMapping("/export")
@ExportExcel(
    name = "绩效报表",
    sheets = @Sheet(sheetName = "绩效"),
    writeHandler = {ConditionalFormatWriteHandler.class}  // ⭐ 关键：注册条件格式写处理器
)
public List<PerformanceDTO> exportPerformance() {
    return performanceService.findAll();
}
```

### 2. 编程式模式

使用 `FastExcelPlus` 导出时，通过 `writeHandler()` 方法注册 `ConditionalFormatWriteHandler`：

```java
FastExcelPlus.export(performanceData)
    .dataClass(PerformanceDTO.class)
    .sheetName("绩效报表")
    .writeHandler(ConditionalFormatWriteHandler.class)  // ⭐ 关键：注册条件格式写处理器
    .writeTo(response.getOutputStream());
```

