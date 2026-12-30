---
title: Upload Preview & Confirmed Persistence
outline: [2, 3]
---

# Upload Preview & Confirmed Persistence

In enterprise admin systems, writing user-uploaded Excel files straight into the database is often risky. A safer approach is a two-phase import architecture: **Upload & Preview -> Paginated Review of Data and Validation Errors -> Confirm Persistence (Strict / Fault-Tolerant Mode) -> Scheduled Session Cleanup**.

This guide is distilled from `PreviewController` and `PreviewService` in the sample project and can be adopted directly in production.

## Overall Flow

```text
[Frontend Uploads Excel]
       │
       ▼
POST /api/preview/upload
  ├─ Parse Excel + row-by-row Bean Validation (no DB writes yet)
  ├─ Cache in PreviewSession (generates sessionId, expires in 30 min by default)
  └─ Return sessionId + summary stats (totalRows / validCount / errorCount) + Page 1 data & errors
       │
       ├──► GET /api/preview/{sessionId}/page/{page}    Paginated data preview
       ├──► GET /api/preview/{sessionId}/errors         Paginated validation error list
       │
       ▼
POST /api/preview/{sessionId}/confirm?skipErrors=false|true
  ├─ skipErrors=false (Strict mode): reject persistence if any error exists and prompt correction
  ├─ skipErrors=true (Fault-tolerant mode): skip invalid rows and bulk-insert valid rows only
  └─ Evict sessionId from cache immediately after persistence completes
```

## Core Server-Side Implementation

### 1. Session Caching & Upload Parsing (`PreviewService`)

Parse the uploaded file, run Jakarta Bean Validation on every row, store the result in a `ConcurrentHashMap<String, PreviewSession>` (replace with Redis in distributed clusters), and build a `Set<Integer> errorRowIndexes` for O(1) error-row lookup:

```java
@Slf4j
@Service
public class PreviewService {

    private final Map<String, PreviewSession> sessions = new ConcurrentHashMap<>();
    private static final long SESSION_EXPIRE_MS = 30 * 60 * 1000; // 30-minute expiration
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    public <T> PreviewResult<T> uploadAndPreview(MultipartFile file, Class<T> clazz, int pageSize) throws IOException {
        String sessionId = UUID.randomUUID().toString();
        byte[] fileBytes = file.getBytes();

        List<T> allData = new ArrayList<>();
        List<RowError> allErrors = new ArrayList<>();

        EasyExcel.read(new ByteArrayInputStream(fileBytes), clazz, new AnalysisEventListener<T>() {
            private int rowIndex = 1; // Header is row 1; data rows start at row 2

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
                log.info("Excel parsing complete: {} rows total, {} rows with validation errors", allData.size(), allErrors.size());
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

### 2. Confirmed Persistence (Strict vs. Fault-Tolerant Mode)

Choose the persistence strategy via `skipErrors`: strict mode fails immediately if any row has errors; fault-tolerant mode extracts only valid rows for bulk insertion and evicts the session afterward to free memory:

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
        int rowIndex = i + 2; // Physical Excel row number
        Object data = allData.get(i);
        if (errorRowIndexes.contains(rowIndex)) {
            if (skipErrors) {
                skippedData.add(data);
            } else {
                Map<String, Object> result = new HashMap<>();
                result.put("success", false);
                result.put("message", String.format("Found %d rows with errors. Please fix them and re-import, or choose to skip errors.", errorRowIndexes.size()));
                result.put("errorCount", errorRowIndexes.size());
                return result;
            }
        } else {
            importedData.add(data);
        }
    }

    // Perform actual batch DB insert (e.g., userService.saveBatch(...))
    sessions.remove(sessionId);

    Map<String, Object> result = new HashMap<>();
    result.put("success", true);
    result.put("importedCount", importedData.size());
    result.put("skippedCount", skippedData.size());
    return result;
}
```

### 3. Scheduled Session Cleanup

Use Spring `@Scheduled` to periodically evict unconfirmed or expired preview sessions and prevent memory leaks (ensure `@EnableScheduling` is enabled on your application class):

```java
@Scheduled(fixedRate = 60000)
public void cleanExpiredSessions() {
    long now = System.currentTimeMillis();
    sessions.entrySet().removeIf(entry -> {
        long createdTime = java.sql.Timestamp.valueOf(entry.getValue().getCreatedAt()).getTime();
        boolean expired = (now - createdTime) > SESSION_EXPIRE_MS;
        if (expired) {
            log.info("Cleaning up expired preview session: {}", entry.getKey());
        }
        return expired;
    });
}
```

## Controller Endpoint Summary (`PreviewController`)

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `POST /api/preview/upload` | Uploads, parses, and validates Excel; returns `sessionId`, summary stats, and Page 1 data (supports `pageSize`) | `MultipartFile` / `int` | `pageSize = 10` |
| `GET /api/preview/{sessionId}/page/{page}` | Retrieves paginated preview rows and row-level errors for the requested page | `String` / `int` | `pageSize = 10` |
| `GET /api/preview/{sessionId}/errors` | Retrieves all validation errors with pagination (`rowIndex`, `fieldName`, `errorType`, `message`) | `String` / `int` | `page = 1`, `pageSize = 20` |
| `POST /api/preview/{sessionId}/confirm` | Confirms import and persists data; `skipErrors=false` for strict mode, `true` to skip invalid rows | `String` / `boolean` | `skipErrors = false` |
| `DELETE /api/preview/{sessionId}` | Cancels the preview and immediately releases server-side cache | `String` | — |
| `GET /api/preview/{sessionId}/status` | Checks whether the session exists and returns row/error counts | `String` | — |

::: tip Production Recommendations
- **Multi-Instance Deployment**: The single-node demo uses `ConcurrentHashMap`. In multi-node deployments, serialize `PreviewSession` into Redis (with a 30-minute TTL), or store the raw file in object storage (OSS/MinIO) and re-parse on confirmation.
- **Categorized Error Display**: `PreviewService#validateData` automatically categorizes validation annotations into `REQUIRED`, `FORMAT`, `RANGE`, and `VALIDATION`, allowing the frontend to highlight cells or filter errors by category.
:::
