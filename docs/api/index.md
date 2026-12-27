---
title: 编程式接口总览
outline: [2, 3]
---

# ⚡ 编程式接口总览

从 **v2.1.0** 开始，`fast-excel-plus` 将底层读写逻辑彻底重构为与注解模式同源的双引擎架构：

- **声明式接口（`@ExportExcel` / `@ImportExcel`）**：适合 Spring MVC Controller 层，一行注解搞定下载与上传绑定。
- **编程式接口（`FastExcelPlus` / `FastExcelWeb`）**：适合 Service 层、定时任务、MQ 消费、OSS 上传、大文件分批落库以及非 Spring 应用，**核心类零 Servlet 依赖**；Web 下载工具 `FastExcelWeb` 通过 `ServletBridge` 同时兼容 Spring Boot 2.x（`javax.servlet`）与 Spring Boot 3.x / 4.x（`jakarta.servlet`）。

## 编程式模块导航

| 模块文档 | 核心入口 | 适用场景 |
| :--- | :--- | :--- |
| [📤 单 / 多 Sheet 与流式导出](/programmatic/export) | `FastExcelPlus.export()` / `.fill()` | 单/多 Sheet、模板填充、加密、特殊路径自动路由，写出至文件 / 流 / `InputStream` |
| [🌐 Web 响应导出 (FastExcelWeb)](/programmatic/web-export) | `FastExcelWeb.writeTo()` / `.export()` | 动态构建条件后写出 `HttpServletResponse`（基于 `ServletBridge` 原生兼容 SB2 / SB3 / SB4） |
| [🎨 水印、图表、进度与扩展](/programmatic/export-advanced) | `.watermark()` / `.chart()` / `.writeHandler()` | 水印、多图表、进度回调，直接传入自定义处理器与转换器实例 |
| [📥 基础导入与结果校验](/programmatic/import) | `FastExcelPlus.read()` | 流/文件/字节数组与加密读取，通过 `ImportResult` 获取行级与字段级校验错误 |
| [🌊 大文件分批与多 Sheet 导入](/programmatic/batch-and-multi-sheet) | `.doReadBatch()` / `readSheets()` | 百万行大文件分批防 OOM 消费、多 Sheet 一次解析 |
| [🔁 内存闭环自检与集成测试](/practice/roundtrip-testing) | `export().writeTo()` + `read()` / `readSheets()` | 零文件落盘完成加密多 Sheet、分批流式导入、嵌入图片防串图等自动化回归验证 |

---

## 30 秒快速上手

### 编程式导出示例

```java
// 单 Sheet 写到文件
FastExcelPlus.export(userList)
    .sheetName("用户信息")
    .onlyExcelProperty(true)
    .writeToFile("/tmp/users.xlsx");

// 多 Sheet 导出为 InputStream（适合上传 OSS / 邮件附件）
InputStream is = FastExcelPlus.export()
    .password("secret2026")
    .sheet("用户", UserDTO.class, userList).sheetAutoMerge(true)
    .sheet("订单", OrderDTO.class, orderList, s -> s.getExcludes().add("internalNote"))
    .asInputStream();

// Web Controller 直接下载（兼容 javax.servlet 与 jakarta.servlet）
FastExcelWeb.writeTo(
    FastExcelPlus.export(userList)
        .fileName("用户列表")
        .sheetName("用户信息")
        .dataClass(UserDTO.class),
    response
);
```

### 编程式导入示例

```java
// 1. 单 Sheet 导入并获取行级校验错误
ImportResult<UserDTO> result = FastExcelPlus.read(inputStream, UserDTO.class)
    .password("secret2026")
    .doReadWithResult();

// 2. 大文件分批流式消费（每 500 条落库）
long total = FastExcelPlus.read("/tmp/big.xlsx", OrderDTO.class)
    .doReadBatch(500, batch -> orderMapper.insertBatch(batch));

// 3. 多 Sheet 一次解析
FastExcelPlus.readSheets(inputStream)
    .sheet(0, UserDTO.class, r -> saveUsers(r.getData()))
    .sheet("订单", OrderDTO.class, r -> saveOrders(r.getData()))
    .doRead();
```

## Spring 与非 Spring 环境行为

- **Spring Boot 环境**：自动配置会将容器内的 `ExcelConfigProperties`、自定义 `Converter<?>` Bean、`WriterBuilderEnhancer`、`I18nHeaderCellWriteHandler` 注入默认的 `ExcelExportEngine` 与 `ExcelImportEngine`，调用 `FastExcelPlus` 即可自动享用全部容器能力。
- **非 Spring 环境**：无需任何初始化代码，`FastExcelPlus` 自动降级创建默认引擎实例，开箱即用；也可通过 `.engine(customEngine)` 显式覆盖。
- **内存闭环验证**：借助 `ByteArrayOutputStream` 与 `byte[]` 读写入口，可在单元测试或自检接口中完成导出到导入的全链路校验，详见 [内存闭环自检与集成测试](/practice/roundtrip-testing)。
