---
title: 导出进度回调
outline: [2, 3]
---

# 📊 导出进度回调

在大数据量导出场景下，可通过 `@ExportProgress` 注解配合 `ExportProgressListener` 实时监听导出开始、行进度、完成与异常事件，便于日志记录、状态更新或向前端推送实时进度。

## 第一步：实现 `ExportProgressListener`

将自定义监听器注册为 Spring Bean，即可注入业务服务（如 SSE 推送服务、Redis 等）：

```java
@Component
@Slf4j
public class MyProgressListener implements ExportProgressListener {

    @Override
    public void onStart(int totalRows, String sheetName) {
        log.info("开始导出 Sheet [{}]，总行数: {}", sheetName, totalRows);
    }

    @Override
    public void onProgress(int currentRow, int totalRows, double percentage, String sheetName) {
        log.info("Sheet [{}] 导出进度: {}/{} ({}%)",
            sheetName, currentRow, totalRows, String.format("%.2f", percentage));
    }

    @Override
    public void onComplete(int totalRows, String sheetName) {
        log.info("Sheet [{}] 导出完成，共 {} 行", sheetName, totalRows);
    }

    @Override
    public void onError(Exception exception, String sheetName) {
        log.error("Sheet [{}] 导出失败: {}", sheetName, exception.getMessage(), exception);
    }
}
```

## 第二步：在导出接口上标注 `@ExportProgress`

```java
@GetMapping("/with-progress")
@ExportExcel(
    name = "用户列表-带进度",
    sheets = @Sheet(sheetName = "用户信息")
)
@ExportProgress(
    listener = SseProgressListener.class,
    interval = 100 // 每 100 行触发一次 onProgress
)
public List<SensitiveUserDTO> exportWithProgress(
    @RequestParam(defaultValue = "5000") int count,
    @RequestParam(required = false) String sessionId
) {
    return testDataService.generateSensitiveUsers(count);
}
```

对于数万行级的大数据量导出，可以适当调大 `interval`（如 `500`）以减少回调频率：

```java
@GetMapping("/large-data")
@ExportExcel(
    name = "大数据导出测试",
    sheets = @Sheet(sheetName = "数据")
)
@ExportProgress(
    listener = SseProgressListener.class,
    interval = 500
)
public List<SensitiveUserDTO> largeDataExport(
    @RequestParam(defaultValue = "20000") int count,
    @RequestParam(required = false) String sessionId
) {
    return testDataService.generateSensitiveUsers(count);
}
```

## 结合 SSE 推送实时进度

在 Web 场景中，可在 `ExportProgressListener` 中通过 `RequestContextHolder` 获取当前请求的 `sessionId`，再经由 `SseEmitter` 将进度实时推送给前端（参考 `SseProgressListener`）：

```java
@Component
public class SseProgressListener implements ExportProgressListener {

    @Autowired
    private ProgressService progressService;

    @Override
    public void onProgress(int currentRow, int totalRows, double percentage, String sheetName) {
        String sessionId = getSessionId();
        if (sessionId != null) {
            progressService.sendProgress(sessionId,
                ProgressService.ProgressMessage.progress(currentRow, totalRows, percentage, sheetName));
        }
    }

    // onStart / onComplete / onError 同理推送对应事件
}
```

::: tip 完整前后端实战
如需查看完整的 SSE 订阅端、异步任务解耦与前端进度条代码，请参考最佳实践 [异步任务与 SSE 进度推送](/practice/async-sse-progress)。
:::

## `@ExportProgress` 注解参数

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `listener` | 进度监听器实现类（必须实现 `ExportProgressListener` 接口，建议注册为 Spring Bean） | `Class<? extends ExportProgressListener>` | 必填 |
| `interval` | 进度更新间隔（行数）。`1` 表示每行触发，`0` 表示仅在开始与结束时触发 | `int` | `100` |
| `enabled` | 是否启用进度回调 | `boolean` | `true` |

## `ExportProgressListener` 回调方法

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `onStart(int totalRows, String sheetName)` | 导出开始时触发，`totalRows` 为数据总行数（不含表头） | `void` | — |
| `onProgress(int currentRow, int totalRows, double percentage, String sheetName)` | 按 `interval` 间隔触发进度更新，`percentage` 范围为 `0`–`100` | `void` | — |
| `onComplete(int totalRows, String sheetName)` | 导出正常完成时触发 | `void` | — |
| `onError(Exception exception, String sheetName)` | 导出过程中抛出异常时触发 | `void` | — |
