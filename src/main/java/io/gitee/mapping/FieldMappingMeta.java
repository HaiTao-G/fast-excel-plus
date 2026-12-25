package io.gitee.mapping;

import io.gitee.annotation.ExcelDict;
import io.gitee.annotation.ExcelEnum;
import io.gitee.annotation.ExcelMap;
import io.gitee.convert.DictConverter;
import io.gitee.enums.UnmatchedStrategy;
import io.gitee.service.DictService;
import lombok.extern.slf4j.Slf4j;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 单个字段的映射元数据与双向转换执行器
 * <p>
 * 统一处理 {@link ExcelEnum}、{@link ExcelMap}、{@link ExcelDict} 以及实现 {@link ExcelEnumValue} 的枚举字段。
 * </p>
 *
 * @author HaiTao_G
 * @since 2.2.0
 */
@Slf4j
public final class FieldMappingMeta {

    public enum Kind {
        ENUM,
        STATIC_MAP,
        DYNAMIC_MAP,
        DICT
    }

    private final Field field;
    private final Kind kind;
    private final BiMapping staticMapping;
    private final String dynamicKey;
    private final Class<? extends ExcelMappingProvider> providerClass;
    private final String dictType;
    private final String separator;
    private final UnmatchedStrategy onUnmatched;
    private final String defaultValue;

    private FieldMappingMeta(Field field,
                             Kind kind,
                             BiMapping staticMapping,
                             String dynamicKey,
                             Class<? extends ExcelMappingProvider> providerClass,
                             String dictType,
                             String separator,
                             UnmatchedStrategy onUnmatched,
                             String defaultValue) {
        this.field = field;
        this.kind = kind;
        this.staticMapping = staticMapping;
        this.dynamicKey = dynamicKey;
        this.providerClass = providerClass;
        this.dictType = dictType;
        this.separator = (separator == null || separator.isEmpty()) ? "," : separator;
        this.onUnmatched = onUnmatched != null ? onUnmatched : UnmatchedStrategy.KEEP_ORIGINAL;
        this.defaultValue = defaultValue != null ? defaultValue : "";
    }

    /**
     * 解析字段上的映射元数据；若字段不需要映射转换则返回 null
     */
    public static FieldMappingMeta parse(Field field) {
        if (field == null) {
            return null;
        }
        // 1. @ExcelEnum
        ExcelEnum excelEnum = field.getAnnotation(ExcelEnum.class);
        if (excelEnum != null) {
            Class<? extends Enum<?>> enumClass = resolveEnumClass(field, excelEnum);
            BiMapping mapping = buildEnumMapping(enumClass, excelEnum.valueField(), excelEnum.labelField(), field.getType().isEnum());
            return new FieldMappingMeta(field, Kind.ENUM, mapping, null, null, null,
                    excelEnum.separator(), excelEnum.onUnmatched(), excelEnum.defaultValue());
        }

        // 2. @ExcelMap
        ExcelMap excelMap = field.getAnnotation(ExcelMap.class);
        if (excelMap != null) {
            if (excelMap.value().length > 0) {
                BiMapping mapping = buildStaticMapMapping(excelMap.value(), excelMap.kvSeparator());
                return new FieldMappingMeta(field, Kind.STATIC_MAP, mapping, null, null, null,
                        excelMap.separator(), excelMap.onUnmatched(), excelMap.defaultValue());
            }
            Class<? extends ExcelMappingProvider> provider =
                    excelMap.provider() == ExcelMap.NoneMappingProvider.class ? null : excelMap.provider();
            String key = excelMap.key();
            return new FieldMappingMeta(field, Kind.DYNAMIC_MAP, null, key, provider, null,
                    excelMap.separator(), excelMap.onUnmatched(), excelMap.defaultValue());
        }

        // 3. @ExcelDict
        ExcelDict excelDict = field.getAnnotation(ExcelDict.class);
        if (excelDict != null) {
            return new FieldMappingMeta(field, Kind.DICT, null, null, null, excelDict.dictType(),
                    excelDict.separator(), excelDict.onUnmatched(), excelDict.defaultValue());
        }

        // 4. 字段本身是实现了 ExcelEnumValue 接口的枚举（零注解自动生效）
        Class<?> fieldType = field.getType();
        if (fieldType.isEnum() && ExcelEnumValue.class.isAssignableFrom(fieldType)) {
            @SuppressWarnings("unchecked")
            Class<? extends Enum<?>> enumClass = (Class<? extends Enum<?>>) fieldType;
            BiMapping mapping = buildEnumMapping(enumClass, "", "", true);
            return new FieldMappingMeta(field, Kind.ENUM, mapping, null, null, null,
                    ",", UnmatchedStrategy.KEEP_ORIGINAL, "");
        }

        return null;
    }

