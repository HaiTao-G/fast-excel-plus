---
title: 单 / 多 Sheet 与流式导出
outline: [2, 3]
---

# 📤 单 / 多 Sheet 与流式导出

`FastExcelPlus.export(...)` 是编程式导出的统一链式入口，底层由 `ExcelExportEngine` 驱动，**完全不依赖 Servlet API 与 Spring MVC**，适用于 Service 层、定时任务、MQ 消费者、批处理作业以及非 Spring 应用。

::: tip 流管理策略
编程式导出默认 `autoCloseStream(false)`，写入完成后**不会自动关闭外部传入的 `OutputStream`**（方便向 `ZipOutputStream` 等复用流继续写入）。使用 `writeToFile(path)` 时内部会自动关闭文件流。
:::

## 1. 单 Sheet 导出

### 写入本地文件或任意输出流

```java
List<UserDTO> users = userService.list();

// 1. 写入本地文件
FastExcelPlus.export(users)
    .dataClass(UserDTO.class) // 非空列表可自动推断；空列表建议显式指定以输出表头
    .sheetName("用户信息")
    .writeToFile("/tmp/user_report.xlsx");

// 2. 写入任意 OutputStream
try (OutputStream out = new FileOutputStream("/tmp/out.xlsx")) {
    FastExcelPlus.export(users)
        .sheetName("用户信息")
        .writeTo(out);
}
```

### 导出为 `InputStream`（适合上传 OSS / COS、邮件附件）

```java
InputStream inputStream = FastExcelPlus.export(users)
    .sheetName("月度报表")
    .asInputStream();

ossClient.putObject("my-bucket", "reports/monthly.xlsx", inputStream, metadata);
```

## 2. 多 Sheet 导出

通过 `FastExcelPlus.export()` 无参入口连续追加 `.sheet(...)`。追加后紧跟的 `.sheetAutoMerge()`、`.sheetIncludes()`、`.sheetExcludes()` 等方法会自动作用于**当前刚添加的 Sheet**，也支持直接传入 Lambda 定制器：

```java
FastExcelPlus.export()
    .fileName("综合运营报表")
    // 方式一：紧跟快捷方法配置当前 Sheet
    .sheet("用户列表", UserDTO.class, userList)
        .sheetAutoMerge(true)
        .sheetOnlyExcelProperty(true)
    // 方式二：通过 Consumer<SheetConfig> 精细配置
    .sheet("订单列表", OrderDTO.class, orderList, sheet -> {
        sheet.getExcludes().add("internalNote");
        sheet.setValidationStartRow(1);
        sheet.setValidationEndRow(1000);
    })
    // 方式三：直接传入 SheetConfig 对象
    .sheet(new SheetConfig()
        .setSheetName("汇总")
        .setDataClass(SummaryDTO.class)
        .setData(summaryList))
    .writeToFile("/tmp/report.xlsx");
```

## 3. 字段过滤与工作簿加密

`onlyExcelProperty(true)` 与 `sheetExcludes(...)` 可安全组合使用（引擎自动合并排除字段集合，互不覆盖）：

```java
FastExcelPlus.export(users)
    .sheetName("精简导出")
    .suffix(ExcelTypeEnum.XLSX)
    .password("secret2026")          // 工作簿打开密码
    .onlyExcelProperty(true)         // 仅导出标注了 @ExcelProperty 的字段（支持父类继承）
    .sheetExcludes("phone", "email") // 额外排除指定字段
    .writeTo(outputStream);
```

## 4. 模板填充导出

通过 `FastExcelPlus.fill(...)` 快速进入模板填充模式，可用 `.templatePath(...)` 覆盖全局 `excel.template-path`：

```java
FastExcelPlus.fill(orderItems)
    .template("order-template.xlsx")
    .templatePath("templates/excel") // 默认读取 classpath:excel/
    .writeToFile("/tmp/order_filled.xlsx");
```

## 5. 常用导出配置速查

| 方法 | 参数 | 说明 |
| :--- | :--- | :--- |
| `fileName` | `String` | 导出文件名（不含后缀，配合 `FastExcelWeb` 使用） |
| `suffix` | `ExcelTypeEnum` | `XLSX`（默认）或 `XLS` |
| `password` | `String` | 工作簿加密密码 |
| `inMemory` | `boolean` | 内存模式（开启图表/水印/批注时自动强制启用） |
| `autoCloseStream` | `boolean` | 是否自动关闭目标流（编程式默认 `false`） |
| `template` / `templatePath` | `String` | 模板文件名与 classpath 根目录 |
| `include` / `exclude` | `String...` | 全局包含 / 排除字段 |
| `onlyExcelProperty` | `boolean` | 全局仅导出 `@ExcelProperty` 字段 |
| `autoMerge` | `boolean` | 全局启用同值合并（配合 `@ExcelMerge`） |
| `i18nHeader` | `boolean` | 开启表头国际化（需容器存在 `MessageSource`） |
| `sheet(...)` | `(name, clazz, data [, customizer])` | 追加多 Sheet |
| `writeTo` / `writeToFile` / `asInputStream` | - | 三大终端输出方法 |
