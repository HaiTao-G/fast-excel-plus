---
title: 导入进度与错误处理
outline: [2, 3]
---

# 🚨 导入进度与错误处理

在大文件导入场景下，通常需要实时追踪导入进度，并将校验失败的行号、字段、错误类型和原始值以结构化方式返回给前端，或按“严格模式 / 跳过错误部分导入模式”灵活处理。

## 一、导入进度回调（`@ImportProgress`）

### 1. 实现 `ImportProgressListener`

将监听器注册为 Spring Bean，即可在回调中写入日志、更新 Redis 或通过 SSE 推送进度：

```java
@Component
@Slf4j
public class MyImportProgressListener implements ImportProgressListener {

    @Override
    public void onStart(int totalRows, String sheetName) {
        log.info("开始导入 Sheet [{}]，预估总行数: {}", sheetName, totalRows);
    }

    @Override
    public void onProgress(int currentRow, int totalRows, double percentage, String sheetName) {
        log.info("Sheet [{}] 导入进度: {}/{} ({}%)",
            sheetName, currentRow, totalRows, String.format("%.2f", percentage));
    }

    @Override
    public void onComplete(int totalRows, String sheetName) {
        log.info("Sheet [{}] 导入完成，共处理 {} 行", sheetName, totalRows);
    }

    @Override
    public void onError(Exception exception, String sheetName) {
        log.error("Sheet [{}] 导入异常: {}", sheetName, exception.getMessage(), exception);
    }
}
```

### 2. 注解式启用 `@ImportProgress`

```java
@PostMapping("/with-progress")
@ImportProgress(listener = SseImportProgressListener.class, interval = 100)
public ResponseEntity<?> importWithProgress(
        @ImportExcel List<UserDTO> users,
        @RequestAttribute(name = "excelErrors", required = false) List<ErrorMessage> excelErrors,
        @RequestParam(value = "skipErrors", defaultValue = "false") boolean skipErrors
) {
    // 处理数据与错误（见下文严格模式与跳过错误模式）
}
```

### 3. 编程式启用

```java
ImportResult<UserDTO> result = FastExcelPlus.read(inputStream, UserDTO.class)
    .progressListener(myImportProgressListener, 100)
    .doReadWithResult();
```

### `@ImportProgress` 注解参数

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `listener` | 进度监听器实现类（必须实现 `ImportProgressListener` 接口，建议注册为 Spring Bean） | `Class<? extends ImportProgressListener>` | 必填 |
| `interval` | 进度更新间隔（行数）。`1` 表示每行触发，`0` 表示仅在开始与结束时触发 | `int` | `100` |
| `enabled` | 是否启用进度回调 | `boolean` | `true` |

### `ImportProgressListener` 回调方法

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `onStart(int totalRows, String sheetName)` | 导入开始时触发，`totalRows` 为预估总行数 | `void` | — |
| `onProgress(int currentRow, int totalRows, double percentage, String sheetName)` | 按 `interval` 间隔触发进度更新，`percentage` 范围为 `0`–`100` | `void` | — |
| `onComplete(int totalRows, String sheetName)` | 导入完成时触发，`totalRows` 为实际导入总行数 | `void` | — |
| `onError(Exception exception, String sheetName)` | 导入过程中发生异常时触发 | `void` | — |

---

## 二、结构化校验错误处理（`ErrorMessage` 与 `FieldError`）

框架在校验失败时，会将每行错误封装为 `ErrorMessage` 并注入请求属性 `excelErrors`（以及 `BindingResult`）。

### 1. 返回结构化错误明细

参考 `ImportController.importWithValidationStructured`：

```java
@PostMapping("/validate-structured")
public ResponseEntity<?> importWithValidationStructured(
        @ImportExcel List<UserDTO> users,
        @RequestAttribute(name = "excelErrors", required = false) List<ErrorMessage> excelErrors
) {
    Map<String, Object> result = new HashMap<>();
    if (!CollectionUtils.isEmpty(excelErrors)) {
        List<Map<String, Object>> structuredErrors = new ArrayList<>();
        excelErrors.forEach(em -> em.getFieldErrors().forEach(fe -> {
            Map<String, Object> error = new HashMap<>();
            error.put("lineNum", em.getLineNum());
            error.put("fieldName", fe.getFieldName());
            error.put("propertyName", fe.getPropertyName());
            error.put("errorType", fe.getErrorType());
            error.put("message", fe.getMessage());
            error.put("fullMessage", fe.getFullMessage());
            error.put("fieldValue", fe.getFieldValue());
            structuredErrors.add(error);
        }));

        result.put("success", false);
        result.put("errors", structuredErrors);
        result.put("validCount", users.size());
        result.put("errorCount", excelErrors.stream().mapToInt(ErrorMessage::getErrorCount).sum());
        return ResponseEntity.badRequest().body(result);
    }
    return ResponseEntity.ok(users);
}
```

