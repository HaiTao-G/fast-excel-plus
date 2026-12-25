---
title: 字典转换
outline: [2, 3]
---

# 字典转换

通过 `@ExcelDict` 注解与 `DictConverter` 转换器，实现数据库字典值与 Excel 显示标签之间的双向自动转换（支持单值及带分隔符的多值转换）：

- **导出时**：将字典值转换为字典标签（如 `0` -> `女`，`1` -> `男`；多值 `"1,2"` -> `"男,未知"`）。
- **导入时**：将字典标签反向转换为字典值（如 `女` -> `0`，`男` -> `1`）。

::: tip 自动生效说明（v2.2.0+）
通过 `@ExportExcel`、`@ImportExcel` 或 `FastExcelPlus` 导入导出时，只需标注 `@ExcelDict` 即可**自动生效，无需再手写** `converter = DictConverter.class`（历史显式写法仍 100% 兼容，直调原生 `FastExcel` 时可指定 `converter = ExcelMappingConverter.class` 或 `DictConverter.class`）。应用中只需提供一个实现 `DictService` 接口的 Spring Bean。

若你的数据来自 Java 枚举、固定键值常量或单次查询的动态 `Map`，推荐使用更轻量的 [枚举与 Map 双向映射 (`@ExcelEnum` / `@ExcelMap`)](/advanced/enum-map-mapping)。
:::

## 1. 实现 `DictService`

实现 `io.gitee.service.DictService` 并注册为 Spring Bean（参考 `DictServiceImpl`）：

```java
@Service
public class DictServiceImpl implements DictService {

    private static final Map<String, Map<String, String>> DICT_DATA = new HashMap<>();

    static {
        Map<String, String> sexDict = new HashMap<>();
        sexDict.put("0", "女");
        sexDict.put("1", "男");
        sexDict.put("2", "未知");
        DICT_DATA.put("sys_user_sex", sexDict);

        Map<String, String> statusDict = new HashMap<>();
        statusDict.put("0", "正常");
        statusDict.put("1", "禁用");
        statusDict.put("2", "锁定");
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

## 2. 实体类标注 `@ExcelDict` 与 `DictConverter`

参考示例 `DictExampleDTO`：

```java
@Data
public class DictExampleDTO {

    @ExcelProperty(value = "用户ID", index = 0)
    private Long id;

    @ExcelProperty(value = "用户名", index = 1)
    private String username;

    /**
     * 导出时: 0 -> 女, 1 -> 男, 2 -> 未知（免写 converter 自动生效）
     * 导入时: 女 -> 0, 男 -> 1, 未知 -> 2
     */
    @ExcelProperty(value = "性别", index = 2)
    @ExcelDict(dictType = "sys_user_sex")
    private String sex;

    /**
     * 导出时: 0 -> 正常, 1 -> 禁用, 2 -> 锁定（兼容显式指定 DictConverter）
     * 导入时: 正常 -> 0, 禁用 -> 1, 锁定 -> 2
     */
    @ExcelProperty(value = "状态", index = 3, converter = DictConverter.class)
    @ExcelDict(dictType = "sys_user_status")
    private String status;

    @ExcelProperty(value = "部门", index = 4)
    private String department;
}
```

## 3. 导出与导入双向示例

参考 `DictExampleController`：

```java
@RestController
@RequestMapping("/api/dict")
public class DictExampleController {

    // 导出：数据库值 (0/1/2) 自动转为 Excel 标签 (女/男/未知)
    @GetMapping("/export")
    @ExportExcel(
        name = "字典转换示例",
        sheets = @Sheet(sheetName = "用户信息")
    )
    public List<DictExampleDTO> exportDictExample() {
        DictExampleDTO dto = new DictExampleDTO();
        dto.setId(1L);
        dto.setUsername("张小花");
        dto.setSex("0");     // Excel 中显示：女
        dto.setStatus("0");  // Excel 中显示：正常
        return Collections.singletonList(dto);
    }

    // 导入：Excel 标签 (女/男/未知) 自动转回数据库值 (0/1/2)
    @PostMapping("/import")
    public ResponseEntity<?> importDictExample(@ImportExcel List<DictExampleDTO> users) {
        // users 中的 sex 和 status 已自动转换为 "0" / "1" / "2"
        return ResponseEntity.ok(users);
    }
}
```

## `@ExcelDict` 属性说明

| API | 作用 | 类型 | 默认值 |
| :--- | :--- | :--- | :--- |
| `dictType` | 字典类型标识（如 `sys_user_sex`、`sys_user_status`） | `String` | 必填 |
| `separator` | 多值字典分隔符（如 `"1,2"` 与 `"男,未知"` 互转时使用的分隔符） | `String` | `","` |
| `onUnmatched` | 未匹配到字典项时的处理策略（`KEEP_ORIGINAL` / `NULL` / `DEFAULT_VALUE` / `THROW_EXCEPTION`） | `UnmatchedStrategy` | `KEEP_ORIGINAL` |
| `defaultValue` | 当 `onUnmatched = DEFAULT_VALUE` 时使用的默认值 | `String` | `""` |
| `readConverterExp` | 读取时的转换方向标志 | `boolean` | `true` |

::: tip 说明
若未配置 `DictService` Bean，`DictConverter` 会记录警告日志并原样返回字段值，不会中断导入导出流程。
:::
