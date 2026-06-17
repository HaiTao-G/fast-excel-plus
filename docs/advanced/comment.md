# 批注

为单元格添加批注说明。

## 基本使用

```java
@Data
public class CommentDTO {
    @ExcelProperty("项目名称")
    @ExcelComment("必填项，最多50个字符")
    private String projectName;

    @ExcelProperty("预算")
    @ExcelComment("单位：万元")
    private BigDecimal budget;

    @ExcelProperty("状态")
    @ExcelComment("可选值：进行中、已完成、已取消")
    private String status;
}
```

## 使用方式

```java
EasyExcel.write(response.getOutputStream(), CommentDTO.class)
    .registerWriteHandler(new ExcelCommentWriteHandler(CommentDTO.class))
    .sheet("项目列表")
    .doWrite(data);
```

::: tip 说明
批注会在 Excel 中显示为红色三角标记，鼠标悬停即可查看批注内容。
:::

