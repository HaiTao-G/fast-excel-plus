---
title: Import Progress & Error Handling
outline: [2, 3]
---

# 🚨 Import Progress & Error Handling

When importing large files, you typically need to track progress in real time, return structured validation failures (row number, field, error type, and raw value) to the frontend, and flexibly choose between strict mode and partial-import (skip-errors) mode.

## 1. Import Progress Callbacks (`@ImportProgress`)

### 1. Implement `ImportProgressListener`

Register your listener as a Spring Bean to log progress, update Redis, or push updates via SSE inside the callbacks:

```java
@Component
@Slf4j
public class MyImportProgressListener implements ImportProgressListener {

    @Override
    public void onStart(int totalRows, String sheetName) {
        log.info("Started importing sheet [{}], estimated total rows: {}", sheetName, totalRows);
    }

    @Override
    public void onProgress(int currentRow, int totalRows, double percentage, String sheetName) {
        log.info("Sheet [{}] import progress: {}/{} ({}%)",
            sheetName, currentRow, totalRows, String.format("%.2f", percentage));
    }

    @Override
    public void onComplete(int totalRows, String sheetName) {
        log.info("Finished importing sheet [{}], total rows processed: {}", sheetName, totalRows);
    }

    @Override
    public void onError(Exception exception, String sheetName) {
        log.error("Error importing sheet [{}]: {}", sheetName, exception.getMessage(), exception);
    }
}
```

### 2. Enable via `@ImportProgress` Annotation

```java
@PostMapping("/with-progress")
@ImportProgress(listener = SseImportProgressListener.class, interval = 100)
public ResponseEntity<?> importWithProgress(
        @ImportExcel List<UserDTO> users,
        @RequestAttribute(name = "excelErrors", required = false) List<ErrorMessage> excelErrors,
        @RequestParam(value = "skipErrors", defaultValue = "false") boolean skipErrors
) {
    // Handle valid data and errors (see Strict Mode vs. Skip-Errors Mode below)
}
```

### 3. Enable Programmatically

```java
ImportResult<UserDTO> result = FastExcelPlus.read(inputStream, UserDTO.class)
    .progressListener(myImportProgressListener, 100)
    .doReadWithResult();
```

### `@ImportProgress` Annotation Parameters

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `listener` | Progress listener implementation class (must implement `ImportProgressListener`; registering it as a Spring Bean is recommended) | `Class<? extends ImportProgressListener>` | Required |
| `interval` | Progress update interval (in rows). `1` fires on every row; `0` fires only on start and completion | `int` | `100` |
| `enabled` | Whether progress callbacks are enabled | `boolean` | `true` |

### `ImportProgressListener` Callback Methods

| API | Description | Return Type | Default |
| :--- | :--- | :--- | :--- |
| `onStart(int totalRows, String sheetName)` | Triggered when import starts; `totalRows` is the estimated row count | `void` | — |
| `onProgress(int currentRow, int totalRows, double percentage, String sheetName)` | Triggered every `interval` rows; `percentage` ranges from `0` to `100` | `void` | — |
| `onComplete(int totalRows, String sheetName)` | Triggered when import finishes; `totalRows` is the actual number of imported rows | `void` | — |
| `onError(Exception exception, String sheetName)` | Triggered when an exception occurs during import | `void` | — |

---

## 2. Structured Validation Error Handling (`ErrorMessage` & `FieldError`)

When validation fails, the framework wraps each row's errors into an `ErrorMessage` and injects the list into the `excelErrors` request attribute (as well as `BindingResult`).

### 1. Return Structured Error Details

See `ImportController.importWithValidationStructured`:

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

### 2. Group Errors by Type (Required / Format / Range / Other)

Use `ErrorMessage`'s built-in categorization methods to present grouped error summaries to the frontend (see `ImportController.importWithValidationGrouped`):

