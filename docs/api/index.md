# 编程式 API（导出与导入）

从 v2.1.0 开始，`fast-excel-plus` 提供了完整的**编程式导出与编程式导入**双引擎 API。通过 `FastExcelPlus` 链式构建器，你可以在 **Service 层、定时任务、消息队列消费者、批处理作业** 乃至 **非 Spring 环境** 中复用与注解模式完全一致的全部增强特性。

::: tip 架构特性
- **双模式同源引擎**：注解模式（`@ExportExcel` / `@ImportExcel`）与编程式模式底层共用 `ExcelExportEngine` 和 `ExcelImportEngine`。
- **零 Servlet 依赖**：`FastExcelPlus`、`ExcelExportEngine`、`ExcelImportEngine` 仅面向标准 `InputStream` / `OutputStream` / `File`，Web 响应写入已隔离至 `FastExcelWeb`，更好兼容 Spring Boot 2.x 与 3.x。
:::

---

## 一、编程式导出

### 1. 快速上手

#### 单 Sheet 导出到文件 / 任意流
```java
List<UserDTO> users = userService.list();

// 写到本地文件
FastExcelPlus.export(users)
    .dataClass(UserDTO.class)
    .sheetName("用户信息")
    .writeToFile("/tmp/user_report.xlsx");

// 写到自定义 OutputStream（默认不关闭外部流，适合 ZipOutputStream 等复用场景）
FastExcelPlus.export(users)
    .sheetName("用户信息")
    .writeTo(outputStream);
```

#### 多 Sheet 导出
```java
FastExcelPlus.export()
    .fileName("综合数据报表")
    .sheet("用户列表", UserDTO.class, userList)
    .sheet("订单列表", OrderDTO.class, orderList)
    .writeToFile("/tmp/report.xlsx");
```

#### 导出为 InputStream（适合 OSS / COS 上传、邮件附件）
```java
InputStream inputStream = FastExcelPlus.export(dataList)
    .sheetName("月度报表")
    .asInputStream();

ossClient.putObject("my-bucket", "reports/monthly.xlsx", inputStream, metadata);
```

#### 模板填充模式
```java
FastExcelPlus.fill(orderItems)
    .template("order-template.xlsx")
    .templatePath("templates/excel") // 可选，覆盖全局 excel.template-path
    .writeToFile("/tmp/order_filled.xlsx");
```

#### 导出到 HttpServletResponse（通过 FastExcelWeb）
```java
FastExcelWeb.writeTo(
    FastExcelPlus.export(userList)
        .fileName("用户列表")
        .sheetName("用户信息"),
    response
);
```

#### 配置水印、图表与进度回调（支持链式构造）
```java
WatermarkConfig watermark = new WatermarkConfig()
    .setText("内部机密 - ${date}")
    .setOpacity(0.25)
    .setRotation(-45);

ChartConfig chart = new ChartConfig()
    .setTitle("月度销售趋势")
    .setType(ExcelChart.ChartType.LINE)
    .setXAxisField("month")
    .setYAxisFields(new String[]{"sales", "profit"});

FastExcelPlus.export(salesList)
    .sheetName("销售数据")
    .watermark(watermark)            // 自动强制开启 inMemory(true)
    .chart(chart)                    // 自动强制开启 inMemory(true)
    .progressListener(myListener, 200)
    .writeHandler(new CustomCellStyleHandler(primaryColor)) // 支持直接传实例
    .converter(new CustomDictConverter(dictMap))            // 支持直接传实例
    .writeTo(outputStream);
```

---

### 2. 导出配置方法速查

#### 全局配置

| 方法名 | 参数类型 | 说明 | 对标注解属性 |
| :--- | :--- | :--- | :--- |
| `fileName` | `String` | 导出文件名（不含后缀） | `@ExportExcel.name` |
| `suffix` | `ExcelTypeEnum` | 文件格式（`XLSX` / `XLS`） | `@ExportExcel.suffix` |
| `password` | `String` | 工作簿保护密码 | `@ExportExcel.password` |
| `inMemory` | `boolean` | 内存模式（启用图表或水印时自动强制开启） | `@ExportExcel.inMemory` |
| `autoCloseStream` | `boolean` | 写入完成后是否关闭目标流（编程式默认 `false`） | - |
| `template` | `String` | 模板文件名 | `@ExportExcel.template` |
| `templatePath` | `String` | 覆盖全局 `excel.template-path` 的模板目录 | - |
| `include` / `exclude` | `String...` | 全局包含 / 排除字段名 | `@ExportExcel.include` / `exclude` |
| `onlyExcelProperty` | `boolean` | 是否仅导出标注了 `@ExcelProperty` 的字段 | `@ExportExcel.onlyExcelProperty` |
| `autoMerge` | `boolean` | 全局开启同值合并（配合 `@ExcelMerge`） | `@ExportExcel.autoMerge` |
| `fill` | `boolean` | 是否启用模板填充模式 | `@ExportExcel.fill` |
| `i18nHeader` | `boolean` | 是否开启表头国际化 | `@ExportExcel.i18nHeader` |
| `headGenerator` | `Class<? extends HeadGenerator>` | 全局自定义表头生成器 | `@ExportExcel.headGenerator` |
| `writeHandler` | `Class<...>...` 或 `WriteHandler...` | 注册自定义处理器（支持传类或实例） | `@ExportExcel.writeHandler` |
| `converter` | `Class<...>...` 或 `Converter<?>...` | 注册自定义转换器（支持传类或实例） | `@ExportExcel.converter` |
| `progressListener` | `ExportProgressListener [, int interval]` | 导出进度监听器与回调间隔 | `@ExportProgress` |
| `watermark` | `WatermarkConfig` | 水印配置 | `@ExportExcel.watermark` |
| `chart` | `ChartConfig` | 图表配置（可多次调用添加多个图表） | `@ExportExcel.chart` / `charts` |

