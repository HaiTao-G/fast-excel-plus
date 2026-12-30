---
title: Data Masking
outline: [2, 3]
---

# Data Masking

When exporting Excel files containing sensitive information such as mobile phone numbers, ID card numbers, bank card numbers, or email addresses, use `@Desensitize` together with `DesensitizeConverter` to automatically mask data on export.

::: warning Important
Data masking **only takes effect during export** (original values are preserved on import), and `@ExcelProperty` on the field **must specify** `converter = DesensitizeConverter.class`.
:::

## Basic Usage

Reference example `SensitiveUserDTO`:

```java
@Data
public class SensitiveUserDTO {

    @ExcelProperty(value = "User ID", index = 0)
    private Long id;

    @ExcelProperty(value = "Name", index = 1, converter = DesensitizeConverter.class)
    @Desensitize(type = DesensitizeType.NAME)
    private String name;

    @ExcelProperty(value = "Mobile Phone", index = 2, converter = DesensitizeConverter.class)
    @Desensitize(type = DesensitizeType.MOBILE_PHONE)
    private String phone;

    @ExcelProperty(value = "ID Card", index = 3, converter = DesensitizeConverter.class)
    @Desensitize(type = DesensitizeType.ID_CARD)
    private String idCard;

    @ExcelProperty(value = "Email", index = 4, converter = DesensitizeConverter.class)
    @Desensitize(type = DesensitizeType.EMAIL)
    private String email;

    @ExcelProperty(value = "Bank Card", index = 5, converter = DesensitizeConverter.class)
    @Desensitize(type = DesensitizeType.BANK_CARD)
    private String bankCard;

    @ExcelProperty(value = "Address", index = 6, converter = DesensitizeConverter.class)
    @Desensitize(type = DesensitizeType.ADDRESS)
    private String address;

    // Custom masking: keep first 2 and last 3 characters, mask with '#'
    @ExcelProperty(value = "Employee No", index = 7, converter = DesensitizeConverter.class)
    @Desensitize(type = DesensitizeType.CUSTOM, prefixKeep = 2, suffixKeep = 3, maskChar = "#")
    private String empNo;
}
```

## Built-in Masking Types (`DesensitizeType`)

| Enum Value | Description | Default Retention Rule | Masked Example |
| :--- | :--- | :--- | :--- |
| `MOBILE_PHONE` | Mobile phone number | Keep first 3 and last 4 digits | `138****1234` |
| `ID_CARD` | ID card number | Keep first 6 and last 4 digits | `110101********1234` |
| `EMAIL` | Email address | Keep first character of local part and domain after `@` | `a***@example.com` |
| `BANK_CARD` | Bank card number | Keep first 6 and last 4 digits | `622202******1234` |
| `NAME` | Personal name | Keep surname; mask given name with `*` | `张*`, `欧阳**` |
| `ADDRESS` | Street address | Keep first 6 characters; mask detailed address with `*` | `北京市海淀区****` |
| `FIXED_PHONE` | Landline phone | Keep first 3 and last 2 digits | `010****12` |
| `CAR_LICENSE` | License plate number | Keep first 2 and last 1 character | `京A****1` |
| `CUSTOM` | Custom rule | Controlled by `prefixKeep` / `suffixKeep` / `maskChar` on `@Desensitize` | Custom |

## `@Desensitize` Attributes

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `type` | Masking type enum (see `DesensitizeType` above) | `DesensitizeType` | Required |
| `prefixKeep` | Number of leading characters to keep (only effective when `type = DesensitizeType.CUSTOM`) | `int` | `3` |
| `suffixKeep` | Number of trailing characters to keep (only effective when `type = DesensitizeType.CUSTOM`) | `int` | `4` |
| `maskChar` | Masking character used to replace sensitive characters | `String` | `"*"` |
| `enabled` | Whether masking is enabled; can be toggled dynamically across environments | `boolean` | `true` |