### 2. 按错误类型分组（必填 / 格式 / 范围 / 其他）

利用 `ErrorMessage` 内置分类方法，可直接向前端展示分组后的错误汇总（参考 `ImportController.importWithValidationGrouped`）：

```java
@PostMapping("/validate-grouped")
public ResponseEntity<?> importWithValidationGrouped(
        @ImportExcel List<UserDTO> users,
        @RequestAttribute(name = "excelErrors", required = false) List<ErrorMessage> excelErrors
) {
    if (!CollectionUtils.isEmpty(excelErrors)) {
        Map<String, List<String>> groupedErrors = new HashMap<>();
        groupedErrors.put("必填错误", new ArrayList<>());
        groupedErrors.put("格式错误", new ArrayList<>());
        groupedErrors.put("范围错误", new ArrayList<>());
        groupedErrors.put("其他错误", new ArrayList<>());

        excelErrors.forEach(em -> {
            em.getRequiredErrors().forEach(fe ->
                groupedErrors.get("必填错误").add("行号 " + em.getLineNum() + "：" + fe.getFullMessage()));
            em.getFormatErrors().forEach(fe ->
                groupedErrors.get("格式错误").add("行号 " + em.getLineNum() + "：" + fe.getFullMessage()));
            em.getRangeErrors().forEach(fe ->
                groupedErrors.get("范围错误").add("行号 " + em.getLineNum() + "：" + fe.getFullMessage()));
            em.getFieldErrors().stream()
                .filter(fe -> !fe.isRequiredError() && !fe.isFormatError() && !fe.isRangeError())
                .forEach(fe ->
                    groupedErrors.get("其他错误").add("行号 " + em.getLineNum() + "：" + fe.getFullMessage()));
        });
        groupedErrors.entrySet().removeIf(entry -> entry.getValue().isEmpty());
        return ResponseEntity.badRequest().body(groupedErrors);
    }
    return ResponseEntity.ok(users);
}
```

### 3. 严格模式 vs 跳过错误部分导入（`skipErrors`）

由于 `users` 中已经仅包含校验通过的行，Controller 可通过一个布尔参数轻松在“全量拒绝（严格模式）”和“跳过错误行继续入库（部分导入模式）”之间切换（参考 `ImportController.importWithProgress`）：

```java
if (!CollectionUtils.isEmpty(excelErrors)) {
    if (skipErrors) {
        // 跳过错误模式：仅保存校验通过的 users，并返回跳过统计与错误摘要
        userService.batchSave(users);
        result.put("success", true);
        result.put("successCount", users.size());
        result.put("errorCount", excelErrors.size());
        return ResponseEntity.ok(result);
    } else {
        // 严格模式：发现任意错误即拒绝整批导入
        result.put("success", false);
        result.put("errorCount", excelErrors.size());
        return ResponseEntity.badRequest().body(result);
    }
}
```

### `ErrorMessage` API 一览

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `lineNum` | 出错数据在 Excel 中的行号（从第 2 行起算） | `Long` | `null` |
| `fieldErrors` | 当前行所有字段的结构化错误详情集合 | `Set<FieldError>` | 空集合 |
| `errors` | 简单字符串错误集合（已标记 `@Deprecated`，保留用于向后兼容） | `Set<String>` | 空集合 |
| `getErrorMessages()` | 获取所有默认格式错误消息（`【字段名】错误消息`） | `Set<String>` | — |
| `getSimpleErrorMessages()` | 获取简洁格式错误消息（`字段名: 错误消息`） | `Set<String>` | — |
| `getDetailedErrorMessages()` | 获取详细格式错误消息（`【字段名】[错误类型] 错误消息`） | `Set<String>` | — |
| `getFieldErrorsByName(String fieldName)` | 按 Excel 列名筛选该字段的错误 | `Set<FieldError>` | — |
| `getRequiredErrors()` | 筛选必填类错误（`NotNull` / `NotBlank` / `NotEmpty`） | `Set<FieldError>` | — |
| `getFormatErrors()` | 筛选格式类错误（`Email` / `Pattern` / `Digits`） | `Set<FieldError>` | — |
| `getRangeErrors()` | 筛选范围类错误（`Size` / `Min` / `Max` / `DecimalMin` / `DecimalMax`） | `Set<FieldError>` | — |
| `hasErrors()` | 判断当前行是否存在任何错误 | `boolean` | — |
| `getErrorCount()` | 获取当前行的字段错误总数 | `int` | — |

