---
title: Streaming Batch & Multi-Sheet Import
outline: [2, 3]
---

# 🌊 Streaming Batch & Multi-Sheet Import

When dealing with large files containing hundreds of thousands of rows or complex workbooks with multiple business sheets, reading everything into a single `List<T>` can cause memory spikes or require repeated parsing. Programmatic import provides two advanced capabilities: **streaming batch consumption (`doReadBatch`)** and **single-pass multi-sheet import (`FastExcelPlus.readSheets`)**.

## 1. Large-File Streaming Batch Import (`doReadBatch`)

Each time `batchSize` rows are parsed, `Consumer<List<T>>` is invoked immediately and the batch buffer is released, keeping memory footprint constant at `O(batchSize)`—ideal for bulk database inserts or publishing to message queues.

Reference example: `ProgrammaticImportController#batchImport`:

```java
AtomicInteger batchCount = new AtomicInteger();
List<Integer> batchSizes = new ArrayList<>();

FastExcelPlus.FastExcelImportBuilder<UserDTO> builder =
        FastExcelPlus.read(file.getInputStream(), UserDTO.class)
                .sheetNo(0)
                .progressListener(progressListener, 500);

if (password != null && !password.isEmpty()) {
    builder.password(password);
}

long totalRows = builder.doReadBatch(500, batch -> {
    int idx = batchCount.incrementAndGet();
    batchSizes.add(batch.size());
    // Perform a batch DB insert every 500 rows; memory is reclaimed immediately afterward
    userMapper.insertBatch(batch);
    log.info("[BatchImport] Processed batch #{}, size={}", idx, batch.size());
});

log.info("Streaming batch import complete: {} batches, {} total rows", batchCount.get(), totalRows);
```

::: tip Usage Notes
- `batchSize` must be greater than `0` (otherwise an `IllegalArgumentException` is thrown).
- `doReadBatch` returns the total number of rows consumed (`long`).
- If the final batch has fewer than `batchSize` rows, the framework automatically invokes a final callback when parsing finishes.
- Fully supports `.password(...)` encrypted files, `.progressListener(...)` progress callbacks, `.converter(...)` custom converters, and automatic `@ExcelImage` / `@NestedProperty` converter registration.
:::

## 2. Single-Pass Multi-Sheet Import (`FastExcelPlus.readSheets`)

When an Excel workbook contains multiple sheets with different schemas (such as "Users" + "Products" + "Master-Detail Orders"), `FastExcelPlus.readSheets(...)` opens the workbook once, parses each registered sheet in order, and delivers its `ImportResult<T>` to the corresponding callback.

Reference example: `ProgrammaticImportController#multiSheetImport`:

```java
FastExcelPlus.FastExcelMultiImportBuilder builder =
        FastExcelPlus.readSheets(file.getInputStream()) // Also supports File / String path / byte[]
                .ignoreEmptyRow(true);                  // Optional: skip empty rows (default: true)

if (password != null && !password.isEmpty()) {
    builder.password(password);                         // Optional: shared workbook password
}

builder
    // Approach 1: Read by 0-based sheet index
    .sheet(0, UserDTO.class, r -> {
        log.info("Users sheet: {} valid, {} failed", r.getSuccessCount(), r.getErrorCount());
        saveUsers(r.getData());
    })
    // Approach 2: Read by sheet name
    .sheet("Product List", ProductDTO.class, r -> {
        log.info("Products sheet: {} valid, {} failed", r.getSuccessCount(), r.getErrorCount());
        saveProducts(r.getData());
    })
    // Approach 3: Pass an independent ImportConfig (custom header rows, listener, progress, converters)
    .sheet(
        new ImportConfig<OrderWithItemsDTO>()
            .setSheetName("Master-Detail")
            .setDataClass(OrderWithItemsDTO.class)
            .setHeadRowNumber(2)
            .setProgressListener(subProgressListener),
        r -> orderService.importComplex(r.getData())
    )
    .doRead();
```

## 3. Multi-Sheet Import Highlights

