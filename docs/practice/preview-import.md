---
title: 上传预览与确认入库
outline: [2, 3]
---

# 上传预览与确认入库

在企业级后台管理系统中，直接将用户上传的 Excel 写入数据库往往风险较高。推荐采用**“上传预览 -> 分页查看数据与校验错误 -> 容错/严格模式确认入库 -> 会话定时清理”**的两阶段导入架构。

本指南基于示例工程中的 `PreviewController` 与 `PreviewService` 提炼而成，可直接落地到生产项目。

## 整体流程

```text
[前端上传 Excel]
       │
       ▼
POST /api/preview/upload
  ├─ 解析 Excel + Bean Validation 逐行校验（不入库）
  ├─ 缓存至 PreviewSession（生成 sessionId，默认 30 分钟过期）
  └─ 返回 sessionId + 汇总统计（totalRows / validCount / errorCount）+ 第 1 页数据与错误
       │
       ├──► GET /api/preview/{sessionId}/page/{page}    分页预览数据
       ├──► GET /api/preview/{sessionId}/errors         分页查看全部校验错误
       │
       ▼
POST /api/preview/{sessionId}/confirm?skipErrors=false|true
  ├─ skipErrors=false（严格模式）：存在任何错误即拒绝入库，提示修正
  ├─ skipErrors=true（容错模式）：跳过错误行，仅将校验通过的行批量入库
  └─ 入库完成后立即清除 sessionId 缓存
```

## 核心服务端实现

### 1. 会话缓存与上传解析（`PreviewService`）

将上传文件解析并执行 Jakarta Bean Validation 校验后，存入 `ConcurrentHashMap<String, PreviewSession>`（分布式集群环境可替换为 Redis 缓存），并构建错误行索引 `Set<Integer> errorRowIndexes` 便于快速检索：

```java
@Slf4j
@Service
public class PreviewService {

    private final Map<String, PreviewSession> sessions = new ConcurrentHashMap<>();
    private static final long SESSION_EXPIRE_MS = 30 * 60 * 1000; // 30 分钟过期
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    public <T> PreviewResult<T> uploadAndPreview(MultipartFile file, Class<T> clazz, int pageSize) throws IOException {
        String sessionId = UUID.randomUUID().toString();
        byte[] fileBytes = file.getBytes();

        List<T> allData = new ArrayList<>();
        List<RowError> allErrors = new ArrayList<>();

        EasyExcel.read(new ByteArrayInputStream(fileBytes), clazz, new AnalysisEventListener<T>() {
            private int rowIndex = 1; // 表头为第 1 行，数据行从 2 开始

            @Override
            public void invoke(T data, AnalysisContext context) {
                rowIndex++;
                List<FieldError> fieldErrors = validateData(data, rowIndex);
                if (!fieldErrors.isEmpty()) {
                    RowError rowError = new RowError();
                    rowError.setRowIndex(rowIndex);
                    rowError.setData(data);
                    rowError.setFieldErrors(fieldErrors);
                    allErrors.add(rowError);
                }
                allData.add(data);
            }

            @Override
            public void doAfterAllAnalysed(AnalysisContext context) {
                log.info("Excel 解析完成，共 {} 行，{} 行存在校验错误", allData.size(), allErrors.size());
            }
        }).sheet().doRead();

        PreviewSession session = new PreviewSession();
        session.setSessionId(sessionId);
        session.setFileBytes(fileBytes);
        session.setAllData(allData);
        session.setAllErrors(allErrors);
        session.setTotalRows(allData.size());
        session.setErrorCount(allErrors.size());
        session.setValidCount(allData.size() - allErrors.size());
        session.setCreatedAt(LocalDateTime.now());
        session.setErrorRowIndexes(allErrors.stream().map(RowError::getRowIndex).collect(Collectors.toSet()));

        sessions.put(sessionId, session);
        return buildPreviewResult(session, 1, pageSize, clazz);
    }
}
```

