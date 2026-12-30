---
title: Dynamic Filename
outline: [2, 3]
---

# 🏷️ Dynamic Filename

The `name` attribute of `@ExportExcel` supports generating export filenames dynamically via **SpEL (Spring Expression Language)** (evaluated by `NameSpelExpressionProcessor`), with built-in time/UUID predefined variables as well as formatting and filename sanitization functions.

::: tip AspectJ Dependency & Compiler Flag
Dynamic filenames are implemented via the `DynamicNameAspect` AOP aspect. The host project must include the AspectJ starter:
- **Spring Boot 2.x / 3.x**: `spring-boot-starter-aop`
- **Spring Boot 4.x**: `spring-boot-starter-aspectj`

To access method parameters via `#paramName`, make sure your compiler has `-parameters` enabled (enabled by default in `spring-boot-starter-parent`).
:::

## Core Configuration Parameter

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `name` | `@ExportExcel` attribute: exported filename (without extension). Evaluated as a SpEL expression when it contains `#`; otherwise treated as a static string | `String` | `""` |

## Accessing Method Parameters

You can access controller method parameters and object properties directly via `#paramName`:

```java
// Combine date formatting function with method parameter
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

// Using timestamp
@GetMapping("/dynamic-filename-timestamp")
@ExportExcel(
    name = "'ExportData-' + #timestamp",
    sheets = @Sheet(sheetName = "Data")
)
public List<EmployeeDTO> exportWithTimestamp(@RequestParam(defaultValue = "30") int count) {
    return testDataService.generateEmployees(count);
}

// Department parameter + second-precision timestamp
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

## Predefined Variables

`NameSpelExpressionProcessor` automatically injects the following variables into the SpEL context:

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `#now` | Current date and time (`LocalDateTime.now()`) | `LocalDateTime` | Auto-injected at runtime |
| `#today` | Current date (`LocalDate.now()`) | `LocalDate` | Auto-injected at runtime |
| `#timestamp` | Current epoch timestamp in milliseconds (`System.currentTimeMillis()`) | `Long` | Auto-injected at runtime |
| `#uuid` | Random UUID string (`UUID.randomUUID().toString()`) | `String` | Auto-injected at runtime |

## Built-in Custom Functions

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `#formatDate(date, pattern)` | Formats a `LocalDate` with the given pattern; returns an empty string if the input is `null` | `(LocalDate, String) -> String` | — |
| `#formatDateTime(dateTime, pattern)` | Formats a `LocalDateTime` with the given pattern; returns an empty string if the input is `null` | `(LocalDateTime, String) -> String` | — |
| `#sanitize(filename)` | Replaces illegal filename characters (`\ / : * ? " < > \|`) with `_`; returns an empty string if the input is `null` | `(String) -> String` | — |

## Conditional Expressions & Safe Sanitization

SpEL natively supports ternary operators, the Elvis operator (`?:`), and static method invocations:

```java
@GetMapping("/export-advanced")
@ExportExcel(
    name = "#sanitize(#department ?: 'DefaultDept') + '-' + #formatDate(#today, 'yyyyMMdd') + '-' + (#type == 'all' ? 'All' : 'Partial')",
    sheets = @Sheet(sheetName = "Data")
)
public List<UserDTO> exportAdvanced(
    @RequestParam(required = false) String department,
    @RequestParam String type
) {
    return userService.findByDepartmentAndType(department, type);
}
// Example output: Engineering-20260408-All.xlsx
```

::: warning Notes
- SpEL evaluation is triggered only when `name` contains the `#` symbol; plain strings are used directly as the filename.
- String literals in SpEL concatenations must be enclosed in single quotes (e.g., `'UserList-' + #timestamp`).
- When incorporating external user input into filenames, always use `#sanitize(...)` to strip illegal path characters.
:::
