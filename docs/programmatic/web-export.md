---
title: Web 响应导出 (FastExcelWeb)
outline: [2, 3]
---

# 🌐 Web 响应导出（FastExcelWeb）

为了保证核心引擎 `FastExcelPlus`、`ExcelExportEngine`、`ExcelImportEngine` **零 Servlet 依赖**（更好地兼容 Spring Boot 2.x / 3.x 与非 Web 工程），所有涉及 `HttpServletResponse` 的下载写出逻辑均隔离在独立工具类 `FastExcelWeb` 中。

## 1. 直接写出 `FastExcelPlus` 构建器

`FastExcelWeb.writeTo(...)` 会自动完成：
- UTF-8 URL 编码文件名（兼容中文与空格，遵循 RFC 5987 `filename*=utf-8''`）；
- 按文件后缀自动推导 `Content-Type`；
- 设置 `Content-Disposition` 与跨域暴露头 `Access-Control-Expose-Headers`；
- 将构建器复用默认（或自定义）导出引擎写出至 `response.getOutputStream()`。

```java
@GetMapping("/export/dynamic")
public void exportDynamic(@RequestParam boolean includeSalary,
                          HttpServletResponse response) throws IOException {
    FastExcelPlus.FastExcelPlusBuilder builder = FastExcelPlus.export(employeeService.list())
            .fileName("员工信息_" + LocalDate.now())
            .sheetName("员工列表")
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

// 使用默认引擎
FastExcelWeb.export(config, response);

// 或显式指定自定义 ExcelExportEngine
FastExcelWeb.export(customExportEngine, config, response);
```

## 3. Spring Boot 3 (`jakarta.servlet`) 场景

如果你运行在 Spring Boot 3 环境下，不需要引入 `FastExcelWeb`，直接利用 `FastExcelPlus.writeTo(response.getOutputStream())` 即可，全程不触发任何 `javax.servlet` 类加载：

```java
@GetMapping("/export/sb3")
public void exportInSpringBoot3(jakarta.servlet.http.HttpServletResponse response) throws IOException {
    String encoded = URLEncoder.encode("用户报表", StandardCharsets.UTF_8) + ".xlsx";
    response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    response.setHeader("Content-Disposition", "attachment;filename*=utf-8''" + encoded);

    FastExcelPlus.export(userService.list())
            .sheetName("用户列表")
            .writeTo(response.getOutputStream());
}
```
