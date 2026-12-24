---
title: 异步任务与 SSE 实时进度
outline: [2, 3]
---

# 异步任务与 SSE 实时进度

处理万级以上数据导入导出时，同步等待容易导致 HTTP 超时且用户体验差。`fast-excel-plus` 提供 `@ExportProgress` / `@ImportProgress` 进度回调注解，配合 Spring MVC `SseEmitter` 与 `@Async` 线程池，可快速构建实时进度条与异步导入任务队列。

本指南基于示例工程中的 `ProgressController`、`ProgressService`、`SseProgressListener`、`SseImportProgressListener`、`AsyncImportController` 与 `AsyncImportService`。

## 方案一：实时进度条（`@ExportProgress` / `@ImportProgress` + SSE）

### 1. SSE 连接管理服务（`ProgressService`）

使用 `ConcurrentHashMap<String, SseEmitter>` 按 `sessionId` 管理长连接，设置合理超时时间并在完成、超时、异常时自动移除连接：

```java
@Service
public class ProgressService {

    private final Map<String, SseEmitter> emitters = new ConcurrentHashMap<>();

    public SseEmitter createEmitter(String sessionId) {
        SseEmitter emitter = new SseEmitter(600000L); // 10 分钟超时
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

暴露 SSE 订阅端点（`ProgressController`）：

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

### 2. 实现进度监听器并透传 `sessionId`

在 `SseProgressListener`（实现 `ExportProgressListener`）与 `SseImportProgressListener`（实现 `ImportProgressListener`）中，通过 `RequestContextHolder` 读取当前请求参数 `sessionId`，并将 `onStart`、`onProgress`、`onComplete`、`onError` 推送给对应 SSE 连接：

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
            // 延迟关闭连接，避免前端尚未处理完 complete 事件即触发 EventSource.onerror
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

::: warning 延迟关闭 `SseEmitter` 避坑指南
如果服务端在发送 `complete` 消息后**立刻**调用 `emitter.complete()`，浏览器 `EventSource` 可能在连接断开时触发 `onerror` 并自动发起重连。推荐像上面这样**延迟数秒（如 5 秒）关闭**，同时前端在收到 `type === "complete"` 事件后主动调用 `eventSource.close()`。
:::

### 3. 在 Controller 上启用进度回调

```java
// 导出带实时进度（前端先建立 /api/progress/subscribe/{sessionId}，再携带 sessionId 请求导出）
@GetMapping("/api/export/advanced/with-progress")
@ExportExcel(name = "用户列表-带进度", sheets = @Sheet(sheetName = "用户信息"))
@ExportProgress(listener = SseProgressListener.class, interval = 100)
public List<SensitiveUserDTO> exportWithProgress(@RequestParam(defaultValue = "5000") int count,
                                                 @RequestParam(required = false) String sessionId) {
    return testDataService.generateSensitiveUsers(count);
}

// 导入带实时进度
@PostMapping("/api/import/with-progress")
@ImportProgress(listener = SseImportProgressListener.class, interval = 100)
public ResponseEntity<?> importWithProgress(@ImportExcel List<UserDTO> users,
                                            @RequestParam(required = false) String sessionId) {
    return ResponseEntity.ok(Map.of("success", true, "count", users.size()));
}
```

## 方案二：`@Async` 后台异步导入任务队列

对于超大文件或耗时入库逻辑，建议使用 `AsyncImportService` + `AsyncImportController` 实现提交即返回的后台任务队列：

### 核心设计要点

1. **上传即读取字节**：在 `submitTask` 同步阶段调用 `file.getBytes()`，防止 HTTP 请求结束后 Tomcat 清理 `MultipartFile` 临时文件导致异步线程读取失败。
2. **任务状态机**：`PENDING` -> `PROCESSING` -> `COMPLETED` / `FAILED` / `CANCELLED`。
3. **实时推送 + 轮询双通道**：处理过程中按约每 1% 进度调用 `progressService.sendProgress(taskId, ...)`，同时提供 `GET /api/async-import/task/{taskId}` 供断线重连后查询状态。
4. **内存与过期清理**：任务结束（成功或失败）后立即调用 `task.clearFileBytes()` 释放原始文件字节数组；配合 `@Scheduled(fixedRate = 300000)` 定时清理已完成超过 1 小时的历史任务。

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
        task.setFileBytes(file.getBytes()); // 提前读入内存，避免异步阶段临时文件被删除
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
        // 1. 状态置为 PROCESSING，推送 start 事件
        // 2. 使用 EasyExcel.read / FastExcelPlus.read 解析并校验，按进度推送 progress 事件
        // 3. 根据 skipErrors 决定 COMPLETED 或 FAILED，调用 task.clearFileBytes() 释放内存
        // 4. 推送 complete / error 事件
    }
}
```

::: tip Spring `@Async` 代理提醒
在生产代码中，同类内部直接调用 `this.processTaskAsync(taskId)` 会绕过 Spring AOP 代理导致同步执行；请将 `@Async` 方法拆分为独立的 Worker Bean，或通过注入自身代理/线程池 `TaskExecutor` 提交异步任务。
:::

## 注解与接口 API 说明

### `@ExportProgress` / `@ImportProgress` 属性

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `listener` | 进度监听器类（实现 `ExportProgressListener` 或 `ImportProgressListener`） | `Class<?>` | 必填 |
| `interval` | 进度更新间隔行数（`1` 表示每行触发，`0` 表示仅在开始和结束时触发） | `int` | `100` |
| `enabled` | 是否启用进度回调 | `boolean` | `true` |

### 异步任务与 SSE 端点汇总

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `GET /api/progress/subscribe/{sessionId}` | 建立导出/导入进度 SSE 长连接 | `SseEmitter` | — |
| `POST /api/async-import/submit` | 提交异步导入任务并立即返回 `taskId`（支持 `skipErrors`） | `MultipartFile` / `boolean` | `skipErrors = false` |
| `GET /api/async-import/task/{taskId}` | 查询单个任务状态、进度百分比、成功/错误数及部分预览数据 | `String` | — |
| `GET /api/async-import/tasks` | 获取全部异步任务列表 | — | — |
| `GET /api/async-import/subscribe/{taskId}` | 通过 SSE 订阅指定异步任务的实时进度 | `SseEmitter` | — |
| `POST /api/async-import/task/{taskId}/cancel` | 取消尚未开始处理（`PENDING`）的任务 | `String` | — |
| `DELETE /api/async-import/task/{taskId}` | 删除指定任务记录 | `String` | — |
| `DELETE /api/async-import/tasks/completed` | 一键清空所有已终结（`COMPLETED` / `FAILED` / `CANCELLED`）的任务 | — | — |
