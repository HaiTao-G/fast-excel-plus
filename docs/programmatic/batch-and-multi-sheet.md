---
title: 大文件分批流式与多 Sheet 导入
outline: [2, 3]
---

# 🌊 大文件分批流式与多 Sheet 导入

面对数十万行大文件或包含多个业务表的复杂工作簿，直接使用全量 `List<T>` 读取可能导致内存飙升或多次重复解析。编程式导入专门提供了**分批流式消费（`doReadBatch`）**与**多 Sheet 一次解析（`FastExcelPlus.readSheets`）**两大高阶能力。

## 1. 大文件分批流式导入（`doReadBatch`）

每解析满 `batchSize` 条记录立即回调一次 `Consumer<List<T>>` 并释放当前批次缓存，整个过程内存占用恒定为 `O(batchSize)`，非常适合大批量落库或发送消息队列。

参考示例工程 `ProgrammaticImportController#batchImport`：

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
    // 每 500 条执行一次批量入库，处理完立即回收内存
    userMapper.insertBatch(batch);
    log.info("[BatchImport] 处理第 {} 批，共 {} 条", idx, batch.size());
});

log.info("大文件流式导入完成，共 {} 批，总计 {} 条记录", batchCount.get(), totalRows);
```

::: tip 适用场景说明
- `batchSize` 必须大于 `0`（否则抛出 `IllegalArgumentException`）。
- `doReadBatch` 返回总计消费的数据行数（`long`）。
- 最后一批不足 `batchSize` 条时，框架会在解析结束时自动触发最后一次回调。
- 支持 `.password(...)` 加密文件、`.progressListener(...)` 进度回调、`.converter(...)` 自定义转换器以及 `@ExcelImage` / `@NestedProperty` 转换器自动注册。
:::

## 2. 多 Sheet 一次解析导入（`FastExcelPlus.readSheets`）

当一个 Excel 工作簿中包含多张不同结构的 Sheet（如「用户列表」+「产品列表」+「订单主子表」）时，使用 `FastExcelPlus.readSheets(...)` 仅需打开一次工作簿即可按添加顺序逐个解析并回调各 Sheet 的 `ImportResult<T>`。

参考示例工程 `ProgrammaticImportController#multiSheetImport`：

```java
FastExcelPlus.FastExcelMultiImportBuilder builder =
        FastExcelPlus.readSheets(file.getInputStream()) // 也支持 File / String 路径 / byte[]
                .ignoreEmptyRow(true);                  // 可选：是否忽略空行（默认 true）

if (password != null && !password.isEmpty()) {
    builder.password(password);                         // 可选：工作簿统一密码
}

builder
    // 方式一：按 Sheet 序号读取（从 0 开始）
    .sheet(0, UserDTO.class, r -> {
        log.info("用户 Sheet：成功 {} 条，失败 {} 行", r.getSuccessCount(), r.getErrorCount());
        saveUsers(r.getData());
    })
    // 方式二：按 Sheet 名称读取
    .sheet("产品列表", ProductDTO.class, r -> {
        log.info("产品 Sheet：成功 {} 条，失败 {} 行", r.getSuccessCount(), r.getErrorCount());
        saveProducts(r.getData());
    })
    // 方式三：传入独立 ImportConfig（自定义表头行、监听器、进度回调、转换器）
    .sheet(
        new ImportConfig<OrderWithItemsDTO>()
            .setSheetName("主子表")
            .setDataClass(OrderWithItemsDTO.class)
            .setHeadRowNumber(2)
            .setProgressListener(subProgressListener),
        r -> orderService.importComplex(r.getData())
    )
    .doRead();
```

## 3. 多 Sheet 导入特性说明

- **按需缓存图片字节**：如果任意 Sheet 实体类标注了 `@ExcelImage` 且采用 `AUTO` / `DRAWING` 模式，引擎会自动仅读取一次字节数组并复用于所有 Sheet，避免流重复消费报错。
- **全面兼容增强特性**：每个 Sheet 均独立支持 `@FlattenList` 聚合、`@NestedProperty` 嵌套、`@ExcelImage` 图片提取、JSR-380 / 跨字段校验及各自的进度监听与转换器。
- **资源安全释放**：底层 `ExcelReader` 由 `try / finally { excelReader.finish(); }` 保障关闭，防止文件句柄泄漏。
- **内存闭环回归测试**：结合 `FastExcelPlus.export()` 与 `readSheets(byte[])` / `doReadBatch(...)`，无需落地临时文件即可在内存中验证加密多 Sheet 导出→导入与分批消费逻辑，详见 [内存闭环自检与集成测试](/practice/roundtrip-testing)（对应示例工程 `ProgrammaticImportController#roundTripDemo`）。