### 2. 容错 / 严格模式确认入库

根据 `skipErrors` 开关决定处理策略：严格模式下只要存在错误行即返回失败；容错模式下仅提取合法行批量入库，并在成功后销毁会话释放内存：

```java
public <T> Map<String, Object> confirmImport(String sessionId, boolean skipErrors, Class<T> clazz) {
    PreviewSession session = sessions.get(sessionId);
    if (session == null) {
        return null;
    }

    List<?> allData = session.getAllData();
    Set<Integer> errorRowIndexes = session.getErrorRowIndexes();
    List<Object> importedData = new ArrayList<>();
    List<Object> skippedData = new ArrayList<>();

    for (int i = 0; i < allData.size(); i++) {
        int rowIndex = i + 2; // Excel 物理行号
        Object data = allData.get(i);
        if (errorRowIndexes.contains(rowIndex)) {
            if (skipErrors) {
                skippedData.add(data);
            } else {
                Map<String, Object> result = new HashMap<>();
                result.put("success", false);
                result.put("message", String.format("发现 %d 行数据有错误，请修正后重新导入或选择跳过错误", errorRowIndexes.size()));
                result.put("errorCount", errorRowIndexes.size());
                return result;
            }
        } else {
            importedData.add(data);
        }
    }

    // 执行真实批量入库（例如 userService.saveBatch(...)）
    sessions.remove(sessionId);

    Map<String, Object> result = new HashMap<>();
    result.put("success", true);
    result.put("importedCount", importedData.size());
    result.put("skippedCount", skippedData.size());
    return result;
}
```

### 3. 会话定时清理

通过 Spring `@Scheduled` 定期回收未确认或已过期的预览会话，避免内存泄漏（需在启动类上启用 `@EnableScheduling`）：

```java
@Scheduled(fixedRate = 60000)
public void cleanExpiredSessions() {
    long now = System.currentTimeMillis();
    sessions.entrySet().removeIf(entry -> {
        long createdTime = java.sql.Timestamp.valueOf(entry.getValue().getCreatedAt()).getTime();
        boolean expired = (now - createdTime) > SESSION_EXPIRE_MS;
        if (expired) {
            log.info("清理过期预览会话: {}", entry.getKey());
        }
        return expired;
    });
}
```

## 控制器端点汇总（`PreviewController`）

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `POST /api/preview/upload` | 上传 Excel 并解析校验，返回 `sessionId`、汇总统计与第 1 页数据（支持 `pageSize`） | `MultipartFile` / `int` | `pageSize = 10` |
| `GET /api/preview/{sessionId}/page/{page}` | 按页获取预览数据及当前页对应的行级错误列表 | `String` / `int` | `pageSize = 10` |
| `GET /api/preview/{sessionId}/errors` | 分页获取全部校验错误（含 `rowIndex`、`fieldName`、`errorType`、`message`） | `String` / `int` | `page = 1`, `pageSize = 20` |
| `POST /api/preview/{sessionId}/confirm` | 确认导入并入库；`skipErrors=false` 为严格模式，`true` 为跳过错误行容错模式 | `String` / `boolean` | `skipErrors = false` |
| `DELETE /api/preview/{sessionId}` | 用户主动取消预览并立即释放服务端缓存 | `String` | — |
| `GET /api/preview/{sessionId}/status` | 查询会话是否存在及其行数/错误数统计 | `String` | — |

::: tip 生产落地建议
- **多实例部署**：单机演示使用 `ConcurrentHashMap`，多节点部署请将 `PreviewSession` 序列化存入 Redis（设置 TTL = 30 分钟），或将原始文件存至对象存储（OSS/MinIO）并在确认时二次解析。
- **错误分类展示**：`PreviewService#validateData` 按校验注解自动将错误归类为 `REQUIRED`（必填）、`FORMAT`（格式）、`RANGE`（范围）和 `VALIDATION`（其他），前端可按类型高亮单元格或筛选错误。
:::
