# 基本导出

最简单的导出方式，返回 `List` 即可自动导出 Excel 文件。

## 基本用法

```java
@GetMapping("/export")
@ExportExcel(
    name = "用户列表",
    sheets = @Sheet(sheetName = "用户信息")
)
public List<UserDTO> exportUsers() {
    return userService.findAll();
}
```

访问 `/user/export` 即可下载 Excel 文件。

## 空数据导出（带表头）

当数据为空时，也可以导出只有表头的 Excel。需要在 `@Sheet` 注解中指定 `clazz` 属性：

```java
@GetMapping("/export-empty")
@ExportExcel(
    name = "用户列表",
    sheets = @Sheet(
        sheetName = "用户信息",
        clazz = UserDTO.class  // 关键：指定数据类型用于生成表头
    )
)
public List<UserDTO> exportEmpty() {
    return Collections.emptyList();  // 会导出带表头的空 Excel
}
```

::: tip 说明
- 如果指定了 `clazz`，空数据时会根据该类型生成表头
- 如果未指定 `clazz`，空数据时只会创建一个空的 sheet（无表头）
:::

## 列顺序控制

使用 `@ExcelProperty` 的 `index` 属性可以控制列的顺序，支持非连续的索引值：

```java
@Data
public class UserDTO {
    @ExcelProperty(value = "姓名", index = 1)
    private String name;

    @ExcelProperty(value = "年龄", index = 2)
    private Integer age;

    @ExcelProperty(value = "地址", index = 7)
    private String address;

    @ExcelProperty(value = "备注", index = 11)
    private String remark;
}
```

::: tip 说明
- `index` 不需要从 0 开始，也不需要连续
- 列的顺序完全由 `index` 的值决定
- 未指定 `index` 的字段会按照字段定义顺序排列
:::

## 只导出有注解的字段

如果只想导出标注了 `@ExcelProperty` 的字段，可以使用 `onlyExcelProperty` 配置：

```java
@GetMapping("/export")
@ExportExcel(
    name = "用户列表",
    sheets = @Sheet(sheetName = "用户信息"),
    onlyExcelProperty = true  // 只导出有 @ExcelProperty 注解的字段
)
public List<UserDTO> exportUsers() {
    return userService.findAll();
}
```

::: tip 说明
- `onlyExcelProperty = true` 时，只导出有 `@ExcelProperty` 注解的字段
- `onlyExcelProperty = false`（默认）时，导出所有字段
- Sheet 级别的配置优先级高于 ExportExcel 级别
:::

