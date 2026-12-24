---
title: Excel 加密
outline: [2, 3]
---

# Excel 加密

`fast-excel-plus` 支持为导出的 Excel 文件设置打开密码，并在导入时传入对应密码自动解密，同时提供 `ExcelEncryptionUtil` 工具类用于对已有 `.xlsx` 文件或流进行 `STANDARD` / `AGILE`（AES）加解密与加密状态检测。

## 方式一：注解式导出加密

直接在 `@ExportExcel` 注解中设置 `password` 属性（参考 `AdvancedExportController#encryptedExport`）：

```java
@GetMapping("/api/export/advanced/encrypted")
@ExportExcel(
    name = "加密文件-密码password123",
    sheets = @Sheet(sheetName = "敏感数据"),
    password = "password123"
)
public List<SensitiveUserDTO> encryptedExport(@RequestParam(defaultValue = "20") int count) {
    return testDataService.generateSensitiveUsers(count);
}
```

## 方式二：编程式导出与导入加密文件

通过 `FastExcelPlus.export(...)` 的 `.password(...)` 动态传入导出密码（如按当前登录员工工号生成），导入时在 `FastExcelPlus.read(...)` 或 `FastExcelPlus.readSheets(...)` 中调用 `.password(...)` 解密：

```java
// 1. 编程式加密导出（参考 ProgrammaticExportController#encryptedExport）
FastExcelWeb.writeTo(
    FastExcelPlus.export(users)
        .fileName("编程式加密报表")
        .sheetName("机密数据")
        .dataClass(UserDTO.class)
        .password("secret-2026"),
    response
);

// 2. 编程式解密导入（单 Sheet）
ImportResult<UserDTO> result = FastExcelPlus.read(inputStream, UserDTO.class)
    .password("secret-2026")
    .doReadWithResult();

// 3. 编程式解密导入（多 Sheet）
FastExcelPlus.readSheets(inputStream)
    .password("secret-2026")
    .sheet("用户", UserDTO.class, r -> saveUsers(r.getData()))
    .sheet("产品", ProductDTO.class, r -> saveProducts(r.getData()))
    .doRead();
```

## 方式三：使用 `ExcelEncryptionUtil` 进行高级加解密

对于已生成的 `.xlsx` 文件或流，可使用 `ExcelEncryptionUtil` 指定 `ExcelEncryption.EncryptionAlgorithm.AGILE`（AES 强加密，Excel 2010+）或 `STANDARD`（标准加密，兼容所有版本），参考 `AdvancedExportController#encryptedAdvancedExport`：

```java
// 1. 使用 AGILE 算法加密到目标文件
ExcelEncryptionUtil.encryptFile(
    sourceFile,
    encryptedFile,
    password,
    ExcelEncryption.EncryptionAlgorithm.AGILE
);

// 2. 校验文件是否已加密
boolean encrypted = ExcelEncryptionUtil.isEncrypted(encryptedFile);

// 3. 解密到目标文件
ExcelEncryptionUtil.decryptFile(encryptedFile, decryptedFile, password);

// 4. 直接对流进行加密
ExcelEncryptionUtil.encryptStream(
    inputStream,
    outputStream,
    password,
    ExcelEncryption.EncryptionAlgorithm.AGILE
);
```

## `@ExcelEncryption` 属性说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `password` | 加密密码（支持 SpEL 表达式，如 `${excel.password}`） | `String` | 必填 |
| `enabled` | 是否启用加密 | `boolean` | `true` |
| `algorithm` | 加密算法：`STANDARD`（标准加密，兼容全部 Excel 版本）、`AGILE`（AES 加密，Excel 2010+ 更安全） | `ExcelEncryption.EncryptionAlgorithm` | `EncryptionAlgorithm.STANDARD` |

## `ExcelEncryptionUtil` 方法说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `encryptFile(File sourceFile, String password, EncryptionAlgorithm algorithm)` | 加密源文件并返回生成的临时加密文件 | `File` | — |
| `encryptFile(File sourceFile, File targetFile, String password, EncryptionAlgorithm algorithm)` | 加密源文件并写入指定目标文件 | `void` | — |
| `encryptStream(InputStream inputStream, OutputStream outputStream, String password, EncryptionAlgorithm algorithm)` | 读取输入流并将加密后的内容写入输出流 | `void` | — |
| `decryptFile(File encryptedFile, String password)` | 解密文件并返回生成的临时明文文件 | `File` | — |
| `decryptFile(File encryptedFile, File targetFile, String password)` | 解密文件并写入指定目标文件（密码错误抛出异常） | `void` | — |
| `isEncrypted(File file)` | 检测指定 Excel 文件是否已加密 | `boolean` | — |

::: warning 安全提醒
Excel 文件加密后若密码丢失将无法恢复，请妥善保管密码并通过独立安全通道告知下载用户。
:::
