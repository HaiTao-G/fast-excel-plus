---
title: Programmatic API Overview
outline: [2, 3]
---

# ⚡ Programmatic API Overview

Starting from **v2.1.0**, `fast-excel-plus` refactored its underlying read/write pipeline into a unified dual-engine architecture shared by both annotation and programmatic modes:

- **Declarative API (`@ExportExcel` / `@ImportExcel`)**: Ideal for Spring MVC controllers—handle downloads and upload binding with a single annotation.
- **Programmatic API (`FastExcelPlus` / `FastExcelWeb`)**: Ideal for service layers, scheduled jobs, MQ consumers, OSS uploads, large-file batch persistence, and non-Spring applications. **Core classes have zero Servlet dependencies**, while the web download utility `FastExcelWeb` supports both Spring Boot 2.x (`javax.servlet`) and Spring Boot 3.x / 4.x (`jakarta.servlet`) via `ServletBridge`.

## Programmatic Documentation Guide

| Guide | Core Entry Point | Best For |
| :--- | :--- | :--- |
| [📤 Single / Multi-Sheet & Streaming Export](/en/programmatic/export) | `FastExcelPlus.export()` / `.fill()` | Single/multi-sheet, template fill, encryption, auto-routed special structures, writing to File / Stream / `InputStream` |
| [🌐 Web Response Export (FastExcelWeb)](/en/programmatic/web-export) | `FastExcelWeb.writeTo()` / `.export()` | Dynamically building export configs and writing to `HttpServletResponse` (compatible with SB2 / SB3 / SB4 via `ServletBridge`) |
| [🎨 Watermarks, Charts, Progress & Extensions](/en/programmatic/export-advanced) | `.watermark()` / `.chart()` / `.writeHandler()` | Watermarks, multiple charts, progress callbacks, and registering custom handlers or converter instances directly |
| [📥 Basic Import & Validation Results](/en/programmatic/import) | `FastExcelPlus.read()` | Reading from streams, files, byte arrays, or encrypted workbooks, with row- and field-level errors via `ImportResult` |
| [🌊 Large-File Batch & Multi-Sheet Import](/en/programmatic/batch-and-multi-sheet) | `.doReadBatch()` / `readSheets()` | OOM-safe batch consumption for million-row files and single-pass multi-sheet parsing |
| [🔁 In-Memory Round-Trip & Integration Testing](/en/practice/roundtrip-testing) | `export().writeTo()` + `read()` / `readSheets()` | Diskless automated regression testing for encrypted multi-sheet exports, streaming batch imports, and embedded image isolation |

---

## 30-Second Quick Start

### Programmatic Export

```java
// Single-sheet export to a local file
FastExcelPlus.export(userList)
    .sheetName("User Info")
    .onlyExcelProperty(true)
    .writeToFile("/tmp/users.xlsx");

// Multi-sheet export to an InputStream (great for OSS uploads or email attachments)
InputStream is = FastExcelPlus.export()
    .password("secret2026")
    .sheet("Users", UserDTO.class, userList).sheetAutoMerge(true)
    .sheet("Orders", OrderDTO.class, orderList, s -> s.getExcludes().add("internalNote"))
    .asInputStream();

// Direct download from a Web Controller (compatible with both javax.servlet and jakarta.servlet)
FastExcelWeb.writeTo(
    FastExcelPlus.export(userList)
        .fileName("User List")
        .sheetName("User Info")
        .dataClass(UserDTO.class),
    response
);
```

### Programmatic Import

```java
// 1. Single-sheet import with row-level validation errors
ImportResult<UserDTO> result = FastExcelPlus.read(inputStream, UserDTO.class)
    .password("secret2026")
    .doReadWithResult();

// 2. Streaming batch consumption for large files (persist every 500 rows)
long total = FastExcelPlus.read("/tmp/big.xlsx", OrderDTO.class)
    .doReadBatch(500, batch -> orderMapper.insertBatch(batch));

// 3. Single-pass multi-sheet parsing
FastExcelPlus.readSheets(inputStream)
    .sheet(0, UserDTO.class, r -> saveUsers(r.getData()))
    .sheet("Orders", OrderDTO.class, r -> saveOrders(r.getData()))
    .doRead();
```

## Spring vs. Non-Spring Behavior

- **Spring Boot Environment**: Auto-configuration injects `ExcelConfigProperties`, custom `Converter<?>` beans, `WriterBuilderEnhancer`, and `I18nHeaderCellWriteHandler` into the default `ExcelExportEngine` and `ExcelImportEngine`, so calling `FastExcelPlus` automatically benefits from all Spring-managed beans.
- **Non-Spring Environment**: Zero initialization required—`FastExcelPlus` automatically falls back to default engine instances out of the box, or you can explicitly override them via `.engine(customEngine)`.
- **In-Memory Round-Trip Verification**: Using `ByteArrayOutputStream` and `byte[]` entry points, you can verify full export-to-import pipelines in unit tests or self-check endpoints. See [In-Memory Round-Trip & Integration Testing](/en/practice/roundtrip-testing).
