# 动态文件名

支持使用 SpEL 表达式动态生成文件名，提供了丰富的预定义变量和自定义函数。

## 方法参数访问

```java
// 简单参数
@ExportExcel(name = "报表-#{#date}")
public List<UserDTO> export(@RequestParam String date) { ... }

// 多个参数
@ExportExcel(name = "#{#startDate}-#{#endDate}-报表")
public List<UserDTO> export(@RequestParam String startDate, @RequestParam String endDate) { ... }

// 对象属性
@ExportExcel(name = "#{#user.name}-#{#user.department}")
public List<UserDTO> export(@RequestBody UserDTO user) { ... }
```

## 预定义变量

| 变量 | 类型 | 说明 | 示例 |
|------|------|------|------|
| `#now` | LocalDateTime | 当前日期时间 | `报表-#{#now}` |
| `#today` | LocalDate | 当前日期 | `报表-#{#today}` |
| `#timestamp` | Long | 当前时间戳（毫秒） | `报表-#{#timestamp}` |
| `#uuid` | String | 随机 UUID | `报表-#{#uuid}` |

## 自定义函数

| 函数 | 参数 | 说明 | 示例 |
|------|------|------|------|
| `#formatDate()` | LocalDate, String | 格式化日期 | `#{#formatDate(#today, 'yyyyMMdd')}` |
| `#formatDateTime()` | LocalDateTime, String | 格式化日期时间 | `#{#formatDateTime(#now, 'yyyyMMdd_HHmmss')}` |
| `#sanitize()` | String | 清理文件名非法字符 | `#{#sanitize(#filename)}` |
| `#timestamp()` | - | 获取时间戳 | `#{#timestamp()}` |

## 条件表达式

```java
// 三元运算符
@ExportExcel(name = "#{#type == 'user' ? '用户列表' : '订单列表'}")
public List<?> export(@RequestParam String type) { ... }

// Elvis 操作符
@ExportExcel(name = "#{#name ?: '默认报表'}")
public List<UserDTO> export(@RequestParam(required = false) String name) { ... }
```

## 完整示例

```java
@GetMapping("/export-advanced")
@ExportExcel(
    name = "#{#sanitize(#department)}-#{#formatDate(#today, 'yyyyMMdd')}-#{#type == 'all' ? '全部' : '部分'}",
    sheets = @Sheet(sheetName = "数据")
)
public List<UserDTO> exportAdvanced(
    @RequestParam String department,
    @RequestParam String type
) {
    return userService.findByDepartmentAndType(department, type);
}
// 输出示例：技术部-20240115-全部.xlsx
```

::: warning 注意事项
- SpEL 表达式必须包含 `#` 符号才会被解析
- 如果表达式解析失败，会使用原始字符串作为文件名
- 建议使用 `#sanitize()` 函数清理用户输入的文件名
:::

