# 条件样式

根据单元格值自动应用不同的样式（背景色、字体颜色、加粗等）。

## 示例

```java
@Data
public class ConditionalStyleDTO {
    @ExcelProperty("学生姓名")
    private String studentName;

    // 根据分数应用不同背景色
    @ExcelProperty("考试分数")
    @ConditionalStyle(conditions = {
        @Condition(value = ">=90", style = @CellStyleDef(backgroundColor = "#00FF00", bold = true)),
        @Condition(value = ">=60", style = @CellStyleDef(backgroundColor = "#FFFF00")),
        @Condition(value = "<60", style = @CellStyleDef(backgroundColor = "#FF0000", fontColor = "#FFFFFF"))
    })
    private Integer score;
}
```

## 条件表达式支持

| 表达式类型 | 格式 | 示例 |
|----------|------|------|
| 精确匹配 | 直接写值 | `"已完成"` |
| 大于 | `>值` | `">100"` |
| 大于等于 | `>=值` | `">=90"` |
| 小于 | `<值` | `"<60"` |
| 区间 | `[min,max]` | `"[60,90]"` |
| 正则表达式 | `regex:表达式` | `"regex:^A.*"` |

## 使用方式

```java
EasyExcel.write(response.getOutputStream(), ConditionalStyleDTO.class)
    .registerWriteHandler(new ConditionalStyleWriteHandler(ConditionalStyleDTO.class))
    .sheet("条件样式示例")
    .doWrite(data);
```

