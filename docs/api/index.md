# 编程式 API 参考

从 v2.1.0 开始，`fast-excel-plus` 提供了完整的编程式导出 API。通过链式调用（Fluent Builder API），你可以在**非 Spring MVC Web 环境**（如定时任务、后台批处理、消息队列消费者）或者**非 Spring 环境**中轻松使用本框架的所有高级特性。

---

## 🚀 快速上手

编程式 API 的入口是 [FastExcelPlus](file:///e:/idea_project/excel/fast-excel-plus/fast-excel-plus/src/main/java/io/gitee/programmatic/FastExcelPlus.java)。

### 1. 单 Sheet 导出到文件
```java
List<UserDTO> users = userService.list();

FastExcelPlus.export(users)
    .dataClass(UserDTO.class)
    .sheetName("用户信息")
    .writeToFile("/tmp/user_report.xlsx");
```

### 2. 多 Sheet 导出到 Servlet 响应
```java
FastExcelPlus.export()
    .fileName("综合数据报表")
    .sheet("用户列表", UserDTO.class, userList)
    .sheet("订单列表", OrderDTO.class, orderList)
    .writeTo(response);
```

### 3. 获取输入流（常用于 OSS 上传、邮件发送）
```java
InputStream inputStream = FastExcelPlus.export(dataList)
    .sheetName("数据")
    .asInputStream();

// 可以直接上传到阿里云 OSS 或腾讯云 COS
ossClient.putObject("my-bucket", "reports/report.xlsx", inputStream, metadata);
```

---

## 🛠️ API 属性配置说明

`FastExcelPlus.export(...)` 返回 [FastExcelPlusBuilder](file:///e:/idea_project/excel/fast-excel-plus/fast-excel-plus/src/main/java/io/gitee/programmatic/FastExcelPlus.java#L83) 构建器，提供以下配置方法：

### 全局配置 (Global Configuration)
这些配置作用于整个 Excel 工作簿 (Workbook)：

| 方法名 | 参数类型 | 说明 | 对标注解属性 |
| :--- | :--- | :--- | :--- |
| `fileName` | `String` | 导出的文件名称（不含后缀，支持 SpEL） | `@ExportExcel.name` |
| `suffix` | `ExcelTypeEnum` | 导出文件格式（`XLSX` / `XLS`） | `@ExportExcel.suffix` |
| `password` | `String` | 工作簿加密密码（AES-256 加密） | `@ExportExcel.password` |
| `inMemory` | `boolean` | 是否开启内存模式（图表功能强制开启） | `@ExportExcel.inMemory` |
| `template` | `String` | 模板名称（存放于 `excel.template-path` 配置目录下） | `@ExportExcel.template` |
| `templatePath` | `String` | 临时覆盖模板存放目录 | - |
| `include` | `String...` | 全局包含的列属性字段名（白名单） | `@ExportExcel.include` |
| `exclude` | `String...` | 全局排除的列属性字段名（黑名单） | `@ExportExcel.exclude` |
| `onlyExcelProperty`| `boolean` | 是否只导出有 `@ExcelProperty` 注解的字段 | `@ExportExcel.onlyExcelProperty` |
| `autoMerge` | `boolean` | 是否全局开启相同值单元格合并（配合 `@ExcelMerge`） | `@ExportExcel.autoMerge` |
| `i18nHeader` | `boolean` | 是否开启表头国际化支持 | `@ExportExcel.i18nHeader` |
| `headGenerator` | `Class<? extends HeadGenerator>` | 全局自定义表头生成器类 | `@ExportExcel.headGenerator` |
| `writeHandler` | `Class<? extends WriteHandler>...` | 注册自定义拦截处理器（如样式、样式拦截器） | `@ExportExcel.writeHandler` |
| `converter` | `Class<? extends Converter>...` | 注册自定义数据转换器 | `@ExportExcel.converter` |
| `watermark` | `WatermarkConfig` | 配置并启用水印 | `@ExportExcel.watermark` |
| `chart` | `ChartConfig` | 快速添加图表配置（支持多次调用添加多图表） | `@ExportExcel.chart` |

### 单 Sheet 快捷配置 (Single Sheet Configuration)
当使用 `FastExcelPlus.export(data)` 导出单 Sheet 时，可以直接链式配置该 Sheet 的属性：

| 方法名 | 参数类型 | 说明 | 对标注解属性 |
| :--- | :--- | :--- | :--- |
| `sheetName` | `String` | Sheet 的名称 | `@Sheet.sheetName` |
| `sheetNo` | `int` | Sheet 索引号（从 0 开始） | `@Sheet.sheetNo` |
| `dataClass` | `Class<?>` | 数据模型类（如果不指定且 List 不为空，框架将自动推断） | `@Sheet.clazz` |
| `sheetIncludes`| `String...` | 当前 Sheet 包含的列属性字段名 | `@Sheet.includes` |
| `sheetExcludes`| `String...` | 当前 Sheet 排除的列属性字段名 | `@Sheet.excludes` |
| `sheetOnlyExcelProperty` | `boolean` | 当前 Sheet 是否只导出有 `@ExcelProperty` 的字段 | `@Sheet.onlyExcelProperty` |
| `sheetAutoMerge` | `boolean` | 当前 Sheet 是否开启相同值合并 | `@Sheet.autoMerge` |
| `validationStartRow` | `int` | 当前 Sheet 数据验证的起始行 | `@Sheet.validationStartRow` |
| `validationEndRow` | `int` | 当前 Sheet 数据验证的结束行 | `@Sheet.validationEndRow` |
| `sheetHeadGenerator` | `Class<? extends HeadGenerator>` | 当前 Sheet 的自定义表头生成器类 | `@Sheet.headGenerateClass` |

### 多 Sheet 配置 (Multi-Sheet Configuration)
使用无参的 `FastExcelPlus.export()` 时，需要通过追加 Sheet 的方式加入数据：

| 方法名 | 参数类型 | 说明 |
| :--- | :--- | :--- |
| `sheet` | `String name, Class<?> dataClass, List<?> data` | 快速追加一个带指定数据和类型的 Sheet |
| `sheet` | `SheetConfig` | 追加一个已配置好的复杂 `SheetConfig` 对象 |

---

## 💾 终端输出方法 (Terminal Methods)

配置完成后，必须调用以下终端方法之一来执行实际的导出并释放流资源：

```java
// 1. 写入至原生 OutputStream
void writeTo(OutputStream outputStream)

// 2. 写入至 Servlet 响应（会自动进行 URL 文件名编码并设置 Http Header）
void writeTo(HttpServletResponse response)

// 3. 直接写入到指定本地路径的文件中
void writeToFile(String filePath)

// 4. 生成 InputStream 读取数据（适合异步上传/网络发送）
InputStream asInputStream()
```

---

## 🧩 实体类注解自动兼容

编程式 API 具备与注解模式**完全一致的底层解析引擎**。只要你在实体类上使用了以下高级增强注解，编程式导出依然会自动处理：

- **数据校验** (`@ExcelValidation`)
- **条件样式** (`@ConditionalStyle` / `@ConditionalFormat`)
- **图片嵌入** (`@ExcelImage`)
- **行号自动填充** (`@ExcelLine`)
- **动态列展开** (`@DynamicHeaders`)
- **属性/集合扁平化** (`@FlattenList` / `@FlattenProperty`)
- **多 Sheet 关联导出** (`@RelatedSheet`)
