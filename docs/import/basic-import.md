---
title: 基本导入
outline: [2, 3]
---

# 📥 基本导入

在 Spring MVC Controller 的 `List<T>` 方法参数上标注 `@ImportExcel`，即可自动解析上传的 Excel 文件并完成 Jakarta / JSR-380 数据校验；在非 Web 场景下，也可以直接使用 `FastExcelPlus.read(...)` 编程式导入。

## 快速开始

### 1. 定义实体类

结合 FastExcel 的 `@ExcelProperty` 与 Jakarta Validation 校验注解定义导入模型（参考 `UserDTO`）：

```java
@Data
public class UserDTO {

    @ExcelLine // 可选：自动回填当前行在 Excel 中的行号
    @ExcelIgnore
    private Long lineNum;

    @ExcelProperty(value = "用户ID", index = 0)
    @NotNull(message = "用户ID不能为空")
    private Long id;

    @ExcelProperty(value = "用户名", index = 1)
    @NotBlank(message = "用户名不能为空")
    @Size(min = 2, max = 20, message = "用户名长度必须在2-20之间")
    private String username;

    @ExcelProperty(value = "邮箱", index = 2)
    @Email(message = "邮箱格式不正确")
    private String email;

    @ExcelProperty(value = "创建时间", index = 3)
    @DateTimeFormat("yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @ExcelProperty(value = "年龄", index = 4)
    private Integer age;

    @ExcelProperty(value = "状态", index = 5)
    private String status;
}
```

::: tip 关于 `@ExcelLine`
如需在导入或导出时自动记录行号，请查看 [自动行号](/advanced/row-number)。
:::

### 2. Controller 接收导入数据

#### 最简导入

```java
@PostMapping("/simple")
public ResponseEntity<?> simpleImport(@ImportExcel List<UserDTO> users) {
    Map<String, Object> result = new HashMap<>();
    result.put("success", true);
    result.put("message", "导入成功");
    result.put("count", users.size());
    result.put("data", users);
    return ResponseEntity.ok(result);
}
```

#### 带数据校验的导入

校验失败的行会被收集到请求域属性 `excelErrors`（或紧邻的 `BindingResult`）中，`users` 仅包含校验通过的数据：

```java
@PostMapping("/validate")
public ResponseEntity<?> importWithValidation(
        @ImportExcel List<UserDTO> users,
        @RequestAttribute(name = "excelErrors", required = false) List<ErrorMessage> excelErrors
) {
    Map<String, Object> result = new HashMap<>();
    if (!CollectionUtils.isEmpty(excelErrors)) {
        List<String> errors = excelErrors.stream()
                .flatMap(em -> em.getErrorMessages().stream()
                        .map(msg -> "行号 " + em.getLineNum() + "：" + msg))
                .collect(Collectors.toList());
        result.put("success", false);
        result.put("errors", errors);
        result.put("validCount", users.size());
        result.put("errorCount", excelErrors.size());
        return ResponseEntity.badRequest().body(result);
    }

    result.put("success", true);
    result.put("count", users.size());
    result.put("data", users);
    return ResponseEntity.ok(result);
}
```

#### 跳过空行与自定义上传字段名

```java
// 跳过空行
@PostMapping("/skip-empty")
public ResponseEntity<?> importSkipEmpty(
        @ImportExcel(ignoreEmptyRow = true) List<UserDTO> users) {
    return ResponseEntity.ok(users);
}

// 自定义 MultipartFile 表单字段名（默认为 "file"）
@PostMapping("/custom-field")
public ResponseEntity<?> importCustomField(
        @ImportExcel(fileName = "excelFile") List<UserDTO> users) {
    return ResponseEntity.ok(users);
}
```

## `@ImportExcel` 注解参数

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `fileName` | 前端表单上传文件字段名（`MultipartFile` 参数名） | `String` | `"file"` |
| `readListener` | 自定义读取监听器类（如切换为 `CrossFieldValidationListener.class` 开启跨字段校验） | `Class<? extends ListAnalysisEventListener<?>>` | `DefaultAnalysisEventListener.class` |
| `ignoreEmptyRow` | 是否跳过空行 | `boolean` | `false` |
| `imageReadMode` | 图片读取模式枚举：`AUTO`（自动检测，优先 `DRAWING`）、`DRAWING`（读取真实嵌入图片）、`BASE64`（读取单元格 Base64 文本） | `ImportExcel.ImageReadMode` | `ImageReadMode.AUTO` |

## 编程式导入等价写法

在 Service 层、定时任务或消息队列等无 HTTP 上下文场景下，可使用 `FastExcelPlus.read(...)` 完成同样的导入与校验：

```java
ImportResult<UserDTO> result = FastExcelPlus.read(inputStream, UserDTO.class)
    .sheetNo(0)
    .ignoreEmptyRow(true)
    .doReadWithResult();

List<UserDTO> validList = result.getData();
List<ErrorMessage> errors = result.getErrors();
```

::: tip 相关文档
- 需要为用户生成空白或带示例数据的导入模板？查看 [导入模板生成器](/import/template-generator)
- 需要导入单元格中的嵌入式图片？查看 [图片导入](/import/image-import)
- 需要校验字段间的依赖/比较/唯一组合？查看 [跨字段校验](/import/cross-field-validation)
- 需要监听导入进度和精细化处理错误？查看 [导入进度与错误处理](/import/progress-and-errors)
:::
