---
title: Web Response Export (FastExcelWeb)
outline: [2, 3]
---

# 🌐 Web Response Export (FastExcelWeb)

To keep the core engines (`FastExcelPlus`, `ExcelExportEngine`, and `ExcelImportEngine`) completely **free of Servlet dependencies**, all download response logic involving `HttpServletResponse` is isolated in the `FastExcelWeb` utility class.

Starting in **v2.2.0**, `FastExcelWeb` accepts `Object response` uniformly and invokes public interface method handles via `ServletBridge` reflection. **Without any build-time or container-level bytecode transformation plugins, it seamlessly supports both Spring Boot 2.x (`javax.servlet.http.HttpServletResponse`) and Spring Boot 3.x / 4.x (`jakarta.servlet.http.HttpServletResponse`)**.

## 1. Writing a `FastExcelPlus` Builder Directly

`FastExcelWeb.writeTo(builder, response)` automatically handles the following:

- Generates a default `UUID.randomUUID().toString()` file name if `fileName` is `null`;
- URL-encodes the file name in UTF-8, replaces `+` with `%20`, appends `suffix` (e.g., `.xlsx`), and sets `Content-Disposition: attachment;filename*=utf-8''...` in accordance with RFC 5987;
- Resolves `Content-Type` via `MediaTypeFactory.getMediaType(fullFileName)` (falling back to `application/vnd.ms-excel`) and sets the character encoding to `utf-8`;
- Sets the CORS expose header `Access-Control-Expose-Headers: Content-Disposition` so frontend clients can read the file name;
- Reuses the default or custom `ExcelExportEngine` bound to the builder and writes to `response.getOutputStream()`.

Reference example: `ProgrammaticExportController#singleExport` (passing `HttpServletResponse` directly in a Spring Boot 3.x / 4.x `jakarta.servlet` environment):

```java
import jakarta.servlet.http.HttpServletResponse; // Use javax.servlet.http.HttpServletResponse on Spring Boot 2.x

@GetMapping("/single")
public void singleExport(@RequestParam(defaultValue = "20") int count,
                         HttpServletResponse response) throws IOException {
    List<UserDTO> users = testDataService.generateUsers(count);
    FastExcelWeb.writeTo(
            FastExcelPlus.export(users)
                    .fileName("Programmatic-Single-Sheet-Users")
                    .sheetName("User Info")
                    .dataClass(UserDTO.class)
                    .onlyExcelProperty(true),
            response
    );
}
```

Dynamic assembly example (conditionally excluding sensitive columns based on permissions):

```java
@GetMapping("/export/dynamic")
public void exportDynamic(@RequestParam boolean includeSalary,
                          HttpServletResponse response) throws IOException {
    FastExcelPlus.FastExcelPlusBuilder builder = FastExcelPlus.export(employeeService.list())
            .fileName("Employees_" + LocalDate.now())
            .sheetName("Employee List")
            .dataClass(EmployeeDTO.class)
            .onlyExcelProperty(true);

    if (!includeSalary) {
        builder.sheetExcludes("salary");
    }

    FastExcelWeb.writeTo(builder, response);
}
```

## 2. Exporting with an `ExportConfig` Object

When you want to encapsulate export parameters as a standalone configuration object passed across services, call `FastExcelWeb.export(...)` directly:

```java
ExportConfig config = new ExportConfig();
config.setFileName("Financial-Statement");
config.setPassword("finance2026");
config.getSheets().add(new SheetConfig()
        .setSheetName("Details")
        .setDataClass(BillDTO.class)
        .setData(billList));

// Export using the default engine
FastExcelWeb.export(config, response);

// Or specify a custom ExcelExportEngine explicitly
FastExcelWeb.export(customExportEngine, config, response);
```

## 3. Seamless Compatibility Across Spring Boot 2.x / 3.x / 4.x

`FastExcelWeb` adapts `HttpServletResponse` internally via `io.gitee.kit.ServletBridge`:

- **Unified API**: Whether your project uses `javax.servlet.http.HttpServletResponse` (Spring Boot 2.x) or `jakarta.servlet.http.HttpServletResponse` (Spring Boot 3.x / 4.x, including Servlet 6.1), simply call `FastExcelWeb.writeTo(builder, response)` or `FastExcelWeb.export(config, response)`—no manual response headers required and no risk of `NoClassDefFoundError`.
- **JDK 17+ & Multi-Container Support**: `ServletBridge` resolves and caches `setContentType`, `setCharacterEncoding`, `setHeader`, and `getOutputStream` from the `public` interfaces implemented by the response object first, avoiding `IllegalAccessException` on package-private Tomcat / Undertow / Jetty implementation classes under JDK 17+ strong encapsulation.

::: tip Custom Response Headers
If you need full control over HTTP response headers (e.g., custom caching policies or inline preview), you can bypass `FastExcelWeb`, set your headers manually, and call `FastExcelPlus.export(...).writeTo(response.getOutputStream())` directly.
:::

## 4. `FastExcelWeb` API Reference

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `FastExcelWeb.writeTo(FastExcelPlus.FastExcelPlusBuilder builder, Object response)` | Extracts `ExportConfig` and the engine from the fluent builder, configures download headers, and writes to `HttpServletResponse` (compatible with both `javax` and `jakarta`) | `(FastExcelPlusBuilder, Object) -> void` (`throws IOException`) | — |
| `FastExcelWeb.export(ExportConfig config, Object response)` | Writes `ExportConfig` to `HttpServletResponse` using the default `ExcelExportEngine` and sets download headers automatically | `(ExportConfig, Object) -> void` (`throws IOException`) | Uses `FastExcelPlus.getDefaultExportEngine()` |
| `FastExcelWeb.export(ExcelExportEngine engine, ExportConfig config, Object response)` | Writes `ExportConfig` to `HttpServletResponse` using the specified `ExcelExportEngine` and sets download headers automatically | `(ExcelExportEngine, ExportConfig, Object) -> void` (`throws IOException`) | — |
