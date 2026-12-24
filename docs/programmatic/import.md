---
title: 基础导入与结果校验
outline: [2, 3]
---

# 📥 基础导入与结果校验

`FastExcelPlus.read(...)` 提供与 `@ImportExcel` 完全同源的编程式导入能力，底层由 `ExcelImportEngine` 驱动，支持 `InputStream`、`File`、文件路径字符串与 `byte[]` 四种数据源。

## 1. 四种数据源入口

```java
// 1. 从 InputStream 导入（如 MultipartFile、OSS 下载流）
List<UserDTO> list1 = FastExcelPlus.read(inputStream, UserDTO.class).doRead();

// 2. 从本地 File 导入
List<UserDTO> list2 = FastExcelPlus.read(new File("/tmp/users.xlsx"), UserDTO.class).doRead();

// 3. 从本地文件路径导入
List<UserDTO> list3 = FastExcelPlus.read("/tmp/users.xlsx", UserDTO.class).doRead();

// 4. 从字节数组导入
List<UserDTO> list4 = FastExcelPlus.read(bytes, UserDTO.class).doRead();
```

## 2. 获取完整导入结果与校验错误（`ImportResult<T>`）

使用 `.doReadWithResult()` 可同时拿到**校验通过的合法数据**与**校验失败的行级/字段级错误清单**，合法行不会因为个别脏数据而中断解析。

参考示例工程 `ProgrammaticImportController#singleImport`：

```java
FastExcelPlus.FastExcelImportBuilder<UserDTO> builder =
        FastExcelPlus.read(file.getInputStream(), UserDTO.class)
                .sheetNo(0)                 // 指定读取第 1 个 Sheet（也可使用 .sheetName("用户")）
                .headRowNumber(1)           // 自定义表头行数
                .ignoreEmptyRow(true);      // 跳过空行（默认 true）

if (password != null && !password.isEmpty()) {
    builder.password(password);
}

ImportResult<UserDTO> result = builder.doReadWithResult();

List<UserDTO> validUsers = result.getData();
int successCount = result.getSuccessCount();

if (result.hasErrors()) {
    log.warn("共发现 {} 行校验失败", result.getErrorCount());
    for (ErrorMessage error : result.getErrors()) {
        // 获取行级错误消息列表（推荐，替代已废弃的 getErrors()）
        log.warn("第 {} 行错误: {}", error.getLineNum(), error.getErrorMessages());
        // 如需按字段做精细化前端标红，可遍历结构化字段错误
        for (FieldError fe : error.getFieldErrors()) {
            log.warn("  字段={}，原值={}，原因={}", fe.getFieldName(), fe.getFieldValue(), fe.getMessage());
        }
    }
}
```

## 3. 读取加密 Excel

如果上传或下载的 Excel 文件带有密码保护，链式调用 `.password(...)` 即可自动解密读取：

```java
List<OrderDTO> orders = FastExcelPlus.read(encryptedStream, OrderDTO.class)
    .password("secret2026")
    .doRead();
```

## 4. 配合跨字段校验、图片读取与进度回调

```java
ImportResult<OrderDTO> result = FastExcelPlus.read(inputStream, OrderDTO.class)
    // 切换为跨字段组合校验监听器（支持 10 种跨字段注解）
    .readListener(new CrossFieldValidationListener())
    // 图片读取模式：AUTO（默认）/ DRAWING / BASE64
    .imageReadMode(ImportExcel.ImageReadMode.AUTO)
    // 自定义转换器实例
    .converter(new CustomStatusConverter())
    // 导入进度回调（支持普通读取与 @FlattenList 聚合读取）
    .progressListener(myImportProgressListener, 100)
    .doReadWithResult();
```

::: tip 自动识别实体增强注解
无需手动注册额外监听器，`ExcelImportEngine` 会自动识别实体类（含父类继承字段）上的：
- `@ExcelImage`（Drawing 坐标提取 + Base64 混合读取）
- `@FlattenList`（多行主子表聚合还原）
- `@NestedProperty`（嵌套子对象自动实例化回填）
- `@ExcelLine`（行号自动回填）
- JSR-380 单字段校验注解（`@NotBlank`、`@Email`、`@Min` 等）
:::

---

## 5. API 参考

