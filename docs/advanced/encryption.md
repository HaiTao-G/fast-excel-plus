# Excel 加密

`fast-excel-plus` 支持为导出的 Excel 文件设置打开密码，防止敏感业务报表被未授权人员查看。

## 方式一：注解式导出加密

直接在 `@ExportExcel` 注解中设置 `password` 属性即可：

```java
@GetMapping("/export-encrypted")
@ExportExcel(
    name = "机密财务报表",
    password = "mySecretPassword",
    sheets = @Sheet(sheetName = "财务数据")
)
public List<FinanceDTO> exportEncrypted() {
    return financeService.findAll();
}
```

## 方式二：编程式导出加密

通过 `FastExcelPlus.export(...)` 的 `.password(...)` 方法动态传入密码（例如根据当前登录用户动态生成密码）：

```java
FastExcelPlus.export(financeList)
    .sheetName("财务数据")
    .password(currentUser.getEmployeeCode())
    .writeToFile("/tmp/finance_encrypted.xlsx");
```

## 方式三：使用 `ExcelEncryptionUtil` 对已有文件加密/解密

对于已经生成好的 `.xlsx` 文件，可以使用内置的 `ExcelEncryptionUtil`（支持 `AGILE` AES-256 与 `STANDARD` 加密模式）：

```java
// 使用 AES-256 (AGILE) 加密本地文件
ExcelEncryptionUtil.encryptFile(
    new File("/tmp/plain.xlsx"),
    new File("/tmp/encrypted.xlsx"),
    "mySecretPassword"
);

// 解密文件
ExcelEncryptionUtil.decryptFile(
    new File("/tmp/encrypted.xlsx"),
    new File("/tmp/decrypted.xlsx"),
    "mySecretPassword"
);
```

::: warning 安全提醒
Excel 加密采用强加密算法，密码一旦丢失无法恢复，请妥善管理密码或通过安全通道告知下载用户。
:::
