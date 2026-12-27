---
title: Web 响应导出 (FastExcelWeb)
outline: [2, 3]
---

# 🌐 Web 响应导出（FastExcelWeb）

为了保证核心引擎 `FastExcelPlus`、`ExcelExportEngine`、`ExcelImportEngine` **零 Servlet 依赖**，所有涉及 `HttpServletResponse` 的下载写出逻辑均集中在工具类 `FastExcelWeb` 中。

自 **v2.2.0** 起，`FastExcelWeb` 参数签名统一接收 `Object response`，底层通过 `ServletBridge` 反射桥接调用公共接口方法句柄，**无需任何构建期或容器级字节码转换插件，无缝同时兼容 Spring Boot 2.x（`javax.servlet.http.HttpServletResponse`）与 Spring Boot 3.x / 4.x（`jakarta.servlet.http.HttpServletResponse`）**。

## 1. 直接写出 `FastExcelPlus` 构建器

`FastExcelWeb.writeTo(builder, response)` 会自动完成以下工作：

- 若 `fileName` 为 `null`，自动使用 `UUID.randomUUID().toString()` 作为默认文件名；
- 对文件名执行 UTF-8 URL 编码并将 `+` 替换为 `%20`，拼接 `suffix`（如 `.xlsx`），遵循 RFC 5987 写入 `Content-Disposition: attachment;filename*=utf-8''...`；
- 通过 `MediaTypeFactory.getMediaType(fullFileName)` 自动推导 `Content-Type`（兜底为 `application/vnd.ms-excel`），设置字符集为 `utf-8`；
- 自动写入跨域暴露头 `Access-Control-Expose-Headers: Content-Disposition`，方便前端读取文件名；
- 复用构建器绑定的默认或自定义 `ExcelExportEngine`，写出至 `response.getOutputStream()`。

参考示例工程 `ProgrammaticExportController#singleExport`（Spring Boot 3.x / 4.x `jakarta.servlet` 环境下直接传入 `HttpServletResponse`）：

```java
import jakarta.servlet.http.HttpServletResponse; // Spring Boot 2.x 使用 javax.servlet.http.HttpServletResponse

@GetMapping("/single")
public void singleExport(@RequestParam(defaultValue = "20") int count,
                         HttpServletResponse response) throws IOException {
    List<UserDTO> users = testDataService.generateUsers(count);
    FastExcelWeb.writeTo(
            FastExcelPlus.export(users)
                    .fileName("编程式单Sheet导出-用户列表")
                    .sheetName("用户信息")
                    .dataClass(UserDTO.class)
                    .onlyExcelProperty(true),
            response
    );
}
```

动态条件拼装示例（按权限决定是否排除敏感列）：

```java
@GetMapping("/export/dynamic")
public void exportDynamic(@RequestParam boolean includeSalary,
                          HttpServletResponse response) throws IOException {
    FastExcelPlus.FastExcelPlusBuilder builder = FastExcelPlus.export(employeeService.list())
            .fileName("员工信息_" + LocalDate.now())
            .sheetName("员工列表")
            .dataClass(EmployeeDTO.class)
            .onlyExcelProperty(true);

    if (!includeSalary) {
        builder.sheetExcludes("salary");
    }

    FastExcelWeb.writeTo(builder, response);
}
```

## 2. 使用 `ExportConfig` 对象导出

当你希望将导出参数封装为独立配置对象在不同服务间传递时，可直接调用 `FastExcelWeb.export(...)`：

```java
ExportConfig config = new ExportConfig();
config.setFileName("财务对账单");
config.setPassword("finance2026");
config.getSheets().add(new SheetConfig()
        .setSheetName("明细")
        .setDataClass(BillDTO.class)
        .setData(billList));

// 使用默认引擎导出
FastExcelWeb.export(config, response);

// 或显式指定自定义 ExcelExportEngine
FastExcelWeb.export(customExportEngine, config, response);
```

## 3. Spring Boot 2.x / 3.x / 4.x 全版本无缝兼容

`FastExcelWeb` 内部通过 `io.gitee.kit.ServletBridge` 适配 `HttpServletResponse`：

- **统一调用方式**：无论项目使用 `javax.servlet.http.HttpServletResponse`（Spring Boot 2.x）还是 `jakarta.servlet.http.HttpServletResponse`（Spring Boot 3.x / 4.x，含 Servlet 6.1），直接调用 `FastExcelWeb.writeTo(builder, response)` 或 `FastExcelWeb.export(config, response)` 即可，无需手工设置响应头，也不会触发 `NoClassDefFoundError`。
- **JDK 17+ 与多容器兼容**：`ServletBridge` 会优先从目标响应对象实现的 `public` 接口上解析并缓存 `setContentType`、`setCharacterEncoding`、`setHeader`、`getOutputStream` 方法，避免 Tomcat / Undertow / Jetty 内部包级私有实现类在 JDK 17+ 强封装下触发 `IllegalAccessException`。

::: tip 自定义响应头场景
如果你需要完全自行控制 HTTP 响应头（例如自定义缓存策略、内联预览等），也可以绕过 `FastExcelWeb`，在设置完响应头后直接调用 `FastExcelPlus.export(...).writeTo(response.getOutputStream())`。
:::

## 4. `FastExcelWeb` API 参考

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `FastExcelWeb.writeTo(FastExcelPlus.FastExcelPlusBuilder builder, Object response)` | 从链式构建器提取 `ExportConfig` 与引擎，自动设置下载响应头并写出至 `HttpServletResponse`（兼容 `javax` 与 `jakarta`） | `(FastExcelPlusBuilder, Object) -> void`（`throws IOException`） | — |
| `FastExcelWeb.export(ExportConfig config, Object response)` | 使用默认 `ExcelExportEngine` 将 `ExportConfig` 写出至 `HttpServletResponse` 并自动设置下载响应头 | `(ExportConfig, Object) -> void`（`throws IOException`） | 使用 `FastExcelPlus.getDefaultExportEngine()` |
| `FastExcelWeb.export(ExcelExportEngine engine, ExportConfig config, Object response)` | 使用指定 `ExcelExportEngine` 将 `ExportConfig` 写出至 `HttpServletResponse` 并自动设置下载响应头 | `(ExcelExportEngine, ExportConfig, Object) -> void`（`throws IOException`） | — |
