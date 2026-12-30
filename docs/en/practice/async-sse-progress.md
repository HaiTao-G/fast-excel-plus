---
title: Async Tasks & Real-Time SSE Progress
outline: [2, 3]
---

# Async Tasks & Real-Time SSE Progress

When importing or exporting tens of thousands of rows, synchronous waiting can trigger HTTP timeouts and degrade the user experience. `fast-excel-plus` provides `@ExportProgress` and `@ImportProgress` callback annotations that pair seamlessly with Spring MVC `SseEmitter` and `@Async` thread pools to build real-time progress bars and asynchronous import task queues.

This guide is based on `ProgressController`, `ProgressService`, `SseProgressListener`, `SseImportProgressListener`, `AsyncImportController`, and `AsyncImportService` from the sample project.

## Approach 1: Real-Time Progress Bar (`@ExportProgress` / `@ImportProgress` + SSE)

### 1. SSE Connection Management Service (`ProgressService`)

Manage persistent connections by `sessionId` using `ConcurrentHashMap<String, SseEmitter>`, configuring an appropriate timeout and removing emitters automatically on completion, timeout, or error:

```java
@Service
public class ProgressService {

    private final Map<String, SseEmitter> emitters = new ConcurrentHashMap<>();

    public SseEmitter createEmitter(String sessionId) {
        SseEmitter emitter = new SseEmitter(600000L); // 10-minute timeout
        emitter.onCompletion(() -> emitters.remove(sessionId));
        emitter.onTimeout(() -> emitters.remove(sessionId));
        emitter.onError(ex -> emitters.remove(sessionId));
        emitters.put(sessionId, emitter);
        return emitter;
    }

    public void sendProgress(String sessionId, ProgressMessage message) {
        SseEmitter emitter = emitters.get(sessionId);
        if (emitter != null) {
            try {
                emitter.send(SseEmitter.event().name("progress").data(message));
            } catch (IOException e) {
                emitters.remove(sessionId);
            }
        }
    }

    public void closeEmitter(String sessionId) {
        SseEmitter emitter = emitters.remove(sessionId);
        if (emitter != null) {
            emitter.complete();
        }
    }
}
```

Expose the SSE subscription endpoint (`ProgressController`):

```java
@RestController
@RequestMapping("/api/progress")
public class ProgressController {

    @Autowired
    private ProgressService progressService;

    @GetMapping("/subscribe/{sessionId}")
    public SseEmitter subscribe(@PathVariable String sessionId) {
        return progressService.createEmitter(sessionId);
    }
}
```

### 2. Implementing Progress Listeners & Passing `sessionId`

In `SseProgressListener` (implementing `ExportProgressListener`) and `SseImportProgressListener` (implementing `ImportProgressListener`), retrieve the `sessionId` request parameter via `RequestContextHolder` and push `onStart`, `onProgress`, `onComplete`, and `onError` events to the corresponding SSE connection:

```java
@Component
public class SseProgressListener implements ExportProgressListener {

    @Autowired
    private ProgressService progressService;

    @Override
    public void onStart(int totalRows, String sheetName) {
        String sessionId = getSessionId();
        if (sessionId != null) {
            progressService.sendProgress(sessionId, ProgressService.ProgressMessage.start(totalRows, sheetName));
        }
    }

    @Override
    public void onProgress(int currentRow, int totalRows, double percentage, String sheetName) {
        String sessionId = getSessionId();
        if (sessionId != null) {
            progressService.sendProgress(sessionId,
                ProgressService.ProgressMessage.progress(currentRow, totalRows, percentage, sheetName));
        }
    }

    @Override
    public void onComplete(int totalRows, String sheetName) {
        String sessionId = getSessionId();
        if (sessionId != null) {
            progressService.sendProgress(sessionId, ProgressService.ProgressMessage.complete(totalRows, sheetName));
            // Delay closing so the client can process the complete event before EventSource triggers onerror
            new Thread(() -> {
                try {
                    Thread.sleep(5000);
                    progressService.closeEmitter(sessionId);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }).start();
        }
    }

    @Override
    public void onError(Exception exception, String sheetName) {
        String sessionId = getSessionId();
        if (sessionId != null) {
            progressService.sendProgress(sessionId,
                ProgressService.ProgressMessage.error(sheetName, exception.getMessage()));
            progressService.closeEmitter(sessionId);
        }
    }

    private String getSessionId() {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        return attrs != null ? attrs.getRequest().getParameter("sessionId") : null;
    }
}
```

::: warning Pitfall: Closing `SseEmitter` Too Early
If the server calls `emitter.complete()` **immediately** after sending the `complete` message, the browser's `EventSource` may fire `onerror` upon disconnect and automatically attempt to reconnect. Prefer **delaying closure by a few seconds (e.g., 5 seconds)** as shown above, and have the frontend call `eventSource.close()` immediately upon receiving the `type === "complete"` event.
:::

### 3. Enabling Progress Callbacks on Controllers