    /**
     * 导出时：将 Java 字段值转换为 Excel 展示文本
     */
    public String toExcelLabel(Object value) {
        if (value == null) {
            return "";
        }
        String rawStr = (value instanceof Enum<?>) ? ((Enum<?>) value).name() : value.toString();

        if (kind == Kind.DICT) {
            return toExcelLabelByDict(rawStr);
        }

        BiMapping mapping = resolveActiveBiMapping();
        if (mapping == null || mapping.isEmpty()) {
            return handleUnmatchedWrite(rawStr, mapping);
        }

        // 单值直接匹配（先用原对象匹配，兼容 Enum / Integer / Long / String）
        String direct = mapping.getLabel(value);
        if (direct != null) {
            return direct;
        }

        // 多值场景（仅当字符串包含分隔符且不是枚举对象本身时拆分）
        if (!(value instanceof Enum<?>) && rawStr.contains(separator)) {
            String[] parts = rawStr.split(Pattern.quote(separator));
            List<String> labels = new ArrayList<>(parts.length);
            for (String part : parts) {
                String trimmed = part.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                String label = mapping.getLabel(trimmed);
                if (label != null) {
                    labels.add(label);
                } else {
                    String fallback = handleUnmatchedWrite(trimmed, mapping);
                    if (fallback != null && !fallback.isEmpty()) {
                        labels.add(fallback);
                    }
                }
            }
            return String.join(separator, labels);
        }

        return handleUnmatchedWrite(rawStr, mapping);
    }

    /**
     * 导入时：将 Excel 单元格文本转换为目标字段类型的 Java 值
     */
    public Object toJavaValue(String cellText, Class<?> targetType) {
        if (cellText == null || cellText.trim().isEmpty()) {
            return cellText != null && targetType == String.class ? cellText : null;
        }
        String trimmed = cellText.trim();

        if (kind == Kind.DICT) {
            return toJavaValueByDict(trimmed, targetType);
        }

        BiMapping mapping = resolveActiveBiMapping();
        if (mapping == null || mapping.isEmpty()) {
            return handleUnmatchedRead(trimmed, targetType, mapping);
        }

        // 先尝试单值直接匹配
        Object direct = mapping.getValue(trimmed);
        if (direct != null) {
            return MappingTypeConverter.convertToTargetType(direct, targetType);
        }

        // 多值场景（目标字段为 String 时，按分隔符拆分逐个反查后重新拼接）
        if (trimmed.contains(separator) && (targetType == String.class || targetType == Object.class)) {
            String[] parts = trimmed.split(Pattern.quote(separator));
            List<String> values = new ArrayList<>(parts.length);
            for (String part : parts) {
                String item = part.trim();
                if (item.isEmpty()) {
                    continue;
                }
                Object mapped = mapping.getValue(item);
                if (mapped != null) {
                    values.add(String.valueOf(mapped));
                } else {
                    Object fallback = handleUnmatchedRead(item, String.class, mapping);
                    if (fallback != null && !String.valueOf(fallback).isEmpty()) {
                        values.add(String.valueOf(fallback));
                    }
                }
            }
            return String.join(separator, values);
        }

        return handleUnmatchedRead(trimmed, targetType, mapping);
    }

    // ========== 内部实现 ==========

