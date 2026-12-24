---
title: 基本导出
outline: [2, 3]
---

# 📤 基本导出

在 Spring MVC Controller 方法上标注 `@ExportExcel`，直接返回 `List<T>` 即可将结果自动转换为 Excel 文件并写入 HTTP 响应流。

## 基本用法

```java
@GetMapping("/simple")
@ExportExcel(
    name = "用户列表",
    sheets = @Sheet(sheetName = "用户信息")
)
public List<UserDTO> simpleExport(@RequestParam(defaultValue = "10") int count) {
    return testDataService.generateUsers(count);
}
```

访问对应接口即可直接下载 `用户列表.xlsx`。

## 空数据导出（带表头）

当返回的 `List` 为空时，若希望仍然导出带表头的 Excel，必须在 `@Sheet` 中指定 `clazz` 属性：

```java
@GetMapping("/empty")
@ExportExcel(
    name = "空用户列表",
    sheets = @Sheet(
        sheetName = "用户信息",
        clazz = UserDTO.class // 关键：指定数据类型用于生成表头
    )
)
public List<UserDTO> emptyExport() {
    return Collections.emptyList();
}
```

::: tip 说明
- 指定了 `clazz` 时，空数据会根据实体类的 `@ExcelProperty` 定义自动生成表头。
- 未指定 `clazz` 时，空数据只会创建一个无表头的空 Sheet。
:::

## 列顺序与列宽行高控制

使用 FastExcel 的 `@ExcelProperty(index = ...)`、`@ColumnWidth`、`@ContentRowHeight` 注解，可控制导出列顺序与单元格尺寸（参考 `ProductDTO`）：

```java
@Data
@ContentRowHeight(25)
public class ProductDTO {

    @ExcelProperty(value = "产品ID", index = 0)
    @ColumnWidth(10)
    private Long id;

    @ExcelProperty(value = "产品名称", index = 1)
    @ColumnWidth(20)
    private String name;

    @ExcelProperty(value = "产品分类", index = 2)
    @ColumnWidth(15)
    private String category;

    @ExcelProperty(value = "价格", index = 3)
    @ColumnWidth(15)
    private BigDecimal price;

    @ExcelProperty(value = "库存", index = 4)
    @ColumnWidth(10)
    private Integer stock;

    @ExcelProperty(value = "产品描述", index = 5)
    @ColumnWidth(50)
    private String description;
}
```

```java
@GetMapping("/styled")
@ExportExcel(
    name = "产品列表",
    sheets = @Sheet(sheetName = "产品信息")
)
public List<ProductDTO> styledExport(@RequestParam(defaultValue = "15") int count) {
    return testDataService.generateProducts(count);
}
```

::: tip 列顺序提示
- `index` 不需要从 0 开始，也不要求连续，列顺序按 `index` 升序排列。
- 未指定 `index` 的字段按类中字段声明顺序排列。
:::

## 只导出有注解的字段

默认情况下未标注 `@ExcelIgnore` 的字段都会被导出。若只想导出标注了 `@ExcelProperty` 的字段，可开启 `onlyExcelProperty = true`：

```java
@GetMapping("/only-annotated")
@ExportExcel(
    name = "用户列表-仅注解字段",
    sheets = @Sheet(sheetName = "用户信息"),
    onlyExcelProperty = true // 只导出有 @ExcelProperty 注解的字段
)
public List<UserDTO> onlyAnnotatedExport(@RequestParam(defaultValue = "10") int count) {
    return testDataService.generateUsers(count);
}
```

::: tip 优先级说明
`onlyExcelProperty` 与 `autoMerge` 均同时支持在 `@ExportExcel` 和 `@Sheet` 上配置，**Sheet 级别配置优先级高于 `@ExportExcel` 级别**。
:::

## `@ExportExcel` 注解参数

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `name` | 导出文件名（不含扩展名），支持 SpEL 动态表达式 | `String` | `""` |
| `suffix` | 文件格式枚举，可选 `ExcelTypeEnum.XLSX`、`ExcelTypeEnum.XLS`、`ExcelTypeEnum.CSV` | `ExcelTypeEnum` | `ExcelTypeEnum.XLSX` |
| `password` | 文件打开密码（原生加密，留空则不加密） | `String` | `""` |
| `sheets` | Sheet 配置数组，支持单 Sheet 与多 Sheet | `Sheet[]` | `@Sheet(sheetName = "sheet1")` |
| `inMemory` | 是否使用内存模式（部分样式/批注/公式特性建议开启） | `boolean` | `false` |
| `template` | 模板文件相对路径（相对于 `excel.template-path`） | `String` | `""` |
| `include` | 全局包含导出的字段名数组（留空则不过滤） | `String[]` | `{}` |
| `exclude` | 全局排除导出的字段名数组 | `String[]` | `{}` |
| `writeHandler` | 自定义 FastExcel `WriteHandler` 拦截器类数组 | `Class<? extends WriteHandler>[]` | `{}` |
| `converter` | 自定义数据类型转换器 `Converter` 类数组 | `Class<? extends Converter>[]` | `{}` |
| `headGenerator` | 全局自定义表头生成器 | `Class<? extends HeadGenerator>` | `HeadGenerator.class` |
| `i18nHeader` | 是否开启表头国际化（从 Spring `MessageSource` 解析） | `boolean` | `false` |
| `fill` | 是否启用模板填充模式（需配合 `template` 使用） | `boolean` | `false` |
| `onlyExcelProperty` | 是否只导出标注了 `@ExcelProperty` 的字段 | `boolean` | `false` |
| `autoMerge` | 是否自动合并标注了 `@ExcelMerge` 的相同值单元格 | `boolean` | `false` |
| `watermark` | 全局水印配置（开启后自动为所有 Sheet 添加水印） | `ExcelWatermark` | `@ExcelWatermark(text = "", enabled = false)` |
| `chart` | 单个图表配置（自动在 Sheet 中生成图表） | `ExcelChart` | `@ExcelChart(title = "", enabled = false)` |
| `charts` | 多个图表配置（支持在同一个 Sheet 中生成多个图表） | `ExcelChart[]` | `{}` |

## `@Sheet` 注解参数

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `sheetNo` | Sheet 索引（从 0 开始，`-1` 表示按声明顺序自动分配） | `int` | `-1` |
| `sheetName` | Sheet 名称 | `String` | 必填 |
| `includes` | 当前 Sheet 包含导出的字段名数组 | `String[]` | `{}` |
| `excludes` | 当前 Sheet 排除导出的字段名数组 | `String[]` | `{}` |
| `headGenerateClass` | 当前 Sheet 自定义表头生成器 | `Class<? extends HeadGenerator>` | `HeadGenerator.class` |
| `clazz` | 数据实体类型（空数据导出表头时必填） | `Class<?>` | `Void.class` |
| `onlyExcelProperty` | 当前 Sheet 是否只导出标注了 `@ExcelProperty` 的字段（优先于全局配置） | `boolean` | `false` |
| `autoMerge` | 当前 Sheet 是否自动合并相同值单元格（优先于全局配置） | `boolean` | `false` |
| `validationStartRow` | 数据验证起始行（从 0 开始，`-1` 表示使用默认首行数据） | `int` | `-1` |
| `validationEndRow` | 数据验证结束行（从 0 开始，`-1` 表示使用默认末行） | `int` | `-1` |
