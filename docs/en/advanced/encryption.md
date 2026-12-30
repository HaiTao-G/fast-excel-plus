---
title: Excel Encryption
outline: [2, 3]
---

# Excel Encryption

`fast-excel-plus` supports setting an open password on exported Excel files and automatically decrypting them on import when the password is provided. It also provides the `ExcelEncryptionUtil` utility class for `STANDARD` / `AGILE` (AES) encryption, decryption, and encryption status detection on existing `.xlsx` files or streams.

## Method 1: Annotation-Based Export Encryption

Set the `password` attribute directly on the `@ExportExcel` annotation (see `AdvancedExportController#encryptedExport`):

```java
@GetMapping("/api/export/advanced/encrypted")
@ExportExcel(
    name = "Encrypted-File-Password-password123",
    sheets = @Sheet(sheetName = "Sensitive Data"),
    password = "password123"
)
public List<SensitiveUserDTO> encryptedExport(@RequestParam(defaultValue = "20") int count) {
    return testDataService.generateSensitiveUsers(count);
}
```

## Method 2: Programmatic Encrypted Export and Import

Pass the export password dynamically via `.password(...)` on `FastExcelPlus.export(...)` (e.g., derived from the logged-in user's employee ID). On import, call `.password(...)` on `FastExcelPlus.read(...)` or `FastExcelPlus.readSheets(...)` to decrypt:

```java
// 1. Programmatic encrypted export (see ProgrammaticExportController#encryptedExport)
FastExcelWeb.writeTo(
    FastExcelPlus.export(users)
        .fileName("Programmatic Encrypted Report")
        .sheetName("Confidential Data")
        .dataClass(UserDTO.class)
        .password("secret-2026"),
    response
);

// 2. Programmatic decrypted import (single sheet)
ImportResult<UserDTO> result = FastExcelPlus.read(inputStream, UserDTO.class)
    .password("secret-2026")
    .doReadWithResult();

// 3. Programmatic decrypted import (multiple sheets)
FastExcelPlus.readSheets(inputStream)
    .password("secret-2026")
    .sheet("Users", UserDTO.class, r -> saveUsers(r.getData()))
    .sheet("Products", ProductDTO.class, r -> saveProducts(r.getData()))
    .doRead();
```

## Method 3: Advanced Encryption/Decryption with `ExcelEncryptionUtil`

For already generated `.xlsx` files or streams, use `ExcelEncryptionUtil` with `ExcelEncryptionUtil.EncryptionAlgorithm.AGILE` (AES strong encryption, Excel 2010+) or `STANDARD` (standard encryption, compatible with all versions):

```java
// 1. Encrypt to a target file using the AGILE algorithm
ExcelEncryptionUtil.encryptFile(
    sourceFile,
    encryptedFile,
    password,
    ExcelEncryptionUtil.EncryptionAlgorithm.AGILE
);

// 2. Check whether a file is encrypted
boolean encrypted = ExcelEncryptionUtil.isEncrypted(encryptedFile);

// 3. Decrypt to a target file
ExcelEncryptionUtil.decryptFile(encryptedFile, decryptedFile, password);

// 4. Encrypt a stream directly
ExcelEncryptionUtil.encryptStream(
    inputStream,
    outputStream,
    password,
    ExcelEncryptionUtil.EncryptionAlgorithm.AGILE
);
```

## `ExcelEncryptionUtil` Methods and Algorithms

- **Encryption Algorithm Enum `ExcelEncryptionUtil.EncryptionAlgorithm`**:
  - `STANDARD`: Standard encryption, compatible with all Excel versions
  - `AGILE`: AES Agile encryption (Excel 2010+, stronger security)

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `encryptFile(File sourceFile, String password, EncryptionAlgorithm algorithm)` | Encrypts the source file and returns the generated temporary encrypted file | `File` | — |
| `encryptFile(File sourceFile, File targetFile, String password, EncryptionAlgorithm algorithm)` | Encrypts the source file and writes it to the specified target file | `void` | — |
| `encryptStream(InputStream inputStream, OutputStream outputStream, String password, EncryptionAlgorithm algorithm)` | Reads from the input stream and writes encrypted content to the output stream | `void` | — |
| `decryptFile(File encryptedFile, String password)` | Decrypts the file and returns the generated temporary plaintext file | `File` | — |
| `decryptFile(File encryptedFile, File targetFile, String password)` | Decrypts the file and writes it to the specified target file (throws an exception if the password is incorrect) | `void` | — |
| `isEncrypted(File file)` | Checks whether the specified Excel file is encrypted | `boolean` | — |

::: warning Security Reminder
Once an Excel file is encrypted, it cannot be recovered if the password is lost. Please store passwords securely and deliver them to recipients through a separate secure channel.
:::
