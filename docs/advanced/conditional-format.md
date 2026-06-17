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

## 使用方式

```java
EasyExcel.write(response.getOutputStream(), PerformanceDTO.class)
    .registerWriteHandler(new ConditionalFormatWriteHandler(PerformanceDTO.class))
    .sheet("绩效报表")
    .doWrite(data);
```