    private BiMapping resolveActiveBiMapping() {
        if (kind == Kind.ENUM || kind == Kind.STATIC_MAP) {
            return staticMapping;
        }
        if (kind == Kind.DYNAMIC_MAP) {
            // 优先从线程上下文/编程式配置中查
            if (dynamicKey != null && !dynamicKey.isEmpty()) {
                BiMapping fromContext = ExcelMappingContext.get(dynamicKey);
                if (fromContext != null) {
                    return fromContext;
                }
            }
            // 再从自定义 Provider 查
            if (providerClass != null) {
                return ExcelMappingContext.resolveFromProvider(providerClass, dynamicKey);
            }
        }
        return null;
    }

    private String toExcelLabelByDict(String rawStr) {
        DictService dictService = DictConverter.getDictService();
        if (dictService == null) {
            log.warn("DictService 未配置，字典转换功能不可用");
            return rawStr;
        }
        if (rawStr.contains(separator)) {
            String[] parts = rawStr.split(Pattern.quote(separator));
            return Arrays.stream(parts)
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(val -> {
                        String label = dictService.getLabel(dictType, val);
                        return label != null ? label : handleUnmatchedWrite(val, null);
                    })
                    .filter(s -> s != null && !s.isEmpty())
                    .collect(Collectors.joining(separator));
        }
        String label = dictService.getLabel(dictType, rawStr.trim());
        return label != null ? label : handleUnmatchedWrite(rawStr, null);
    }

    private Object toJavaValueByDict(String trimmed, Class<?> targetType) {
        DictService dictService = DictConverter.getDictService();
        if (dictService == null) {
            log.warn("DictService 未配置，字典转换功能不可用");
            return MappingTypeConverter.tryConvertToTargetType(trimmed, targetType);
        }
        if (trimmed.contains(separator) && (targetType == String.class || targetType == Object.class)) {
            String[] parts = trimmed.split(Pattern.quote(separator));
            return Arrays.stream(parts)
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(label -> {
                        String val = dictService.getValue(dictType, label);
                        if (val != null) {
                            return val;
                        }
                        Object fallback = handleUnmatchedRead(label, String.class, null);
                        return fallback != null ? String.valueOf(fallback) : null;
                    })
                    .filter(v -> v != null && !v.isEmpty())
                    .collect(Collectors.joining(separator));
        }
        String dictValue = dictService.getValue(dictType, trimmed);
        if (dictValue != null) {
            return MappingTypeConverter.convertToTargetType(dictValue, targetType);
        }
        return handleUnmatchedRead(trimmed, targetType, null);
    }

    private String handleUnmatchedWrite(String rawStr, BiMapping mapping) {
        switch (onUnmatched) {
            case NULL:
                return "";
            case DEFAULT_VALUE:
                return defaultValue;
            case THROW_EXCEPTION:
                throw new IllegalArgumentException(buildUnmatchedMessage("导出", rawStr, mapping));
            case KEEP_ORIGINAL:
            default:
                return rawStr;
        }
    }

    private Object handleUnmatchedRead(String rawStr, Class<?> targetType, BiMapping mapping) {
        switch (onUnmatched) {
            case NULL:
                return null;
            case DEFAULT_VALUE:
                if (defaultValue.isEmpty() && targetType != String.class) {
                    return null;
                }
                return MappingTypeConverter.convertToTargetType(defaultValue, targetType);
            case THROW_EXCEPTION:
                throw new IllegalArgumentException(buildUnmatchedMessage("导入", rawStr, mapping));
            case KEEP_ORIGINAL:
            default:
                return MappingTypeConverter.tryConvertToTargetType(rawStr, targetType);
        }
    }

    private String buildUnmatchedMessage(String phase, String rawStr, BiMapping mapping) {
        StringBuilder sb = new StringBuilder();
        sb.append(phase).append("字段 [").append(field.getName()).append("] 的值 [").append(rawStr).append("] 未匹配到有效映射");
        if (mapping != null && !mapping.getAllLabels().isEmpty()) {
            sb.append("，可选值：").append(String.join("、", mapping.getAllLabels()));
        }
        return sb.toString();
    }

    // ========== 枚举与静态 Map 解析 ==========

