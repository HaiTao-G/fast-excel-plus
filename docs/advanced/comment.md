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

## 如何使用批注

要在导出时启用批注，需要注册 `ExcelCommentWriteHandler` 处理器。

### 1. 注解模式

在 Controller 方法上标注 `@ExportExcel`，并在 `writeHandler` 属性中注册 `ExcelCommentWriteHandler`：

```java
@GetMapping("/export")
@ExportExcel(
    name = "项目列表",
    sheets = @Sheet(sheetName = "项目"),
    writeHandler = {ExcelCommentWriteHandler.class}  // ⭐ 关键：注册批注写处理器
)
public List<CommentDTO> exportProjects() {
    return projectService.findAll();
}
```

### 2. 编程式模式

使用 `FastExcelPlus` 导出时，通过 `writeHandler()` 方法注册 `ExcelCommentWriteHandler`：

```java
FastExcelPlus.export(projects)
    .dataClass(CommentDTO.class)
    .sheetName("项目列表")
    .writeHandler(ExcelCommentWriteHandler.class)  // ⭐ 关键：注册批注写处理器
    .writeTo(response.getOutputStream());
```

::: tip 说明
批注会在 Excel 中显示为红色三角标记，鼠标悬停即可查看批注内容。
:::

