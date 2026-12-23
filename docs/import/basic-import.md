# 基本导入

使用 `@ImportExcel` 注解标注在 Controller 的 `List<T>` 参数上，即可自动解析上传的 Excel 文件并完成 JSR-380 数据校验；如果在非 Web 场景下，也可以直接使用 `FastExcelPlus.read(...)` 编程式导入。

## 快速开始

### 1. 定义实体类

```java
@Data
public class UserDTO {
    @ExcelLine // 自动填充当前数据在 Excel 中的行号（从第 2 行开始）
    @ExcelIgnore
    private Long lineNum;

    @ExcelProperty(value = "用户ID", index = 0)
    private Long id;

    @ExcelProperty(value = "用户名", index = 1)
    @NotBlank(message = "用户名不能为空")
    private String username;

    @ExcelProperty(value = "邮箱", index = 2)
    @Email(message = "邮箱格式不正确")
    private String email;

    @ExcelProperty(value = "创建时间", index = 3)
    @DateTimeFormat("yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
```

### 2. Controller 接收导入数据

```java
@PostMapping("/import")
public ResponseEntity<?> importUsers(
        @ImportExcel List<UserDTO> users,
        BindingResult bindingResult) {
    // 获取校验失败的错误信息
    List<ErrorMessage> errors = (List<ErrorMessage>) bindingResult.getTarget();
    if (errors != null && !errors.isEmpty()) {
        return ResponseEntity.badRequest().body(errors);
    }

    userService.batchSave(users);
    return ResponseEntity.ok("成功导入 " + users.size() + " 条数据");
}
```

## `@ImportExcel` 注解属性

| 属性 | 类型 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- |
| `fileName` | `String` | `"file"` | 前端表单上传文件字段名（`MultipartFile` 参数名） |
| `readListener` | `Class<? extends ListAnalysisEventListener<?>>` | `DefaultAnalysisEventListener.class` | 自定义读取监听器，如切换为 `CrossFieldValidationListener.class` 开启跨字段校验 |
| `ignoreEmptyRow` | `boolean` | `false` | 是否忽略空行 |
| `imageReadMode` | `ImageReadMode` | `ImageReadMode.AUTO` | 图片读取模式：`AUTO`、`DRAWING`、`BASE64` |

## 编程式导入

在 Service 层、定时任务或消息队列中，无需 HTTP 请求即可导入：

```java
ImportResult<UserDTO> result = FastExcelPlus.read(inputStream, UserDTO.class)
    .sheetNo(0)
    .ignoreEmptyRow(true)
    .doReadWithResult();

List<UserDTO> validList = result.getData();
List<ErrorMessage> errors = result.getErrors();
```

::: tip 相关文档
- 需要导入 Excel 单元格中的嵌入式图片？查看 [图片导入](/import/image-import)
- 需要校验字段间的依赖/比较/唯一组合？查看 [跨字段校验](/import/cross-field-validation)
- 需要监听导入进度和精细化处理错误？查看 [导入进度与错误处理](/import/progress-and-errors)
:::