```java
// Export with real-time progress (client subscribes to /api/progress/subscribe/{sessionId} first, then requests export with sessionId)
@GetMapping("/api/export/advanced/with-progress")
@ExportExcel(name = "Users-With-Progress", sheets = @Sheet(sheetName = "User Info"))
@ExportProgress(listener = SseProgressListener.class, interval = 100)
public List<SensitiveUserDTO> exportWithProgress(@RequestParam(defaultValue = "5000") int count,
                                                 @RequestParam(required = false) String sessionId) {
    return testDataService.generateSensitiveUsers(count);
}

// Import with real-time progress
@PostMapping("/api/import/with-progress")
@ImportProgress(listener = SseImportProgressListener.class, interval = 100)
public ResponseEntity<?> importWithProgress(@ImportExcel List<UserDTO> users,
                                            @RequestParam(required = false) String sessionId) {
    return ResponseEntity.ok(Map.of("success", true, "count", users.size()));
}
```

## Approach 2: `@Async` Background Import Task Queue

For very large files or time-consuming persistence logic, use `AsyncImportService` + `AsyncImportController` to build a submit-and-return background task queue:

### Key Design Points

1. **Read File Bytes on Upload**: Call `file.getBytes()` synchronously inside `submitTask` so the async worker does not fail after Tomcat cleans up temporary `MultipartFile` storage when the HTTP request finishes.
2. **Task State Machine**: `PENDING` -> `PROCESSING` -> `COMPLETED` / `FAILED` / `CANCELLED`.
3. **Dual Push + Polling Channels**: Push updates via `progressService.sendProgress(taskId, ...)` roughly every 1% during processing, while also exposing `GET /api/async-import/task/{taskId}` for status polling after disconnects.
4. **Memory & Expiration Cleanup**: Call `task.clearFileBytes()` immediately upon task completion (success or failure) to release raw file bytes, and use `@Scheduled(fixedRate = 300000)` to clean up historical tasks finished more than 1 hour ago.

```java
@Service
public class AsyncImportService {

    @Autowired
    private ProgressService progressService;

    private final Map<String, ImportTask> tasks = new ConcurrentHashMap<>();

    public String submitTask(MultipartFile file, Class<?> clazz, boolean skipErrors) throws Exception {
        String taskId = UUID.randomUUID().toString();
        ImportTask task = new ImportTask();
        task.setTaskId(taskId);
        task.setFileName(file.getOriginalFilename());
        task.setFileBytes(file.getBytes()); // Read into memory upfront before temp file cleanup
        task.setClazz(clazz);
        task.setSkipErrors(skipErrors);
        task.setStatus(TaskStatus.PENDING);
        task.setCreatedAt(LocalDateTime.now());
        tasks.put(taskId, task);

        processTaskAsync(taskId);
        return taskId;
    }

    @Async
    public void processTaskAsync(String taskId) {
        // 1. Set status to PROCESSING and push start event
        // 2. Parse & validate using EasyExcel.read / FastExcelPlus.read, pushing progress events
        // 3. Mark COMPLETED or FAILED based on skipErrors, then call task.clearFileBytes() to free memory
        // 4. Push complete / error event
    }
}
```

::: tip Spring `@Async` Proxy Reminder
In production code, calling `this.processTaskAsync(taskId)` within the same class bypasses the Spring AOP proxy and executes synchronously. Extract the `@Async` method into a separate worker bean, or submit the task via an injected `TaskExecutor` / self-proxy.
:::

## Annotation & Endpoint API Reference

### `@ExportProgress` / `@ImportProgress` Attributes

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `listener` | Progress listener class (implements `ExportProgressListener` or `ImportProgressListener`) | `Class<?>` | Required |
| `interval` | Progress update interval in rows (`1` fires on every row; `0` fires only on start and completion) | `int` | `100` |
| `enabled` | Whether progress callbacks are enabled | `boolean` | `true` |

### Async Task & SSE Endpoint Summary

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `GET /api/progress/subscribe/{sessionId}` | Establishes a persistent SSE connection for export/import progress | `SseEmitter` | — |
| `POST /api/async-import/submit` | Submits an async import task and immediately returns `taskId` (supports `skipErrors`) | `MultipartFile` / `boolean` | `skipErrors = false` |
| `GET /api/async-import/task/{taskId}` | Queries task status, progress percentage, valid/error counts, and sample preview data | `String` | — |
| `GET /api/async-import/tasks` | Lists all async import tasks | — | — |
| `GET /api/async-import/subscribe/{taskId}` | Subscribes to real-time SSE progress for a specific async task | `SseEmitter` | — |
| `POST /api/async-import/task/{taskId}/cancel` | Cancels a task that has not started yet (`PENDING`) | `String` | — |
| `DELETE /api/async-import/task/{taskId}` | Deletes a specific task record | `String` | — |
| `DELETE /api/async-import/tasks/completed` | Clears all terminal tasks (`COMPLETED` / `FAILED` / `CANCELLED`) in one call | — | — |