---

## 4. API 参考

### 分批流式导入 API（`doReadBatch` / `ExcelImportEngine`）

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `FastExcelImportBuilder.doReadBatch(int batchSize, Consumer<List<T>> batchConsumer)` | 按每批 `batchSize` 条流式消费数据，返回总消费行数 | `(int, Consumer<List<T>>) -> long` | — |
| `ExcelImportEngine.importBatch(InputStream is, ImportConfig<T> config, int batchSize, Consumer<List<T>> batchConsumer)` | 从输入流执行分批流式导入，返回总消费行数 | `(InputStream, ImportConfig<T>, int, Consumer<List<T>>) -> long` | — |
| `ExcelImportEngine.importBatchFromFile(File file, ImportConfig<T> config, int batchSize, Consumer<List<T>> batchConsumer)` | 从本地 `File` 执行分批流式导入（自动关闭流） | `(File, ImportConfig<T>, int, Consumer<List<T>>) -> long`（`throws IOException`） | — |
| `ExcelImportEngine.importBatchFromBytes(byte[] bytes, ImportConfig<T> config, int batchSize, Consumer<List<T>> batchConsumer)` | 从字节数组执行分批流式导入 | `(byte[], ImportConfig<T>, int, Consumer<List<T>>) -> long` | — |

### `FastExcelPlus.readSheets(...)` 入口与 `FastExcelMultiImportBuilder`

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `FastExcelPlus.readSheets(InputStream inputStream)` | 从输入流创建多 Sheet 导入构建器 | `(InputStream) -> FastExcelMultiImportBuilder` | — |
| `FastExcelPlus.readSheets(File file)` | 从本地 `File` 创建多 Sheet 导入构建器 | `(File) -> FastExcelMultiImportBuilder` | — |
| `FastExcelPlus.readSheets(String filePath)` | 从本地文件路径创建多 Sheet 导入构建器 | `(String) -> FastExcelMultiImportBuilder` | — |
| `FastExcelPlus.readSheets(byte[] bytes)` | 从字节数组创建多 Sheet 导入构建器 | `(byte[]) -> FastExcelMultiImportBuilder` | — |
| `password(String password)` | 设置工作簿统一解密密码 | `(String) -> FastExcelMultiImportBuilder` | `null` |
| `ignoreEmptyRow(boolean ignoreEmptyRow)` | 设置所有 Sheet 是否忽略空行 | `(boolean) -> FastExcelMultiImportBuilder` | `true` |
| `sheet(int sheetNo, Class<T> dataClass, Consumer<ImportResult<T>> consumer)` | 按 Sheet 序号注册读取任务与结果回调 | `(int, Class<T>, Consumer<ImportResult<T>>) -> FastExcelMultiImportBuilder` | — |
| `sheet(String sheetName, Class<T> dataClass, Consumer<ImportResult<T>> consumer)` | 按 Sheet 名称注册读取任务与结果回调 | `(String, Class<T>, Consumer<ImportResult<T>>) -> FastExcelMultiImportBuilder` | — |
| `sheet(ImportConfig<T> sheetConfig, Consumer<ImportResult<T>> consumer)` | 使用独立 `ImportConfig<T>` 注册读取任务与结果回调 | `(ImportConfig<T>, Consumer<ImportResult<T>>) -> FastExcelMultiImportBuilder` | — |
| `engine(ExcelImportEngine engine)` | 显式覆盖本次导入使用的 `ExcelImportEngine` 实例 | `(ExcelImportEngine) -> FastExcelMultiImportBuilder` | `FastExcelPlus.getDefaultImportEngine()` |
| `doRead()` | 终端方法：打开工作簿并按注册顺序依次解析所有 Sheet | `() -> void` | — |