### `FieldError` API 一览

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `fieldName` | 字段名称（Excel 表头列名） | `String` | `null` |
| `propertyName` | Java 实体属性名 | `String` | `null` |
| `errorType` | 校验错误类型（如 `NotNull`、`NotBlank`、`Email`、`Size`、`Min`、`Max`、`Pattern` 等） | `String` | `null` |
| `message` | 原始校验失败提示消息 | `String` | `null` |
| `fullMessage` | 包含字段名的格式化完整消息 | `String` | `null` |
| `fieldValue` | 触发校验失败的原始字段值 | `Object` | `null` |
| `constraintDetails` | 约束注解的补充详情（可选） | `String` | `null` |
| `getDefaultMessage()` | 返回 `fullMessage`，为空时拼接 `【fieldName】message` | `String` | — |
| `getSimpleMessage()` | 返回 `fieldName: message` | `String` | — |
| `getDetailedMessage()` | 返回 `【fieldName】[errorType] message` | `String` | — |
| `isRequiredError()` | 是否为必填错误（`NotNull` / `NotBlank` / `NotEmpty`） | `boolean` | — |
| `isFormatError()` | 是否为格式错误（`Email` / `Pattern` / `Digits`） | `boolean` | — |
| `isRangeError()` | 是否为范围错误（`Size` / `Min` / `Max` / `DecimalMin` / `DecimalMax`） | `boolean` | — |

---

## 三、独立容错读取监听器（`ErrorCollectingReadListener`）

在直接使用底层 `FastExcel.read(...)` 读取文件、希望**遇到类型转换异常时不中断解析而是收集全部错误**时，可使用 `ErrorCollectingReadListener<T>`（参考 `ErrorCollectionTest`）：

```java
ErrorCollectingReadListener<UserImportData> listener = new ErrorCollectingReadListener<>();
listener.setContinueOnError(true) // 遇到转换异常继续解析后续行
        .setMaxErrors(100)        // 错误达到上限时提前终止
        .setDataConsumer(batch -> userService.batchSave(batch)); // 每 500 行分批消费合法数据

FastExcel.read(new File(filePath), UserImportData.class, listener)
    .sheet()
    .doRead();

if (listener.hasErrors()) {
    for (ExcelReadError error : listener.getErrors()) {
        log.warn("第 {} 行出错: {}", error.getExcelRowNumber(), error.getFormattedMessage());
    }
}
List<UserImportData> validData = listener.getValidData();
```

### `ErrorCollectingReadListener` 与 `ExcelReadError` 核心 API

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `setContinueOnError(boolean)` | 遇到解析异常时是否继续读取后续行 | `ErrorCollectingReadListener<T>` | `true` |
| `setMaxErrors(int)` | 最大允许收集错误数，超过后立即抛出异常终止读取 | `ErrorCollectingReadListener<T>` | `Integer.MAX_VALUE` |
| `setDataConsumer(Consumer<List<T>>)` | 合法数据每满 500 行触发一次分批回调 | `ErrorCollectingReadListener<T>` | `null` |
| `getValidData()` / `getValidDataCount()` | 获取所有合法数据列表及数量 | `List<T>` / `int` | 空列表 / `0` |
| `getErrors()` / `getErrorCount()` / `hasErrors()` | 获取收集到的 `ExcelReadError` 列表、数量及是否存在错误 | `List<ExcelReadError>` / `int` / `boolean` | 空列表 / `0` / `false` |
| `ExcelReadError.getFormattedMessage()` | 返回包含 Sheet 名、Excel 行号（1-based）、列名、错误原因与单元格值的可读文本 | `String` | — |
| `ExcelReadError.ErrorType` | 错误类型枚举：`TYPE_CONVERSION`、`VALIDATION`、`REQUIRED_FIELD_EMPTY`、`INVALID_FORMAT`、`DUPLICATE_VALUE`、`UNKNOWN` | `enum` | — |

::: tip 最佳实践延伸
- 需要“先上传预览校验、确认无误后再提交入库”的两阶段流程？查看 [导入预检与确认](/practice/preview-import)
- 需要结合后台异步线程与 SSE 实时推送进度条？查看 [异步任务与 SSE 进度推送](/practice/async-sse-progress)
:::