### `FastExcelPlus.read(...)` 入口与 `FastExcelImportBuilder<T>`

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `FastExcelPlus.read(InputStream inputStream, Class<T> dataClass)` | 从输入流创建单 Sheet 导入构建器 | `(InputStream, Class<T>) -> FastExcelImportBuilder<T>` | — |
| `FastExcelPlus.read(File file, Class<T> dataClass)` | 从本地 `File` 创建单 Sheet 导入构建器 | `(File, Class<T>) -> FastExcelImportBuilder<T>` | — |
| `FastExcelPlus.read(String filePath, Class<T> dataClass)` | 从本地文件路径创建单 Sheet 导入构建器 | `(String, Class<T>) -> FastExcelImportBuilder<T>` | — |
| `FastExcelPlus.read(byte[] bytes, Class<T> dataClass)` | 从字节数组创建单 Sheet 导入构建器 | `(byte[], Class<T>) -> FastExcelImportBuilder<T>` | — |
| `sheetNo(int sheetNo)` | 指定读取的 Sheet 序号（从 0 开始） | `(int) -> FastExcelImportBuilder<T>` | `null`（默认首个 Sheet） |
| `sheetName(String sheetName)` | 指定读取的 Sheet 名称 | `(String) -> FastExcelImportBuilder<T>` | `null` |
| `headRowNumber(int headRowNumber)` | 指定表头占用行数 | `(int) -> FastExcelImportBuilder<T>` | `null`（FastExcel 默认 `1`） |
| `password(String password)` | 设置加密 Excel 解密密码 | `(String) -> FastExcelImportBuilder<T>` | `null` |
| `ignoreEmptyRow(boolean ignoreEmptyRow)` | 是否忽略空行 | `(boolean) -> FastExcelImportBuilder<T>` | `true` |
| `imageReadMode(ImportExcel.ImageReadMode imageReadMode)` | 设置 `@ExcelImage` 图片读取模式（`AUTO` / `DRAWING` / `BASE64`） | `(ImageReadMode) -> FastExcelImportBuilder<T>` | `ImageReadMode.AUTO` |
| `readListener(ListAnalysisEventListener<T> listener)` | 指定自定义读取监听器实例（优先级高于 `readListenerClass`） | `(ListAnalysisEventListener<T>) -> FastExcelImportBuilder<T>` | `null` |
| `readListener(Class<? extends ListAnalysisEventListener<?>> listenerClass)` | 指定自定义读取监听器类（由引擎实例化） | `(Class<? extends ListAnalysisEventListener<?>>) -> FastExcelImportBuilder<T>` | `DefaultAnalysisEventListener.class` |
| `converter(Converter<?>... converters)` | 注册自定义 `Converter` 实例 | `(Converter<?>...) -> FastExcelImportBuilder<T>` | 空列表 |
| `converter(Class<? extends Converter>... converters)` | 注册自定义 `Converter` 类 | `(Class<? extends Converter>...) -> FastExcelImportBuilder<T>` | 空列表 |
| `progressListener(ImportProgressListener listener)` | 注册导入进度监听器（默认每 100 行回调） | `(ImportProgressListener) -> FastExcelImportBuilder<T>` | `null` |
| `progressListener(ImportProgressListener listener, int interval)` | 注册导入进度监听器并指定回调行间隔 | `(ImportProgressListener, int) -> FastExcelImportBuilder<T>` | 间隔 `100` 行 |
| `engine(ExcelImportEngine engine)` | 显式覆盖本次导入使用的 `ExcelImportEngine` 实例 | `(ExcelImportEngine) -> FastExcelImportBuilder<T>` | `FastExcelPlus.getDefaultImportEngine()` |
| `doRead()` | 终端方法：执行导入并仅返回校验通过的数据列表 | `() -> List<T>` | — |
| `doReadWithResult()` | 终端方法：执行导入并返回包含数据与校验错误的 `ImportResult<T>` | `() -> ImportResult<T>` | — |
| `doReadBatch(int batchSize, Consumer<List<T>> batchConsumer)` | 终端方法：大文件分批流式导入，返回总消费行数 | `(int, Consumer<List<T>>) -> long` | — |

### `ImportConfig<T>` 配置项

支持链式 Setter（`@Accessors(chain = true)`）：

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `dataClass` | 目标映射实体类（必填） | `Class<T>` | `null` |
| `sheetNo` | 读取的 Sheet 序号（从 0 开始） | `Integer` | `null` |
| `sheetName` | 读取的 Sheet 名称 | `String` | `null` |
| `headRowNumber` | 表头占用行数 | `Integer` | `null` |
| `password` | 加密工作簿密码 | `String` | `null` |
| `ignoreEmptyRow` | 是否跳过空行 | `boolean` | `true` |
| `imageReadMode` | 图片读取模式 | `ImportExcel.ImageReadMode` | `ImageReadMode.AUTO` |
| `readListener` | 自定义监听器实例 | `ListAnalysisEventListener<T>` | `null` |
| `readListenerClass` | 自定义监听器类 | `Class<? extends ListAnalysisEventListener<?>>` | `DefaultAnalysisEventListener.class` |
| `converterClasses` | 自定义 `Converter` 类型列表 | `List<Class<? extends Converter>>` | 空 `ArrayList` |
| `converters` | 自定义 `Converter` 实例列表 | `List<Converter<?>>` | 空 `ArrayList` |
| `progressListener` | 导入进度回调监听器 | `ImportProgressListener` | `null` |
| `progressInterval` | 进度回调触发间隔（行数） | `int` | `100` |

### `ImportResult<T>` API 参考

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `getData()` | 获取校验通过的实体数据列表（永不为 `null`） | `() -> List<T>` | 空列表 |
| `getErrors()` | 获取校验失败的行错误信息列表（永不为 `null`） | `() -> List<ErrorMessage>` | 空列表 |
| `hasErrors()` | 判断是否存在校验失败的行 | `() -> boolean` | `false` |
| `getSuccessCount()` | 获取校验通过的数据条数（`data.size()`） | `() -> int` | `0` |
| `getErrorCount()` | 获取校验失败的行数（`errors.size()`） | `() -> int` | `0` |
