# 导入进度与错误处理

在大文件导入场景下，通常需要向前端实时推送导入进度，并在导入结束后将所有校验失败的行号、字段与原因汇总返回给用户。

## 一、导入进度回调

### 1. 实现 `ImportProgressListener`

将监听器注册为 Spring Bean，即可在回调中注入 `SimpMessagingTemplate`、Redis 等组件推送实时进度：

```java
@Component
@Slf4j
public class MyImportProgressListener implements ImportProgressListener {

    @Override
    public void onStart(int totalRows, String sheetName) {
        log.info("开始导入 Sheet [{}]，预估总行数: {}", sheetName, totalRows);
    }

    @Override
    public void onProgress(int currentRow, int totalRows, double percentage, String sheetName) {
        log.info("Sheet [{}] 导入进度: {}/{} ({}%)", sheetName, currentRow, totalRows, percentage);
    }

    @Override
    public void onComplete(int totalRows, String sheetName) {
        log.info("Sheet [{}] 导入完成，共处理 {} 行", sheetName, totalRows);
    }

    @Override
    public void onError(Exception exception, String sheetName) {
        log.error("Sheet [{}] 导入异常: {}", sheetName, exception.getMessage(), exception);
    }
}
```

### 2. 注解式启用 `@ImportProgress`

```java
@PostMapping("/import")
@ImportProgress(
    listener = MyImportProgressListener.class,
    interval = 100 // 每解析 100 行触发一次 onProgress
)
public ResponseEntity<?> importData(@ImportExcel List<UserDTO> users) {
    return ResponseEntity.ok("导入成功");
}
```

### 3. 编程式启用

```java
ImportResult<UserDTO> result = FastExcelPlus.read(inputStream, UserDTO.class)
    .progressListener(myImportProgressListener, 100)
    .doReadWithResult();
```

---

## 二、行号回填与精细化错误处理

### 1. 自动记录 Excel 行号（`@ExcelLine`）

在实体类的 `Long` 类型字段上标注 `@ExcelLine`，导入时会自动填充该记录在 Excel 中的实际行号（表头为第 1 行，第一条数据为第 2 行）：

```java
@Data
public class UserDTO {
    @ExcelLine
    @ExcelIgnore
    private Long lineNum;

    @ExcelProperty("用户名")
    @NotBlank(message = "不能为空")
    private String username;
}
```

### 2. 获取校验错误列表

#### 方式一：通过 `BindingResult` 获取（Controller 推荐）
```java
@PostMapping("/import")
public ResponseEntity<?> importUsers(
        @ImportExcel List<UserDTO> users,
        BindingResult bindingResult) {
    @SuppressWarnings("unchecked")
    List<ErrorMessage> errors = (List<ErrorMessage>) bindingResult.getTarget();
    if (errors != null && !errors.isEmpty()) {
        return ResponseEntity.badRequest().body(errors);
    }
    userService.batchSave(users);
    return ResponseEntity.ok("导入成功");
}
```

#### 方式二：通过 `HttpServletRequest` 属性获取
框架同时会将错误列表存入请求域 `excelErrors`：
```java
List<ErrorMessage> errors = (List<ErrorMessage>) request.getAttribute("excelErrors");
```

#### 方式三：编程式直接获取 `ImportResult<T>`
```java
ImportResult<UserDTO> result = FastExcelPlus.read(inputStream, UserDTO.class)
    .doReadWithResult();

if (result.hasErrors()) {
    for (ErrorMessage error : result.getErrors()) {
        Long lineNum = error.getLineNum();
        Set<FieldError> fieldErrors = error.getFieldErrors();
        // 每个 FieldError 包含 fieldName、propertyName、errorType、message、fullMessage、fieldValue
    }
}
```

### 3. `ErrorMessage` 与 `FieldError` 结构

```json
[
  {
    "lineNum": 3,
    "fieldErrors": [
      {
        "fieldName": "邮箱",
        "propertyName": "email",
        "errorType": "Email",
        "message": "邮箱格式不正确",
        "fullMessage": "【邮箱】邮箱格式不正确",
        "fieldValue": "invalid-email"
      }
    ]
  }
]
```
