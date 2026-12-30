---
title: Export Progress Callback
outline: [2, 3]
---

# 📊 Export Progress Callback

For large-dataset exports, you can pair `@ExportProgress` with `ExportProgressListener` to monitor export start, row progress, completion, and error events in real time—ideal for logging, status updates, or pushing live progress to the frontend.

## Step 1: Implement `ExportProgressListener`

Register your custom listener as a Spring Bean so you can inject business services (such as an SSE push service or Redis):

```java
@Component
@Slf4j
public class MyProgressListener implements ExportProgressListener {

    @Override
    public void onStart(int totalRows, String sheetName) {
        log.info("Starting export of Sheet [{}], total rows: {}", sheetName, totalRows);
    }

    @Override
    public void onProgress(int currentRow, int totalRows, double percentage, String sheetName) {
        log.info("Sheet [{}] export progress: {}/{} ({}%)",
            sheetName, currentRow, totalRows, String.format("%.2f", percentage));
    }

    @Override
    public void onComplete(int totalRows, String sheetName) {
        log.info("Sheet [{}] export completed, {} rows total", sheetName, totalRows);
    }

    @Override
    public void onError(Exception exception, String sheetName) {
        log.error("Sheet [{}] export failed: {}", sheetName, exception.getMessage(), exception);
    }
}
```

## Step 2: Annotate the Export Endpoint with `@ExportProgress`

```java
@GetMapping("/with-progress")
@ExportExcel(
    name = "UserList-WithProgress",
    sheets = @Sheet(sheetName = "User Info")
)
@ExportProgress(
    listener = SseProgressListener.class,
    interval = 100 // Trigger onProgress every 100 rows
)
public List<SensitiveUserDTO> exportWithProgress(
    @RequestParam(defaultValue = "5000") int count,
    @RequestParam(required = false) String sessionId
) {
    return testDataService.generateSensitiveUsers(count);
}
```

For large exports with tens of thousands of rows, increase `interval` (e.g., `500`) to reduce callback frequency:

```java
@GetMapping("/large-data")
@ExportExcel(
    name = "LargeDataExportTest",
    sheets = @Sheet(sheetName = "Data")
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

## Pushing Real-Time Progress with SSE

In web applications, you can obtain the current request's `sessionId` via `RequestContextHolder` inside `ExportProgressListener`, then push progress updates to the frontend over `SseEmitter` (see `SseProgressListener`):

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

    // Push corresponding events in onStart / onComplete / onError as well
}
```

::: tip Complete Full-Stack Guide
For a complete SSE subscription endpoint, async task decoupling, and frontend progress bar implementation, see the best practice guide [Async Tasks & SSE Progress Push](/en/practice/async-sse-progress).
:::

## `@ExportProgress` Annotation Parameters

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `listener` | Progress listener implementation class (must implement `ExportProgressListener`; recommended to register as a Spring Bean) | `Class<? extends ExportProgressListener>` | Required |
| `interval` | Progress callback interval (in rows). `1` triggers on every row; `0` triggers only on start and completion | `int` | `100` |
| `enabled` | Whether progress callbacks are enabled | `boolean` | `true` |

## `ExportProgressListener` Callback Methods

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `onStart(int totalRows, String sheetName)` | Triggered when export starts; `totalRows` is the total number of data rows (excluding headers) | `void` | — |
| `onProgress(int currentRow, int totalRows, double percentage, String sheetName)` | Triggered at every `interval` rows; `percentage` ranges from `0` to `100` | `void` | — |
| `onComplete(int totalRows, String sheetName)` | Triggered when export completes normally | `void` | — |
| `onError(Exception exception, String sheetName)` | Triggered when an exception is thrown during export | `void` | — |