```java
@PostMapping("/validate-grouped")
public ResponseEntity<?> importWithValidationGrouped(
        @ImportExcel List<UserDTO> users,
        @RequestAttribute(name = "excelErrors", required = false) List<ErrorMessage> excelErrors
) {
    if (!CollectionUtils.isEmpty(excelErrors)) {
        Map<String, List<String>> groupedErrors = new HashMap<>();
        groupedErrors.put("Required Errors", new ArrayList<>());
        groupedErrors.put("Format Errors", new ArrayList<>());
        groupedErrors.put("Range Errors", new ArrayList<>());
        groupedErrors.put("Other Errors", new ArrayList<>());

        excelErrors.forEach(em -> {
            em.getRequiredErrors().forEach(fe ->
                groupedErrors.get("Required Errors").add("Row " + em.getLineNum() + ": " + fe.getFullMessage()));
            em.getFormatErrors().forEach(fe ->
                groupedErrors.get("Format Errors").add("Row " + em.getLineNum() + ": " + fe.getFullMessage()));
            em.getRangeErrors().forEach(fe ->
                groupedErrors.get("Range Errors").add("Row " + em.getLineNum() + ": " + fe.getFullMessage()));
            em.getFieldErrors().stream()
                .filter(fe -> !fe.isRequiredError() && !fe.isFormatError() && !fe.isRangeError())
                .forEach(fe ->
                    groupedErrors.get("Other Errors").add("Row " + em.getLineNum() + ": " + fe.getFullMessage()));
        });
        groupedErrors.entrySet().removeIf(entry -> entry.getValue().isEmpty());
        return ResponseEntity.badRequest().body(groupedErrors);
    }
    return ResponseEntity.ok(users);
}
```

### 3. Strict Mode vs. Skip-Errors Partial Import (`skipErrors`)

Because `users` already contains only the rows that passed validation, your Controller can easily toggle between rejecting the entire batch (strict mode) and persisting valid rows while skipping invalid ones (partial-import mode) using a single boolean parameter (see `ImportController.importWithProgress`):

```java
if (!CollectionUtils.isEmpty(excelErrors)) {
    if (skipErrors) {
        // Skip-errors mode: save only valid rows and return summary counts
        userService.batchSave(users);
        result.put("success", true);
        result.put("successCount", users.size());
        result.put("errorCount", excelErrors.size());
        return ResponseEntity.ok(result);
    } else {
        // Strict mode: reject the entire batch if any error is found
        result.put("success", false);
        result.put("errorCount", excelErrors.size());
        return ResponseEntity.badRequest().body(result);
    }
}
```

### `ErrorMessage` API Reference

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `lineNum` | Excel row number of the failing row (starts from row 2) | `Long` | `null` |
| `fieldErrors` | Set of structured field-level error details for the current row | `Set<FieldError>` | Empty set |
| `errors` | Simple string error set (marked `@Deprecated`, kept for backward compatibility) | `Set<String>` | Empty set |
| `getErrorMessages()` | Returns all errors in the default format (`【fieldName】message`) | `Set<String>` | — |
| `getSimpleErrorMessages()` | Returns errors in concise format (`fieldName: message`) | `Set<String>` | — |
| `getDetailedErrorMessages()` | Returns errors in detailed format (`【fieldName】[errorType] message`) | `Set<String>` | — |
| `getFieldErrorsByName(String fieldName)` | Filters field errors by Excel column header name | `Set<FieldError>` | — |
| `getRequiredErrors()` | Filters required-field errors (`NotNull` / `NotBlank` / `NotEmpty`) | `Set<FieldError>` | — |
| `getFormatErrors()` | Filters format errors (`Email` / `Pattern` / `Digits`) | `Set<FieldError>` | — |
| `getRangeErrors()` | Filters range errors (`Size` / `Min` / `Max` / `DecimalMin` / `DecimalMax`) | `Set<FieldError>` | — |
| `hasErrors()` | Returns whether the current row has any errors | `boolean` | — |
| `getErrorCount()` | Returns the total number of field errors on the current row | `int` | — |

