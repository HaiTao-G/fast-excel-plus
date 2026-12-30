---
title: Dictionary Conversion
outline: [2, 3]
---

# Dictionary Conversion

Use the `@ExcelDict` annotation with `DictConverter` to automatically perform bidirectional conversion between database dictionary values and Excel display labels (supporting both single values and delimiter-separated multi-value conversions):

- **On export**: Converts dictionary values to display labels (e.g., `0` -> `Female`, `1` -> `Male`; multi-value `"1,2"` -> `"Male,Unknown"`).
- **On import**: Converts display labels back to dictionary values (e.g., `Female` -> `0`, `Male` -> `1`).

::: tip Auto-Activation (v2.2.0+)
When importing or exporting via `@ExportExcel`, `@ImportExcel`, or `FastExcelPlus`, simply annotating a field with `@ExcelDict` **takes effect automatically without manually specifying** `converter = DictConverter.class` (the legacy explicit syntax remains 100% compatible; when calling native `FastExcel` directly, you can specify `converter = ExcelMappingConverter.class` or `DictConverter.class`). Your application only needs to provide a Spring Bean implementing the `DictService` interface.

If your data comes from Java enums, fixed key-value constants, or a per-query dynamic `Map`, consider the lighter-weight [Enum & Map Bidirectional Mapping (`@ExcelEnum` / `@ExcelMap`)](/en/advanced/enum-map-mapping).
:::

## 1. Implement `DictService`

Implement `io.gitee.service.DictService` and register it as a Spring Bean (see `DictServiceImpl`):

```java
@Service
public class DictServiceImpl implements DictService {

    private static final Map<String, Map<String, String>> DICT_DATA = new HashMap<>();

    static {
        Map<String, String> sexDict = new HashMap<>();
        sexDict.put("0", "Female");
        sexDict.put("1", "Male");
        sexDict.put("2", "Unknown");
        DICT_DATA.put("sys_user_sex", sexDict);

        Map<String, String> statusDict = new HashMap<>();
        statusDict.put("0", "Active");
        statusDict.put("1", "Disabled");
        statusDict.put("2", "Locked");
        DICT_DATA.put("sys_user_status", statusDict);
    }

    @Override
    public String getLabel(String dictType, String dictValue) {
        Map<String, String> dict = DICT_DATA.get(dictType);
        return dict != null ? dict.get(dictValue) : dictValue;
    }

    @Override
    public String getValue(String dictType, String dictLabel) {
        Map<String, String> dict = DICT_DATA.get(dictType);
        if (dict != null) {
            for (Map.Entry<String, String> entry : dict.entrySet()) {
                if (entry.getValue().equals(dictLabel)) {
                    return entry.getKey();
                }
            }
        }
        return dictLabel;
    }
}
```

## 2. Annotate Entity with `@ExcelDict` and `DictConverter`

Reference example `DictExampleDTO`:

```java
@Data
public class DictExampleDTO {

    @ExcelProperty(value = "User ID", index = 0)
    private Long id;

    @ExcelProperty(value = "Username", index = 1)
    private String username;

    /**
     * On export: 0 -> Female, 1 -> Male, 2 -> Unknown (auto-activated without specifying converter)
     * On import: Female -> 0, Male -> 1, Unknown -> 2
     */
    @ExcelProperty(value = "Gender", index = 2)
    @ExcelDict(dictType = "sys_user_sex")
    private String sex;

    /**
     * On export: 0 -> Active, 1 -> Disabled, 2 -> Locked (explicit DictConverter still supported)
     * On import: Active -> 0, Disabled -> 1, Locked -> 2
     */
    @ExcelProperty(value = "Status", index = 3, converter = DictConverter.class)
    @ExcelDict(dictType = "sys_user_status")
    private String status;

    @ExcelProperty(value = "Department", index = 4)
    private String department;
}
```

## 3. Bidirectional Export and Import Example

Reference `DictExampleController`:

```java
@RestController
@RequestMapping("/api/dict")
public class DictExampleController {

    // Export: database values (0/1/2) are automatically converted to Excel labels (Female/Male/Unknown)
    @GetMapping("/export")
    @ExportExcel(
        name = "Dict-Conversion-Example",
        sheets = @Sheet(sheetName = "User Info")
    )
    public List<DictExampleDTO> exportDictExample() {
        DictExampleDTO dto = new DictExampleDTO();
        dto.setId(1L);
        dto.setUsername("Alice");
        dto.setSex("0");     // Displayed in Excel as: Female
        dto.setStatus("0");  // Displayed in Excel as: Active
        return Collections.singletonList(dto);
    }

    // Import: Excel labels (Female/Male/Unknown) are automatically converted back to database values (0/1/2)
    @PostMapping("/import")
    public ResponseEntity<?> importDictExample(@ImportExcel List<DictExampleDTO> users) {
        // sex and status in users are automatically converted to "0" / "1" / "2"
        return ResponseEntity.ok(users);
    }
}
```

## `@ExcelDict` Attributes

| API | Description | Type | Default |
| :--- | :--- | :--- | :--- |
| `dictType` | Dictionary type identifier (e.g., `sys_user_sex`, `sys_user_status`) | `String` | Required |
| `separator` | Delimiter for multi-value dictionaries (e.g., converting between `"1,2"` and `"Male,Unknown"`) | `String` | `","` |
| `onUnmatched` | Strategy when no dictionary entry matches (`KEEP_ORIGINAL` / `NULL` / `DEFAULT_VALUE` / `THROW_EXCEPTION`) | `UnmatchedStrategy` | `KEEP_ORIGINAL` |
| `defaultValue` | Default value used when `onUnmatched = DEFAULT_VALUE` | `String` | `""` |
| `readConverterExp` | Conversion direction flag when reading | `boolean` | `true` |

::: tip Note
If no `DictService` Bean is configured, `DictConverter` logs a warning and returns the field value unchanged without interrupting the import/export flow.
:::
