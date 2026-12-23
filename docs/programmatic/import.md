---
title: 基础导入与结果校验
outline: [2, 3]
---

# 📥 基础导入与结果校验

`FastExcelPlus.read(...)` 提供与 `@ImportExcel` 完全同源的编程式导入能力，底层由 `ExcelImportEngine` 驱动，支持 `InputStream`、`File`、文件路径字符串与 `byte[]` 四种数据源。

## 1. 四种数据源入口

```java
// 1. 从 InputStream 导入（如 MultipartFile、OSS 下载流）
List<UserDTO> list1 = FastExcelPlus.read(inputStream, UserDTO.class).doRead();

// 2. 从本地 File 导入
List<UserDTO> list2 = FastExcelPlus.read(new File("/tmp/users.xlsx"), UserDTO.class).doRead();

// 3. 从本地文件路径导入
List<UserDTO> list3 = FastExcelPlus.read("/tmp/users.xlsx", UserDTO.class).doRead();

// 4. 从字节数组导入
List<UserDTO> list4 = FastExcelPlus.read(bytes, UserDTO.class).doRead();
```

## 2. 获取完整导入结果与校验错误（`ImportResult<T>`）

使用 `.doReadWithResult()` 可同时拿到**校验通过的合法数据**与**校验失败的行级错误清单**，合法行不会因为个别脏数据而中断解析：

```java
ImportResult<UserDTO> result = FastExcelPlus.read(inputStream, UserDTO.class)
    .sheetNo(0)                 // 指定读取第 1 个 Sheet（也可使用 .sheetName("用户")）
    .headRowNumber(1)           // 自定义表头行数
    .ignoreEmptyRow(true)       // 跳过空行（默认 true）
    .doReadWithResult();

List<UserDTO> validUsers = result.getData();
int successCount = result.getSuccessCount();

if (result.hasErrors()) {
    log.warn("共发现 {} 行校验失败", result.getErrorCount());
    for (ErrorMessage error : result.getErrors()) {
        // 包含行号 error.getLineNum() 及字段级详细错误列表
        log.warn("第 {} 行错误: {}", error.getLineNum(), error.getErrors());
    }
}
```

## 3. 读取加密 Excel

如果上传或下载的 Excel 文件带有密码保护，链式调用 `.password(...)` 即可自动解密读取：

```java
List<OrderDTO> orders = FastExcelPlus.read(encryptedStream, OrderDTO.class)
    .password("secret2026")
    .doRead();
```

## 4. 配合跨字段校验、图片读取与进度回调

```java
ImportResult<OrderDTO> result = FastExcelPlus.read(inputStream, OrderDTO.class)
    // 切换为跨字段组合校验监听器（支持 10 种跨字段注解）
    .readListener(new CrossFieldValidationListener())
    // 图片读取模式：AUTO（默认）/ DRAWING / BASE64
    .imageReadMode(ImportExcel.ImageReadMode.AUTO)
    // 自定义转换器实例
    .converter(new CustomStatusConverter())
    // 导入进度回调（支持普通读取与 @FlattenList 聚合读取）
    .progressListener(myImportProgressListener, 100)
    .doReadWithResult();
```

::: tip 自动识别实体增强注解
无需手动注册额外监听器，编程式导入会自动识别实体类（含父类继承字段）上的：
- `@ExcelImage`（Drawing 坐标提取 + Base64 混合读取）
- `@FlattenList`（多行主子表聚合还原）
- `@NestedProperty`（嵌套子对象自动实例化回填）
- `@ExcelLine`（行号自动回填）
- JSR-380 单字段校验注解（`@NotBlank`、`@Email`、`@Min` 等）
:::

## 5. `ImportResult<T>` API 速查

| 方法 | 返回类型 | 说明 |
| :--- | :--- | :--- |
| `getData()` | `List<T>` | 校验通过的实体列表 |
| `getErrors()` | `List<ErrorMessage>` | 校验失败的行错误信息列表 |
| `hasErrors()` | `boolean` | 是否存在校验失败行 |
| `getSuccessCount()` | `int` | 成功解析的条数 |
| `getErrorCount()` | `int` | 校验失败的行数 |
