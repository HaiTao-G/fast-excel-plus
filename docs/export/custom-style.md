# 自定义样式与扩展点

`fast-excel-plus` 保留了 FastExcel 完整的扩展机制，同时提供了多个层次的自定义入口，满足从单个接口样式定制到全局统一规范的各种需求。

## 一、通过 `WriteHandler` 自定义单元格/列宽样式

### 1. 编写自定义样式处理器
实现 FastExcel 的 `CellWriteHandler`（或直接继承 `HorizontalCellStyleStrategy` / `AbstractColumnWidthStyleStrategy`）：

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
    writeHandler = {CustomCellStyleHandler.class, LongestMatchColumnWidthStyleStrategy.class}
)
public List<UserDTO> exportStyled() {
    return userService.findAll();
}
```

### 3. 编程式传入带参处理器实例
在编程式导出中，不仅支持传 `Class`，还支持直接传入带构造参数的 `WriteHandler` / `Converter` 实例：

```java
FastExcelPlus.export(userList)
    .sheetName("用户信息")
    .writeHandler(new CustomCellStyleHandler(), new LongestMatchColumnWidthStyleStrategy())
    .writeTo(outputStream);
```

---

## 二、全局扩展点：`WriterBuilderEnhancer`

如果希望为整个系统的所有导出统一添加样式策略、自定义转换器或全局配置，只需实现 `WriterBuilderEnhancer` 并注册为 Spring Bean：

```java
@Component
public class GlobalExcelEnhancer implements WriterBuilderEnhancer {

    @Override
    public ExcelWriterBuilder enhanceExcel(ExcelWriterBuilder writerBuilder,
                                           HttpServletResponse response,
                                           ExportExcel responseExcel,
                                           String templatePath) {
        // 为所有注解导出统一开启自动列宽
        return writerBuilder.registerWriteHandler(new LongestMatchColumnWidthStyleStrategy());
    }

    @Override
    public ExcelWriterBuilder enhanceExcel(ExcelWriterBuilder writerBuilder,
                                           ExportConfig config,
                                           String templatePath) {
        // 为所有编程式导出统一开启自动列宽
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

---

## 三、自定义动态表头生成器：`HeadGenerator`

当表头需要从数据库或配置中心动态读取时，可以实现 `HeadGenerator` 并注册为 Spring Bean：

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
        return meta;
    }
}
```

在注解中使用 `@ExportExcel(headGenerator = CustomHeadGenerator.class)` 或在编程式中使用 `.headGenerator(CustomHeadGenerator.class)` 即可生效。
