---
title: Basic Import & Result Validation
outline: [2, 3]
---

# 📥 Basic Import & Result Validation

`FastExcelPlus.read(...)` provides programmatic import powered by the exact same core engine (`ExcelImportEngine`) as `@ImportExcel`, supporting four input sources: `InputStream`, `File`, file path `String`, and `byte[]`.

## 1. Four Data Source Entry Points

```java
// 1. Import from an InputStream (e.g., MultipartFile or OSS download stream)
List<UserDTO> list1 = FastExcelPlus.read(inputStream, UserDTO.class).doRead();

// 2. Import from a local File
List<UserDTO> list2 = FastExcelPlus.read(new File("/tmp/users.xlsx"), UserDTO.class).doRead();

// 3. Import from a local file path
List<UserDTO> list3 = FastExcelPlus.read("/tmp/users.xlsx", UserDTO.class).doRead();

// 4. Import from a byte array
List<UserDTO> list4 = FastExcelPlus.read(bytes, UserDTO.class).doRead();
```

## 2. Obtaining Full Import Results & Validation Errors (`ImportResult<T>`)

Use `.doReadWithResult()` to retrieve both **valid rows that passed validation** and **row-level / field-level validation errors**, ensuring that invalid rows do not abort parsing of valid ones.

Reference example: `ProgrammaticImportController#singleImport`:

```java
FastExcelPlus.FastExcelImportBuilder<UserDTO> builder =
        FastExcelPlus.read(file.getInputStream(), UserDTO.class)
                .sheetNo(0)                 // Read the 1st sheet (or use .sheetName("Users"))
                .headRowNumber(1)           // Custom header row count
                .ignoreEmptyRow(true);      // Skip empty rows (default: true)

if (password != null && !password.isEmpty()) {
    builder.password(password);
}

ImportResult<UserDTO> result = builder.doReadWithResult();

List<UserDTO> validUsers = result.getData();
int successCount = result.getSuccessCount();

if (result.hasErrors()) {
    log.warn("Found {} rows with validation errors", result.getErrorCount());
    for (ErrorMessage error : result.getErrors()) {
        // Get row-level error messages (recommended replacement for deprecated getErrors())
        log.warn("Row {} errors: {}", error.getLineNum(), error.getErrorMessages());
        // Iterate structured field errors for fine-grained frontend cell highlighting
        for (FieldError fe : error.getFieldErrors()) {
            log.warn("  field={}, rawValue={}, reason={}", fe.getFieldName(), fe.getFieldValue(), fe.getMessage());
        }
    }
}
```

## 3. Reading Encrypted Excel Files

If the uploaded or downloaded Excel file is password-protected, chain `.password(...)` to decrypt and read it automatically:

```java
List<OrderDTO> orders = FastExcelPlus.read(encryptedStream, OrderDTO.class)
    .password("secret2026")
    .doRead();
```

## 4. Cross-Field Validation, Image Reading & Progress Callbacks

```java
ImportResult<OrderDTO> result = FastExcelPlus.read(inputStream, OrderDTO.class)
    // Switch to the cross-field validation listener (supports 10 cross-field annotations)
    .readListener(new CrossFieldValidationListener())
    // Image read mode: AUTO (default) / DRAWING / BASE64
    .imageReadMode(ImportExcel.ImageReadMode.AUTO)
    // Custom converter instance
    .converter(new CustomStatusConverter())
    // Import progress callback (supports both standard reads and @FlattenList aggregation reads)
    .progressListener(myImportProgressListener, 100)
    .doReadWithResult();
```

::: tip Automatic Entity Enhancement Recognition
Without manually registering extra listeners, `ExcelImportEngine` automatically recognizes annotations on entity classes (including inherited superclass fields):
- `@ExcelImage` (hybrid Drawing coordinate extraction + Base64 reading)
- `@FlattenList` (multi-row master-detail aggregation)
- `@NestedProperty` (automatic instantiation and population of nested child objects)
- `@ExcelLine` (automatic row number population)
- JSR-380 single-field validation annotations (`@NotBlank`, `@Email`, `@Min`, etc.)
:::

---

## 5. API Reference