- **On-Demand Image Byte Caching**: If any sheet's entity class uses `@ExcelImage` with `AUTO` / `DRAWING` mode, the engine reads the raw bytes once and reuses them across all sheets, avoiding stream-exhaustion errors.
- **Full Feature Compatibility**: Each sheet independently supports `@FlattenList` aggregation, `@NestedProperty` nesting, `@ExcelImage` extraction, JSR-380 / cross-field validation, and its own progress listener and converters.
- **Safe Resource Cleanup**: The underlying `ExcelReader` is always closed via `try / finally { excelReader.finish(); }` to prevent file handle leaks.
- **In-Memory Round-Trip Regression Testing**: Combine `FastExcelPlus.export()` with `readSheets(byte[])` / `doReadBatch(...)` to verify encrypted multi-sheet export-to-import and batch consumption purely in memory without temp files. See [In-Memory Round-Trip Testing Guide](/en/practice/roundtrip-testing) (corresponds to `ProgrammaticImportController#roundTripDemo`).

---

## 4. API Reference

### Streaming Batch Import API (`doReadBatch` / `ExcelImportEngine`)

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `FastExcelImportBuilder.doReadBatch(int batchSize, Consumer<List<T>> batchConsumer)` | Streams data in batches of `batchSize` rows and returns the total rows consumed | `(int, Consumer<List<T>>) -> long` | — |
| `ExcelImportEngine.importBatch(InputStream is, ImportConfig<T> config, int batchSize, Consumer<List<T>> batchConsumer)` | Executes streaming batch import from an `InputStream` and returns total rows consumed | `(InputStream, ImportConfig<T>, int, Consumer<List<T>>) -> long` | — |
| `ExcelImportEngine.importBatchFromFile(File file, ImportConfig<T> config, int batchSize, Consumer<List<T>> batchConsumer)` | Executes streaming batch import from a local `File` (closes stream automatically) | `(File, ImportConfig<T>, int, Consumer<List<T>>) -> long` (`throws IOException`) | — |
| `ExcelImportEngine.importBatchFromBytes(byte[] bytes, ImportConfig<T> config, int batchSize, Consumer<List<T>> batchConsumer)` | Executes streaming batch import from a byte array | `(byte[], ImportConfig<T>, int, Consumer<List<T>>) -> long` | — |

### `FastExcelPlus.readSheets(...)` Entry Points & `FastExcelMultiImportBuilder`

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `FastExcelPlus.readSheets(InputStream inputStream)` | Creates a multi-sheet import builder from an `InputStream` | `(InputStream) -> FastExcelMultiImportBuilder` | — |
| `FastExcelPlus.readSheets(File file)` | Creates a multi-sheet import builder from a local `File` | `(File) -> FastExcelMultiImportBuilder` | — |
| `FastExcelPlus.readSheets(String filePath)` | Creates a multi-sheet import builder from a local file path | `(String) -> FastExcelMultiImportBuilder` | — |
| `FastExcelPlus.readSheets(byte[] bytes)` | Creates a multi-sheet import builder from a byte array | `(byte[]) -> FastExcelMultiImportBuilder` | — |
| `password(String password)` | Sets the shared workbook decryption password | `(String) -> FastExcelMultiImportBuilder` | `null` |
| `ignoreEmptyRow(boolean ignoreEmptyRow)` | Whether to skip empty rows across all sheets | `(boolean) -> FastExcelMultiImportBuilder` | `true` |
| `sheet(int sheetNo, Class<T> dataClass, Consumer<ImportResult<T>> consumer)` | Registers a sheet read task and result callback by 0-based sheet index | `(int, Class<T>, Consumer<ImportResult<T>>) -> FastExcelMultiImportBuilder` | — |
| `sheet(String sheetName, Class<T> dataClass, Consumer<ImportResult<T>> consumer)` | Registers a sheet read task and result callback by sheet name | `(String, Class<T>, Consumer<ImportResult<T>>) -> FastExcelMultiImportBuilder` | — |
| `sheet(ImportConfig<T> sheetConfig, Consumer<ImportResult<T>> consumer)` | Registers a sheet read task and result callback with an independent `ImportConfig<T>` | `(ImportConfig<T>, Consumer<ImportResult<T>>) -> FastExcelMultiImportBuilder` | — |
| `engine(ExcelImportEngine engine)` | Explicitly overrides the `ExcelImportEngine` instance for this import | `(ExcelImportEngine) -> FastExcelMultiImportBuilder` | `FastExcelPlus.getDefaultImportEngine()` |
| `doRead()` | Terminal operation: opens the workbook and parses all registered sheets in order | `() -> void` | — |
