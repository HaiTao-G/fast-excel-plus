---
title: 自定义样式与扩展点
outline: [2, 3]
---

# 自定义样式与扩展点

`fast-excel-plus` 保留了 FastExcel 完整的拦截器与转换器机制，同时提供 `WriterBuilderEnhancer` 和 `HeadGenerator` 等扩展点，满足从单接口样式定制到全局统一规范的各种需求。

## 一、通过 `WriteHandler` 与 `Converter` 定制样式和数据

### 1. 编写自定义样式处理器

实现 FastExcel 的 `CellWriteHandler`（或继承 `HorizontalCellStyleStrategy` / `AbstractColumnWidthStyleStrategy`）：

```java
public class CustomCellStyleHandler implements CellWriteHandler {
    @Override
    public void afterCellDispose(CellWriteHandlerContext context) {
        if (Boolean.TRUE.equals(context.getHead())) {
            WriteCellData<?> cellData = context.getFirstCellData();
            WriteCellStyle headStyle = cellData.getOrCreateStyle();
            headStyle.setFillForegroundColor(IndexedColors.ROYAL_BLUE.getIndex());
            headStyle.setFillPatternType(FillPatternType.SOLID_FOREGROUND);
            WriteFont headFont = new WriteFont();
            headFont.setColor(IndexedColors.WHITE.getIndex());
            headFont.setBold(true);
            headStyle.setWriteFont(headFont);
        }
    }
}
```

### 2. 在 `@ExportExcel` 中挂载

```java
@GetMapping("/export-styled")
@ExportExcel(
    name = "用户列表",
    sheets = @Sheet(sheetName = "用户信息"),
    writeHandler = { CustomCellStyleHandler.class, LongestMatchColumnWidthStyleStrategy.class },
    converter = { CustomStatusConverter.class }
)
public List<UserDTO> exportStyled() {
    return userService.findAll();
}
```

### 3. 编程式导出挂载（支持 `Class` 与实例）

编程式导出既支持传入 `Class`，也支持直接传入带构造参数的 `WriteHandler` / `Converter` 实例：

```java
FastExcelPlus.export(userList)
    .dataClass(UserDTO.class)
    .sheetName("用户信息")
    .writeHandler(new CustomCellStyleHandler(), new LongestMatchColumnWidthStyleStrategy())
    .converter(new CustomStatusConverter())
    .writeTo(outputStream);
```

### 导出扩展属性说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `@ExportExcel(writeHandler)` | 注册自定义写处理器（样式、列宽、行高等） | `Class<? extends WriteHandler>[]` | `{}` |
| `@ExportExcel(converter)` | 注册自定义字段类型转换器 | `Class<? extends Converter>[]` | `{}` |
| `@ExportExcel(headGenerator)` | 指定自定义动态表头生成器（全局级别） | `Class<? extends HeadGenerator>` | `HeadGenerator.class` |
| `@Sheet(headGenerateClass)` | 指定当前 Sheet 的表头生成器（优先级高于 `@ExportExcel`） | `Class<? extends HeadGenerator>` | `HeadGenerator.class` |
| `FastExcelPlusBuilder.writeHandler(...)` | 编程式注册 `WriteHandler` 类或实例 | `Class<? extends WriteHandler>...` / `WriteHandler...` | `—` |
| `FastExcelPlusBuilder.converter(...)` | 编程式注册 `Converter` 类或实例 | `Class<? extends Converter>...` / `Converter<?>...` | `—` |
| `FastExcelPlusBuilder.headGenerator(...)` | 编程式指定全局表头生成器 | `Class<? extends HeadGenerator>` | `—` |

---

## 二、全局扩展点：`WriterBuilderEnhancer`

如果希望为整个系统的所有导出统一添加样式策略、自动列宽或全局配置，只需实现 `WriterBuilderEnhancer` 接口并注册为 Spring Bean（框架默认实现为 `DefaultWriterBuilderEnhancer`）：

```java
@Component
public class GlobalExcelEnhancer implements WriterBuilderEnhancer {

    @Override
    public ExcelWriterBuilder enhanceExcel(ExcelWriterBuilder writerBuilder,
                                           Object response,
                                           ExportExcel responseExcel,
                                           String templatePath) {
        // 为所有声明式 @ExportExcel 导出统一开启自动列宽
        return writerBuilder.registerWriteHandler(new LongestMatchColumnWidthStyleStrategy());
    }

    @Override
    public ExcelWriterBuilder enhanceExcel(ExcelWriterBuilder writerBuilder,
                                           ExportConfig config,
                                           String templatePath) {
        // 为所有编程式 FastExcelPlus.export() 导出统一开启自动列宽
        return writerBuilder.registerWriteHandler(new LongestMatchColumnWidthStyleStrategy());
    }

    @Override
    public ExcelWriterSheetBuilder enhanceSheet(ExcelWriterSheetBuilder writerSheetBuilder,
                                                Integer sheetNo, String sheetName,
                                                Class<?> dataClass, String template,
                                                Class<? extends HeadGenerator> headEnhancerClass) {
        return writerSheetBuilder;
    }
}
```

### `WriterBuilderEnhancer` 接口方法说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `enhanceExcel(writerBuilder, response, responseExcel, templatePath)` | 声明式 `@ExportExcel` 导出时增强 `ExcelWriterBuilder`；`response` 为 `Object`（兼容 `javax.servlet` 与 `jakarta.servlet`） | `ExcelWriterBuilder` | 必填 |
| `enhanceSheet(writerSheetBuilder, sheetNo, sheetName, dataClass, template, headEnhancerClass)` | 在构建每个 Sheet 时增强 `ExcelWriterSheetBuilder`（声明式与编程式导出均会调用） | `ExcelWriterSheetBuilder` | 必填 |
| `enhanceExcel(writerBuilder, config, templatePath)` | 编程式 `FastExcelPlus.export()` 导出时增强 `ExcelWriterBuilder`（`default` 方法，默认原样返回） | `ExcelWriterBuilder` | 默认原样返回 `writerBuilder` |

---

## 三、自定义动态表头生成器：`HeadGenerator`

当表头需要从数据库、权限配置或配置中心动态生成时，可以实现 `HeadGenerator` 接口并注册为 Spring Bean，返回 `HeadMeta`：

```java
@Component
public class CustomHeadGenerator implements HeadGenerator {

    @Override
    public HeadMeta head(Class<?> clazz) {
        HeadMeta meta = new HeadMeta();
        meta.setHead(Arrays.asList(
            Collections.singletonList("动态列A"),
            Collections.singletonList("动态列B")
        ));
        meta.setIgnoreHeadFields(Collections.singleton("internalField"));
        return meta;
    }
}
```

在注解中使用 `@ExportExcel(headGenerator = CustomHeadGenerator.class)`，或在编程式中使用 `.headGenerator(CustomHeadGenerator.class)` / `.sheetHeadGenerator(CustomHeadGenerator.class)` 即可生效。

### `HeadGenerator` 与 `HeadMeta` 说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `HeadGenerator.head(Class<?> clazz)` | 根据当前 Sheet 的数据类型动态生成表头元数据 `HeadMeta` | `HeadMeta` | 必填 |
| `HeadMeta.head` | 自定义表头信息列表，每个内层 `List<String>` 代表一列的多级表头 | `List<List<String>>` | `null` |
| `HeadMeta.ignoreHeadFields` | 需要忽略的实体字段名集合，避免导出无关列 | `Set<String>` | `null` |
