---
title: Custom Styles & Extension Points
outline: [2, 3]
---

# Custom Styles & Extension Points

`fast-excel-plus` preserves FastExcel's full interceptor and converter mechanisms while providing extension points such as `WriterBuilderEnhancer` and `HeadGenerator`, covering everything from per-endpoint style customization to global conventions.

## 1. Customizing Styles and Data via `WriteHandler` and `Converter`

### 1. Implement a Custom Style Handler

Implement FastExcel's `CellWriteHandler` (or extend `HorizontalCellStyleStrategy` / `AbstractColumnWidthStyleStrategy`):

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

### 2. Register in `@ExportExcel`

```java
@GetMapping("/export-styled")
@ExportExcel(
    name = "User List",
    sheets = @Sheet(sheetName = "User Info"),
    writeHandler = { CustomCellStyleHandler.class, LongestMatchColumnWidthStyleStrategy.class },
    converter = { CustomStatusConverter.class }
)
public List<UserDTO> exportStyled() {
    return userService.findAll();
}
```

### 3. Register in Programmatic Exports (`Class` and Instances Supported)

Programmatic exports accept both `Class` types and `WriteHandler` / `Converter` instances constructed with arguments:

```java
FastExcelPlus.export(userList)
    .dataClass(UserDTO.class)
    .sheetName("User Info")
    .writeHandler(new CustomCellStyleHandler(), new LongestMatchColumnWidthStyleStrategy())
    .converter(new CustomStatusConverter())
    .writeTo(outputStream);
```

### Export Extension Attributes

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `@ExportExcel(writeHandler)` | Registers custom write handlers (styles, column widths, row heights, etc.) | `Class<? extends WriteHandler>[]` | `{}` |
| `@ExportExcel(converter)` | Registers custom field type converters | `Class<? extends Converter>[]` | `{}` |
| `@ExportExcel(headGenerator)` | Specifies a custom dynamic header generator (export-wide) | `Class<? extends HeadGenerator>` | `HeadGenerator.class` |
| `@Sheet(headGenerateClass)` | Specifies a header generator for the current sheet (takes precedence over `@ExportExcel`) | `Class<? extends HeadGenerator>` | `HeadGenerator.class` |
| `FastExcelPlusBuilder.writeHandler(...)` | Programmatically registers `WriteHandler` classes or instances | `Class<? extends WriteHandler>...` / `WriteHandler...` | `—` |
| `FastExcelPlusBuilder.converter(...)` | Programmatically registers `Converter` classes or instances | `Class<? extends Converter>...` / `Converter<?>...` | `—` |
| `FastExcelPlusBuilder.headGenerator(...)` | Programmatically specifies a global header generator | `Class<? extends HeadGenerator>` | `—` |

---

## 2. Global Extension Point: `WriterBuilderEnhancer`

To apply uniform style strategies, auto column widths, or global configuration across all exports in your application, implement `WriterBuilderEnhancer` and register it as a Spring Bean (the framework's default implementation is `DefaultWriterBuilderEnhancer`):

```java
@Component
public class GlobalExcelEnhancer implements WriterBuilderEnhancer {

    @Override
    public ExcelWriterBuilder enhanceExcel(ExcelWriterBuilder writerBuilder,
                                           Object response,
                                           ExportExcel responseExcel,
                                           String templatePath) {
        // Enable auto column width for all declarative @ExportExcel exports
        return writerBuilder.registerWriteHandler(new LongestMatchColumnWidthStyleStrategy());
    }

    @Override
    public ExcelWriterBuilder enhanceExcel(ExcelWriterBuilder writerBuilder,
                                           ExportConfig config,
                                           String templatePath) {
        // Enable auto column width for all programmatic FastExcelPlus.export() exports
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

### `WriterBuilderEnhancer` Interface Methods

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `enhanceExcel(writerBuilder, response, responseExcel, templatePath)` | Enhances `ExcelWriterBuilder` during declarative `@ExportExcel` exports; `response` is typed as `Object` (compatible with both `javax.servlet` and `jakarta.servlet`) | `ExcelWriterBuilder` | Required |
| `enhanceSheet(writerSheetBuilder, sheetNo, sheetName, dataClass, template, headEnhancerClass)` | Enhances `ExcelWriterSheetBuilder` when building each sheet (invoked for both declarative and programmatic exports) | `ExcelWriterSheetBuilder` | Required |
| `enhanceExcel(writerBuilder, config, templatePath)` | Enhances `ExcelWriterBuilder` during programmatic `FastExcelPlus.export()` exports (`default` method; returns the builder unchanged by default) | `ExcelWriterBuilder` | Returns `writerBuilder` as-is |

---

## 3. Custom Dynamic Header Generator: `HeadGenerator`

When headers need to be generated dynamically from a database, permission rules, or a configuration center, implement `HeadGenerator`, register it as a Spring Bean, and return a `HeadMeta`:

```java
@Component
public class CustomHeadGenerator implements HeadGenerator {

    @Override
    public HeadMeta head(Class<?> clazz) {
        HeadMeta meta = new HeadMeta();
        meta.setHead(Arrays.asList(
            Collections.singletonList("Dynamic Column A"),
            Collections.singletonList("Dynamic Column B")
        ));
        meta.setIgnoreHeadFields(Collections.singleton("internalField"));
        return meta;
    }
}
```

Activate it via `@ExportExcel(headGenerator = CustomHeadGenerator.class)` in annotations, or `.headGenerator(CustomHeadGenerator.class)` / `.sheetHeadGenerator(CustomHeadGenerator.class)` in programmatic exports.

### `HeadGenerator` and `HeadMeta` Reference

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `HeadGenerator.head(Class<?> clazz)` | Dynamically generates header metadata `HeadMeta` based on the current sheet's data class | `HeadMeta` | Required |
| `HeadMeta.head` | Custom header definition list, where each inner `List<String>` represents multi-level headers for one column | `List<List<String>>` | `null` |
| `HeadMeta.ignoreHeadFields` | Set of entity field names to ignore so unrelated columns are excluded from export | `Set<String>` | `null` |