#### Sheet 快捷配置与多 Sheet 追加

| 方法名 | 参数类型 | 说明 |
| :--- | :--- | :--- |
| `sheetName` / `sheetNo` | `String` / `int` | 设置当前单 Sheet 名称或序号 |
| `dataClass` | `Class<?>` | 指定模型类（非空列表自动推断，空列表建议显式指定以生成表头） |
| `sheetIncludes` / `sheetExcludes` | `String...` | Sheet 级包含 / 排除字段 |
| `sheetOnlyExcelProperty` / `sheetAutoMerge` | `boolean` | Sheet 级过滤与合并开关 |
| `validationStartRow` / `validationEndRow` | `int` | Sheet 级数据验证行范围 |
| `sheetHeadGenerator` | `Class<? extends HeadGenerator>` | Sheet 级自定义表头生成器 |
| `sheet` | `(String name, Class<?> clazz, List<?> data)` / `SheetConfig` | 追加多 Sheet |

#### 终端输出方法

```java
void writeTo(OutputStream outputStream)        // 写入任意输出流
void writeToFile(String filePath)              // 写入本地文件（自动关闭文件流）
InputStream asInputStream()                    // 生成内存输入流
```

---

## 二、编程式导入

### 1. 快速上手

#### 基础读取（直接返回数据列表）
```java
List<UserDTO> users = FastExcelPlus.read(inputStream, UserDTO.class)
    .sheetNo(0)
    .ignoreEmptyRow(true)
    .doRead();
```

#### 读取并获取校验错误（返回 `ImportResult<T>`）
```java
ImportResult<UserDTO> result = FastExcelPlus.read("/tmp/users.xlsx", UserDTO.class)
    .imageReadMode(ImportExcel.ImageReadMode.AUTO)
    .progressListener(myImportProgressListener, 100)
    .doReadWithResult();

List<UserDTO> validUsers = result.getData();
if (result.hasErrors()) {
    // 包含行号、字段名、错误类型与错误详情
    List<ErrorMessage> errors = result.getErrors();
}
```

#### 支持多种数据源入口
```java
FastExcelPlus.read(inputStream, UserDTO.class) // InputStream
FastExcelPlus.read(file, UserDTO.class)        // java.io.File
FastExcelPlus.read("/tmp/a.xlsx", UserDTO.class) // 文件路径
FastExcelPlus.read(bytes, UserDTO.class)       // byte[]
```

#### 配合跨字段校验或自定义监听器
```java
ImportResult<OrderDTO> result = FastExcelPlus.read(inputStream, OrderDTO.class)
    .readListener(new CrossFieldValidationListener()) // 启用跨字段校验
    .doReadWithResult();
```

### 2. 导入配置方法速查

| 方法名 | 参数类型 | 说明 |
| :--- | :--- | :--- |
| `sheetNo` | `int` | 读取指定序号的 Sheet（从 0 开始） |
| `sheetName` | `String` | 按名称读取指定 Sheet |
| `headRowNumber` | `int` | 自定义表头行数 |
| `ignoreEmptyRow` | `boolean` | 是否忽略空行（默认 `true`） |
| `imageReadMode` | `ImportExcel.ImageReadMode` | 图片读取模式：`AUTO` / `DRAWING` / `BASE64` |
| `readListener` | `ListAnalysisEventListener<T>` 或 `Class<...>` | 自定义读取监听器（支持传实例或类） |
| `converter` | `Converter<?>...` 或 `Class<...>...` | 注册自定义转换器（支持传实例或类） |
| `progressListener` | `ImportProgressListener [, int interval]` | 导入进度回调监听 |
| `engine` | `ExcelImportEngine` | 覆盖默认导入引擎 |

### 3. `ImportResult<T>` 结构

| 方法 | 返回类型 | 说明 |
| :--- | :--- | :--- |
| `getData()` | `List<T>` | 校验通过的数据列表 |
| `getErrors()` | `List<ErrorMessage>` | 校验失败的行错误信息列表 |
| `hasErrors()` | `boolean` | 是否存在校验失败行 |
| `getSuccessCount()` | `int` | 成功条数 |
| `getErrorCount()` | `int` | 失败行数 |

---

## 三、实体类增强注解自动兼容

编程式导出与导入均自动识别实体类上的所有增强注解，无需额外手动注册处理器：

- **导出自动识别**：`@ExcelMerge`、`@ExcelValidation`、`@ConditionalStyle`、`@ExcelImage`、`@ExcelLine`、`@ExcelSheetStyle`、`@DynamicHeaders`、`@FlattenList`、`@FlattenProperty`、`@RelatedSheet`
- **导入自动识别**：`@ExcelImage`（Drawing + Base64 混合提取）、`@FlattenList`（多行聚合）、`@NestedProperty`（嵌套属性填充）、`@ExcelLine`（行号自动回填）、JSR-380 校验注解
