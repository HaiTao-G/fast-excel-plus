---
title: 大文件分批流式与多 Sheet 导入
outline: [2, 3]
---

# 🌊 大文件分批流式与多 Sheet 导入

面对数十万行大文件或包含多个业务表的复杂工作簿，直接使用全量 `List<T>` 读取可能导致内存飙升或多次重复解析。编程式导入专门提供了**分批流式消费**与**多 Sheet 一次解析**两大高阶能力。

## 1. 大文件分批流式导入（`doReadBatch`）

每解析满 `batchSize` 条记录立即回调一次 `Consumer<List<T>>` 并释放当前批次缓存，整个过程内存占用恒定为 `O(batchSize)`，非常适合大批量落库或发送消息队列：

```java
long totalRows = FastExcelPlus.read("/data/million_orders.xlsx", OrderDTO.class)
    .sheetNo(0)
    .password("secret2026") // 可选：支持加密大文件
    .progressListener(progressListener, 500)
    .doReadBatch(500, batch -> {
        // 每 500 条执行一次批量入库，处理完立即回收内存
        orderMapper.insertBatch(batch);
    });

log.info("大文件流式导入完成，共处理 {} 条记录", totalRows);
```

::: tip 适用场景说明
- `doReadBatch` 返回总计消费的数据行数（`long`）。
- 最后一批不足 `batchSize` 条时，框架会在解析结束时自动触发最后一次回调。
- 如需配合自定义转换器或 `@NestedProperty`，同样可直接链式调用 `.converter(...)`。
:::

## 2. 多 Sheet 一次解析导入（`FastExcelPlus.readSheets`）

当一个 Excel 工作簿中包含多张不同结构的 Sheet（如「用户列表」+「订单明细」+「商品主子表」）时，使用 `FastExcelPlus.readSheets(...)` 仅需打开一次工作簿即可按顺序解析多个 Sheet：

```java
List<UserDTO> allUsers = new ArrayList<>();
List<OrderDTO> allOrders = new ArrayList<>();

FastExcelPlus.readSheets(inputStream) // 也支持 File / String 路径 / byte[]
    .password("multi123")             // 可选：工作簿统一密码
    .ignoreEmptyRow(true)             // 可选：是否忽略空行（默认 true）
    // 按 Sheet 序号读取（从 0 开始）
    .sheet(0, UserDTO.class, result -> {
        allUsers.addAll(result.getData());
        if (result.hasErrors()) {
            log.warn("用户 Sheet 存在 {} 行校验错误", result.getErrorCount());
        }
    })
    // 按 Sheet 名称读取
    .sheet("订单明细", OrderDTO.class, result -> {
        allOrders.addAll(result.getData());
    })
    // 高级场景：传入独立 ImportConfig（自定义表头行、监听器、进度回调、转换器）
    .sheet(
        new ImportConfig<OrderWithItemsDTO>()
            .setSheetName("主子表")
            .setDataClass(OrderWithItemsDTO.class)
            .setHeadRowNumber(2)
            .setProgressListener(subProgressListener),
        result -> orderService.importComplex(result.getData())
    )
    .doRead();
```

## 3. 多 Sheet 导入特性说明

- **按需缓存图片字节**：如果任意 Sheet 实体类标注了 `@ExcelImage` 且采用 `AUTO` / `DRAWING` 模式，引擎会自动仅读取一次字节数组并复用于所有 Sheet，避免流重复消费报错。
- **全面兼容增强特性**：每个 Sheet 均独立支持 `@FlattenList` 聚合、`@NestedProperty` 嵌套、`@ExcelImage` 图片提取、JSR-380 / 跨字段校验及各自的进度监听。
- **资源安全释放**：底层 `ExcelReader` 由 `try / finally { excelReader.finish(); }` 保障关闭，防止文件句柄泄漏。
