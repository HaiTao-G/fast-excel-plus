package io.gitee.mapping;

import cn.idev.excel.enums.CellDataTypeEnum;
import cn.idev.excel.metadata.data.ReadCellData;

import java.math.BigDecimal;

/**
 * 映射结果类型自适应转换工具
 * <p>
 * 负责：
 * <ol>
 *     <li>安全提取 Excel 单元格文本（兼容 STRING / NUMBER / BOOLEAN）</li>
 *     <li>将映射得到的码值自动转换为实体字段声明的目标类型（Integer / Long / Boolean / String / Enum 等）</li>
 * </ol>
 * </p>
 *
 * @author HaiTao_G
 * @since 2.2.0
 */
public final class MappingTypeConverter {

    private MappingTypeConverter() {
    }

    /**
     * 安全提取 Excel 单元格的文本表示
     */
    public static String extractCellText(ReadCellData<?> cellData) {
        if (cellData == null) {
            return null;
        }
        CellDataTypeEnum type = cellData.getType();
        if (type == null || type == CellDataTypeEnum.EMPTY) {
            return null;
        }
        switch (type) {
            case STRING:
                return cellData.getStringValue();
            case NUMBER:
                BigDecimal num = cellData.getNumberValue();
                if (num == null) {
                    return cellData.getStringValue();
                }
                return num.stripTrailingZeros().toPlainString();
            case BOOLEAN:
                Boolean bool = cellData.getBooleanValue();
                return bool != null ? String.valueOf(bool) : cellData.getStringValue();
            default:
                if (cellData.getStringValue() != null) {
                    return cellData.getStringValue();
                }
                if (cellData.getNumberValue() != null) {
                    return cellData.getNumberValue().stripTrailingZeros().toPlainString();
                }
                if (cellData.getBooleanValue() != null) {
                    return String.valueOf(cellData.getBooleanValue());
                }
                return null;
        }
    }

    /**
     * 将任意值转换为目标 Java 类型
     *
     * @param value      原始值
     * @param targetType 目标字段类型
     * @return 转换后的值
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Object convertToTargetType(Object value, Class<?> targetType) {
        if (value == null) {
            return null;
        }
        if (targetType == null || targetType == Object.class) {
            return value;
        }
        if (targetType.isInstance(value)) {
            return value;
        }

        // 目标类型为 String
        if (targetType == String.class) {
            if (value instanceof Enum<?>) {
                if (value instanceof ExcelEnumValue<?>) {
                    Object v = ((ExcelEnumValue<?>) value).getExcelValue();
                    return v != null ? String.valueOf(v) : ((Enum<?>) value).name();
                }
                return ((Enum<?>) value).name();
            }
            return String.valueOf(value);
        }

        // 如果 value 是实现了 ExcelEnumValue 的枚举实例，而目标类型不是该枚举，则先解包为码值再转换
        Object source = value;
        if (source instanceof ExcelEnumValue<?> && !targetType.isEnum()) {
            source = ((ExcelEnumValue<?>) source).getExcelValue();
            if (source == null) {
                return null;
            }
            if (targetType.isInstance(source)) {
                return source;
            }
        }

        String text = String.valueOf(source).trim();
        if (text.isEmpty()) {
            return null;
        }

        // 目标类型为数值
        if (targetType == Integer.class || targetType == int.class) {
            if (source instanceof Number) {
                return ((Number) source).intValue();
            }
            return new BigDecimal(text).intValueExact();
        }
        if (targetType == Long.class || targetType == long.class) {
            if (source instanceof Number) {
                return ((Number) source).longValue();
            }
            return new BigDecimal(text).longValueExact();
        }
        if (targetType == Short.class || targetType == short.class) {
            if (source instanceof Number) {
                return ((Number) source).shortValue();
            }
            return new BigDecimal(text).shortValueExact();
        }
        if (targetType == Byte.class || targetType == byte.class) {
            if (source instanceof Number) {
                return ((Number) source).byteValue();
            }
            return new BigDecimal(text).byteValueExact();
        }
        if (targetType == Double.class || targetType == double.class) {
            if (source instanceof Number) {
                return ((Number) source).doubleValue();
            }
            return Double.valueOf(text);
        }
        if (targetType == Float.class || targetType == float.class) {
            if (source instanceof Number) {
                return ((Number) source).floatValue();
            }
            return Float.valueOf(text);
        }
        if (targetType == BigDecimal.class) {
            if (source instanceof BigDecimal) {
                return source;
            }
            return new BigDecimal(text);
        }

        // 目标类型为布尔
        if (targetType == Boolean.class || targetType == boolean.class) {
            if (source instanceof Boolean) {
                return source;
            }
            if ("1".equals(text) || "true".equalsIgnoreCase(text) || "yes".equalsIgnoreCase(text) || "y".equalsIgnoreCase(text)) {
                return Boolean.TRUE;
            }
            if ("0".equals(text) || "false".equalsIgnoreCase(text) || "no".equalsIgnoreCase(text) || "n".equalsIgnoreCase(text)) {
                return Boolean.FALSE;
            }
            throw new IllegalArgumentException("无法将值 [" + text + "] 转换为 Boolean");
        }

        // 目标类型为枚举
        if (targetType.isEnum()) {
            Object[] constants = targetType.getEnumConstants();
            if (constants != null) {
                for (Object constant : constants) {
                    Enum<?> enumConst = (Enum<?>) constant;
                    if (enumConst.name().equals(text)) {
                        return enumConst;
                    }
                    if (constant instanceof ExcelEnumValue<?>) {
                        Object excelVal = ((ExcelEnumValue<?>) constant).getExcelValue();
                        if (excelVal != null && (excelVal.equals(source) || String.valueOf(excelVal).equals(text))) {
                            return constant;
                        }
                    }
                }
            }
            return Enum.valueOf((Class<Enum>) targetType, text);
        }

        return source;
    }

    /**
     * 安全尝试转换为目标类型（用于 KEEP_ORIGINAL 兜底，无法转换时返回 null 而不抛异常）
     */
    public static Object tryConvertToTargetType(Object value, Class<?> targetType) {
        try {
            return convertToTargetType(value, targetType);
        } catch (Exception e) {
            return null;
        }
    }
}