### `FieldError` API Reference

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `fieldName` | Field name (Excel column header name) | `String` | `null` |
| `propertyName` | Java entity property name | `String` | `null` |
| `errorType` | Validation error type (e.g., `NotNull`, `NotBlank`, `Email`, `Size`, `Min`, `Max`, `Pattern`) | `String` | `null` |
| `message` | Raw validation failure message | `String` | `null` |
| `fullMessage` | Formatted full message including the field name | `String` | `null` |
| `fieldValue` | Raw field value that triggered the validation failure | `Object` | `null` |
| `constraintDetails` | Optional supplementary details from the constraint annotation | `String` | `null` |
| `getDefaultMessage()` | Returns `fullMessage`, falling back to `【fieldName】message` if empty | `String` | — |
| `getSimpleMessage()` | Returns `fieldName: message` | `String` | — |
| `getDetailedMessage()` | Returns `【fieldName】[errorType] message` | `String` | — |
| `isRequiredError()` | Whether this is a required-field error (`NotNull` / `NotBlank` / `NotEmpty`) | `boolean` | — |
| `isFormatError()` | Whether this is a format error (`Email` / `Pattern` / `Digits`) | `boolean` | — |
| `isRangeError()` | Whether this is a range error (`Size` / `Min` / `Max` / `DecimalMin` / `DecimalMax`) | `boolean` | — |

---

## 3. Standalone Fault-Tolerant Read Listener (`ErrorCollectingReadListener`)

When reading files directly via the lower-level `FastExcel.read(...)` API and you want to **collect all type-conversion errors without aborting the read**, use `ErrorCollectingReadListener<T>` (see `ErrorCollectionTest`):

```java
ErrorCollectingReadListener<UserImportData> listener = new ErrorCollectingReadListener<>();
listener.setContinueOnError(true) // Continue parsing subsequent rows on conversion errors
        .setMaxErrors(100)        // Stop early once the error threshold is reached
        .setDataConsumer(batch -> userService.batchSave(batch)); // Consume valid rows in batches of 500

FastExcel.read(new File(filePath), UserImportData.class, listener)
    .sheet()
    .doRead();

if (listener.hasErrors()) {
    for (ExcelReadError error : listener.getErrors()) {
        log.warn("Error on row {}: {}", error.getExcelRowNumber(), error.getFormattedMessage());
    }
}
List<UserImportData> validData = listener.getValidData();
```

### `ErrorCollectingReadListener` & `ExcelReadError` Core API

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `setContinueOnError(boolean)` | Whether to continue reading subsequent rows when a parsing exception occurs | `ErrorCollectingReadListener<T>` | `true` |
| `setMaxErrors(int)` | Maximum number of errors to collect before immediately throwing an exception to abort reading | `ErrorCollectingReadListener<T>` | `Integer.MAX_VALUE` |
| `setDataConsumer(Consumer<List<T>>)` | Batch callback triggered every 500 valid rows | `ErrorCollectingReadListener<T>` | `null` |
| `getValidData()` / `getValidDataCount()` | Returns all valid rows and their count | `List<T>` / `int` | Empty list / `0` |
| `getErrors()` / `getErrorCount()` / `hasErrors()` | Returns the collected `ExcelReadError` list, count, and whether any errors occurred | `List<ExcelReadError>` / `int` / `boolean` | Empty list / `0` / `false` |
| `ExcelReadError.getFormattedMessage()` | Returns a human-readable string containing the sheet name, 1-based Excel row number, column name, error cause, and cell value | `String` | — |
| `ExcelReadError.ErrorType` | Error type enum: `TYPE_CONVERSION`, `VALIDATION`, `REQUIRED_FIELD_EMPTY`, `INVALID_FORMAT`, `DUPLICATE_VALUE`, `UNKNOWN` | `enum` | — |

::: tip Best Practices
- Need a two-phase "upload & preview validation first, then confirm to commit" workflow? See [Import Preview & Confirmation](/en/practice/preview-import)
- Need background async execution paired with real-time SSE progress bars? See [Async Tasks & SSE Progress Streaming](/en/practice/async-sse-progress)
:::