    @SuppressWarnings("unchecked")
    private static Class<? extends Enum<?>> resolveEnumClass(Field field, ExcelEnum annotation) {
        Class<? extends Enum<?>> specified = annotation.value();
        if (specified != null && specified != ExcelEnum.NoneEnum.class) {
            return specified;
        }
        if (field.getType().isEnum()) {
            return (Class<? extends Enum<?>>) field.getType();
        }
        throw new IllegalArgumentException(
                "字段 [" + field.getDeclaringClass().getSimpleName() + "." + field.getName()
                        + "] 使用了 @ExcelEnum 但字段本身不是枚举类型，必须指定 @ExcelEnum(YourEnum.class)");
    }

    private static BiMapping buildEnumMapping(Class<? extends Enum<?>> enumClass,
                                              String valueField,
                                              String labelField,
                                              boolean targetFieldIsEnum) {
        Enum<?>[] constants = enumClass.getEnumConstants();
        if (constants == null || constants.length == 0) {
            return BiMapping.EMPTY;
        }
        boolean implementsInterface = ExcelEnumValue.class.isAssignableFrom(enumClass);
        Map<Object, String> map = new LinkedHashMap<>(constants.length * 2);

        for (Enum<?> constant : constants) {
            Object key;
            String label;

            if (implementsInterface) {
                ExcelEnumValue<?> excelEnum = (ExcelEnumValue<?>) constant;
                key = targetFieldIsEnum ? constant : excelEnum.getExcelValue();
                label = excelEnum.getExcelLabel();
            } else {
                key = targetFieldIsEnum
                        ? constant
                        : (valueField == null || valueField.isEmpty()
                        ? constant.name()
                        : extractEnumProperty(enumClass, constant, valueField));
                Object rawLabel = (labelField == null || labelField.isEmpty())
                        ? constant.name()
                        : extractEnumProperty(enumClass, constant, labelField);
                label = rawLabel != null ? String.valueOf(rawLabel) : constant.name();
            }

            if (key != null && label != null) {
                map.put(key, label);
            }
        }
        return BiMapping.fromMap(map);
    }

    private static Object extractEnumProperty(Class<? extends Enum<?>> enumClass, Enum<?> constant, String fieldOrMethod) {
        // 1. 先尝试无参方法（直接匹配或 getter 形式）
        String getterName = "get" + Character.toUpperCase(fieldOrMethod.charAt(0)) + fieldOrMethod.substring(1);
        for (String methodName : new String[]{fieldOrMethod, getterName}) {
            try {
                Method method = enumClass.getMethod(methodName);
                if (method.getParameterCount() == 0) {
                    method.setAccessible(true);
                    return method.invoke(constant);
                }
            } catch (NoSuchMethodException ignored) {
                // 继续尝试字段
            } catch (Exception e) {
                throw new IllegalStateException("读取枚举 [" + enumClass.getSimpleName() + "." + methodName + "] 失败", e);
            }
        }
        // 2. 再尝试字段访问
        Class<?> current = enumClass;
        while (current != null && current != Enum.class && current != Object.class) {
            try {
                Field f = current.getDeclaredField(fieldOrMethod);
                f.setAccessible(true);
                return f.get(constant);
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            } catch (Exception e) {
                throw new IllegalStateException("读取枚举字段 [" + enumClass.getSimpleName() + "." + fieldOrMethod + "] 失败", e);
            }
        }
        throw new IllegalArgumentException(
                "枚举 [" + enumClass.getSimpleName() + "] 中未找到属性或方法: " + fieldOrMethod);
    }

    private static BiMapping buildStaticMapMapping(String[] entries, String kvSeparator) {
        String sep = (kvSeparator == null || kvSeparator.isEmpty()) ? "=" : kvSeparator;
        Map<Object, String> map = new LinkedHashMap<>(entries.length * 2);
        for (String entry : entries) {
            if (entry == null || entry.isEmpty()) {
                continue;
            }
            int idx = entry.indexOf(sep);
            if (idx <= 0 || idx >= entry.length() - sep.length()) {
                log.warn("忽略无效的 @ExcelMap 静态映射项: [{}]，期望格式为 key{}label", entry, sep);
                continue;
            }
            String key = entry.substring(0, idx).trim();
            String label = entry.substring(idx + sep.length()).trim();
            map.put(key, label);
        }
        return BiMapping.fromMap(map);
    }
}