### `FastExcelPlus.read(...)` Entry Points & `FastExcelImportBuilder<T>`

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `FastExcelPlus.read(InputStream inputStream, Class<T> dataClass)` | Creates a single-sheet import builder from an `InputStream` | `(InputStream, Class<T>) -> FastExcelImportBuilder<T>` | — |
| `FastExcelPlus.read(File file, Class<T> dataClass)` | Creates a single-sheet import builder from a local `File` | `(File, Class<T>) -> FastExcelImportBuilder<T>` | — |
| `FastExcelPlus.read(String filePath, Class<T> dataClass)` | Creates a single-sheet import builder from a local file path | `(String, Class<T>) -> FastExcelImportBuilder<T>` | — |
| `FastExcelPlus.read(byte[] bytes, Class<T> dataClass)` | Creates a single-sheet import builder from a byte array | `(byte[], Class<T>) -> FastExcelImportBuilder<T>` | — |
| `sheetNo(int sheetNo)` | Specifies the 0-based sheet index to read | `(int) -> FastExcelImportBuilder<T>` | `null` (first sheet) |
| `sheetName(String sheetName)` | Specifies the sheet name to read | `(String) -> FastExcelImportBuilder<T>` | `null` |
| `headRowNumber(int headRowNumber)` | Specifies the number of header rows | `(int) -> FastExcelImportBuilder<T>` | `null` (FastExcel default `1`) |
| `password(String password)` | Sets the decryption password for encrypted workbooks | `(String) -> FastExcelImportBuilder<T>` | `null` |
| `ignoreEmptyRow(boolean ignoreEmptyRow)` | Whether to skip empty rows | `(boolean) -> FastExcelImportBuilder<T>` | `true` |
| `imageReadMode(ImportExcel.ImageReadMode imageReadMode)` | Sets the `@ExcelImage` read mode (`AUTO` / `DRAWING` / `BASE64`) | `(ImageReadMode) -> FastExcelImportBuilder<T>` | `ImageReadMode.AUTO` |
| `readListener(ListAnalysisEventListener<T> listener)` | Specifies a custom read listener instance (takes precedence over `readListenerClass`) | `(ListAnalysisEventListener<T>) -> FastExcelImportBuilder<T>` | `null` |
| `readListener(Class<? extends ListAnalysisEventListener<?>> listenerClass)` | Specifies a custom read listener class (instantiated by the engine) | `(Class<? extends ListAnalysisEventListener<?>>) -> FastExcelImportBuilder<T>` | `DefaultAnalysisEventListener.class` |
| `converter(Converter<?>... converters)` | Registers custom `Converter` instances | `(Converter<?>...) -> FastExcelImportBuilder<T>` | Empty list |
| `converter(Class<? extends Converter>... converters)` | Registers custom `Converter` classes | `(Class<? extends Converter>...) -> FastExcelImportBuilder<T>` | Empty list |
| `progressListener(ImportProgressListener listener)` | Registers an import progress listener (callbacks every 100 rows by default) | `(ImportProgressListener) -> FastExcelImportBuilder<T>` | `null` |
| `progressListener(ImportProgressListener listener, int interval)` | Registers an import progress listener with a custom row interval | `(ImportProgressListener, int) -> FastExcelImportBuilder<T>` | Interval `100` rows |
| `engine(ExcelImportEngine engine)` | Explicitly overrides the `ExcelImportEngine` instance for this import | `(ExcelImportEngine) -> FastExcelImportBuilder<T>` | `FastExcelPlus.getDefaultImportEngine()` |
| `doRead()` | Terminal operation: executes the import and returns only valid rows | `() -> List<T>` | — |
| `doReadWithResult()` | Terminal operation: executes the import and returns `ImportResult<T>` with valid data and errors | `() -> ImportResult<T>` | — |
| `doReadBatch(int batchSize, Consumer<List<T>> batchConsumer)` | Terminal operation: streams large files in batches and returns the total rows consumed | `(int, Consumer<List<T>>) -> long` | — |

### `ImportConfig<T>` Configuration Options

Supports chained setters (`@Accessors(chain = true)`):

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `dataClass` | Target mapping entity class (required) | `Class<T>` | `null` |
| `sheetNo` | 0-based sheet index to read | `Integer` | `null` |
| `sheetName` | Sheet name to read | `String` | `null` |
| `headRowNumber` | Number of header rows | `Integer` | `null` |
| `password` | Encrypted workbook password | `String` | `null` |
| `ignoreEmptyRow` | Whether to skip empty rows | `boolean` | `true` |
| `imageReadMode` | Image read mode | `ImportExcel.ImageReadMode` | `ImageReadMode.AUTO` |
| `readListener` | Custom listener instance | `ListAnalysisEventListener<T>` | `null` |
| `readListenerClass` | Custom listener class | `Class<? extends ListAnalysisEventListener<?>>` | `DefaultAnalysisEventListener.class` |
| `converterClasses` | List of custom `Converter` classes | `List<Class<? extends Converter>>` | Empty `ArrayList` |
| `converters` | List of custom `Converter` instances | `List<Converter<?>>` | Empty `ArrayList` |
| `progressListener` | Import progress callback listener | `ImportProgressListener` | `null` |
| `progressInterval` | Progress callback trigger interval (in rows) | `int` | `100` |

### `ImportResult<T>` API Reference

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `getData()` | Returns the list of valid entities (never `null`) | `() -> List<T>` | Empty list |
| `getErrors()` | Returns the list of row validation errors (never `null`) | `() -> List<ErrorMessage>` | Empty list |
| `hasErrors()` | Returns whether any row failed validation | `() -> boolean` | `false` |
| `getSuccessCount()` | Returns the number of valid rows (`data.size()`) | `() -> int` | `0` |
| `getErrorCount()` | Returns the number of failed rows (`errors.size()`) | `() -> int` | `0` |
