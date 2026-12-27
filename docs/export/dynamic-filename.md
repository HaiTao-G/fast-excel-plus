---
title: 动态文件名
outline: [2, 3]
---

# 🏷️ 动态文件名

`@ExportExcel` 的 `name` 属性支持通过 **SpEL（Spring Expression Language）** 动态生成导出文件名（由 `NameSpelExpressionProcessor` 解析），内置常用时间/UUID 预定义变量和格式化、文件名清理函数。

::: tip AspectJ 依赖与编译参数说明
动态文件名通过 `DynamicNameAspect` 切面实现，宿主工程需引入 AspectJ Starter：
- **Spring Boot 2.x / 3.x**：`spring-boot-starter-aop`
- **Spring Boot 4.x**：`spring-boot-starter-aspectj`

使用 `#参数名` 访问方法入参时，请确保编译开启 `-parameters`（`spring-boot-starter-parent` 默认已开启）。
:::

## 核心配置参数

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `name` | `@ExportExcel` 属性：导出文件名（不含扩展名）。包含 `#` 符号时自动作为 SpEL 表达式求值，否则按纯静态字符串处理 | `String` | `""` |

## 方法参数访问

支持直接通过 `#参数名` 访问 Controller 方法入参及对象属性：

```java
// 结合日期函数与方法参数
@GetMapping("/dynamic-filename")
@ExportExcel(
    name = "'UserList-' + #formatDate(#today, 'yyyyMMdd') + '-' + #username",
    sheets = @Sheet(sheetName = "UserData")
)
public List<SensitiveUserDTO> exportWithDynamicFilename(
    @RequestParam(defaultValue = "admin") String username,
    @RequestParam(defaultValue = "20") int count
) {
    return testDataService.generateSensitiveUsers(count);
}

// 使用时间戳
@GetMapping("/dynamic-filename-timestamp")
@ExportExcel(
    name = "'ExportData-' + #timestamp",
    sheets = @Sheet(sheetName = "Data")
)
public List<EmployeeDTO> exportWithTimestamp(@RequestParam(defaultValue = "30") int count) {
    return testDataService.generateEmployees(count);
}

// 部门参数 + 精确到秒的时间戳
@GetMapping("/dynamic-filename-param")
@ExportExcel(
    name = "#department + '-Employees-' + #formatDateTime(#now, 'yyyyMMdd-HHmmss')",
    sheets = @Sheet(sheetName = "EmployeeData")
)
public List<EmployeeDTO> exportWithParamFilename(
    @RequestParam String department,
    @RequestParam(defaultValue = "25") int count
) {
    List<EmployeeDTO> employees = testDataService.generateEmployees(count);
    employees.forEach(emp -> emp.setDepartment(department));
    return employees;
}
```

## 预定义变量

`NameSpelExpressionProcessor` 在 SpEL 上下文中自动注入了以下变量：

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `#now` | 当前日期时间（`LocalDateTime.now()`） | `LocalDateTime` | 运行时自动注入 |
| `#today` | 当前日期（`LocalDate.now()`） | `LocalDate` | 运行时自动注入 |
| `#timestamp` | 当前毫秒时间戳（`System.currentTimeMillis()`） | `Long` | 运行时自动注入 |
| `#uuid` | 随机 UUID 字符串（`UUID.randomUUID().toString()`） | `String` | 运行时自动注入 |

## 内置自定义函数

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `#formatDate(date, pattern)` | 将 `LocalDate` 按指定模式格式化，入参为 `null` 时返回空串 | `(LocalDate, String) -> String` | — |
| `#formatDateTime(dateTime, pattern)` | 将 `LocalDateTime` 按指定模式格式化，入参为 `null` 时返回空串 | `(LocalDateTime, String) -> String` | — |
| `#sanitize(filename)` | 清理文件名中的非法字符（`\ / : * ? " < > \|` 替换为 `_`），入参为 `null` 时返回空串 | `(String) -> String` | — |

## 条件表达式与安全清理示例

SpEL 原生支持三元运算符、Elvis 运算符（`?:`）与静态方法调用：

```java
@GetMapping("/export-advanced")
@ExportExcel(
    name = "#sanitize(#department ?: '默认部门') + '-' + #formatDate(#today, 'yyyyMMdd') + '-' + (#type == 'all' ? '全部' : '部分')",
    sheets = @Sheet(sheetName = "数据")
)
public List<UserDTO> exportAdvanced(
    @RequestParam(required = false) String department,
    @RequestParam String type
) {
    return userService.findByDepartmentAndType(department, type);
}
// 输出示例：技术部-20260408-全部.xlsx
```

::: warning 注意事项
- 仅当 `name` 中包含 `#` 符号时才会触发 SpEL 解析；纯字符串直接作为文件名使用。
- SpEL 字符串拼接需用单引号包裹字面量（如 `'UserList-' + #timestamp`）。
- 涉及用户外部输入的参数时，强烈建议使用 `#sanitize(...)` 过滤非法路径字符。
:::
