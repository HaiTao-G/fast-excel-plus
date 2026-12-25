package io.gitee.convert;

import cn.idev.excel.converters.Converter;
import cn.idev.excel.converters.ConverterKeyBuild;
import cn.idev.excel.converters.DefaultConverterLoader;
import cn.idev.excel.converters.ReadConverterContext;
import cn.idev.excel.converters.WriteConverterContext;
import cn.idev.excel.enums.CellDataTypeEnum;
import cn.idev.excel.metadata.data.WriteCellData;
import cn.idev.excel.metadata.property.ExcelContentProperty;
import io.gitee.mapping.FieldMappingMeta;
import io.gitee.mapping.MappingMetadataCache;
import io.gitee.mapping.MappingTypeConverter;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * 引擎层按需自动注册的映射代理转换器
 * <p>
 * 用于在不手写 {@code @ExcelProperty(converter = ...)} 的情况下自动使 {@code @ExcelEnum} / {@code @ExcelMap} / {@code @ExcelDict}
 * 以及 {@link io.gitee.mapping.ExcelEnumValue} 枚举字段生效：
 * <ul>
 *     <li>若当前字段存在映射元数据：执行双向映射转换</li>
 *     <li>若当前字段无映射元数据（同一实体类里的普通字段）：100% 透传给 FastExcel 原生内置 Converter，零副作用</li>
 * </ul>
 * </p>
 *
 * @param <T> 目标 Java 类型
 * @author HaiTao_G
 * @since 2.2.0
 */
public class AutoMappingConverter<T> implements Converter<T> {

    /**
     * 静态快照保存纯净的 FastExcel 原生内置转换器，避免外部修改共享 Map 造成污染
     */
    private static final Map<ConverterKeyBuild.ConverterKey, Converter<?>> DEFAULT_WRITE_CONVERTERS =
            snapshotConverters(DefaultConverterLoader.loadDefaultWriteConverter());

    private static final Map<ConverterKeyBuild.ConverterKey, Converter<?>> DEFAULT_ALL_CONVERTERS =
            snapshotConverters(DefaultConverterLoader.loadAllConverter());

    private final Class<T> javaType;
    private final CellDataTypeEnum excelType;
    private final Converter<?> delegateWriteConverter;
    private final Converter<?> delegateReadConverter;

    /**
     * 构造仅回退至 FastExcel 原生内置转换器的自动映射转换器
     */
    public AutoMappingConverter(Class<T> javaType, CellDataTypeEnum excelType) {
        this(javaType, excelType, null);
    }

    /**
     * 构造支持链式委托用户自定义转换器的自动映射转换器
     *
     * @param javaType                目标 Java 类型
     * @param excelType               单元格数据类型（导出时为 null）
     * @param customFallbackConverter 普通非映射字段优先委托的用户自定义转换器（可为 null）
     */
    public AutoMappingConverter(Class<T> javaType, CellDataTypeEnum excelType, Converter<?> customFallbackConverter) {
        this.javaType = javaType;
        this.excelType = excelType;
        Converter<?> fallback = (customFallbackConverter instanceof AutoMappingConverter)
                ? null : customFallbackConverter;
        this.delegateWriteConverter = fallback != null
                ? fallback
                : DEFAULT_WRITE_CONVERTERS.get(ConverterKeyBuild.buildKey(javaType));
        this.delegateReadConverter = fallback != null
                ? fallback
                : (excelType != null
                ? DEFAULT_ALL_CONVERTERS.get(ConverterKeyBuild.buildKey(javaType, excelType))
                : null);
    }

    /** 返回当前转换器绑定的 Java 类型 */
    @Override
    public Class<?> supportJavaTypeKey() {
        return javaType;
    }

    /** 返回当前转换器绑定的 Excel 单元格类型 */
    @Override
    public CellDataTypeEnum supportExcelTypeKey() {
        return excelType;
    }

    /**
     * 导入转换：若当前字段存在映射注解则执行标签到码值的反向转换，否则透传至用户自定义或原生转换器
     */
    @Override
    @SuppressWarnings("unchecked")
    public T convertToJavaData(ReadConverterContext<?> context) throws Exception {
        ExcelContentProperty contentProperty = context.getContentProperty();
        Field field = contentProperty != null ? contentProperty.getField() : null;
        FieldMappingMeta meta = MappingMetadataCache.getFieldMeta(field);
        if (meta != null) {
            return (T) ExcelMappingConverter.INSTANCE.convertToJavaData(
                    context.getReadCellData(), contentProperty, context.getAnalysisContext().currentReadHolder().globalConfiguration());
        }
        if (delegateReadConverter != null) {
            return (T) delegateReadConverter.convertToJavaData(context);
        }
        String text = MappingTypeConverter.extractCellText(context.getReadCellData());
        Object converted = MappingTypeConverter.convertToTargetType(text, javaType);
        if (converted != null && !javaType.isPrimitive() && !javaType.isInstance(converted)) {
            throw new IllegalArgumentException(
                    "No converter found to convert [" + text + "] to " + javaType.getName());
        }
        return (T) converted;
    }

    /**
     * 导出转换：若当前字段存在映射注解则执行码值到展示标签的正向转换，否则透传至用户自定义或原生转换器
     */
    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public WriteCellData<?> convertToExcelData(WriteConverterContext<T> context) throws Exception {
        ExcelContentProperty contentProperty = context.getContentProperty();
        Field field = contentProperty != null ? contentProperty.getField() : null;
        FieldMappingMeta meta = MappingMetadataCache.getFieldMeta(field);
        if (meta != null) {
            return ExcelMappingConverter.INSTANCE.convertToExcelData(
                    context.getValue(), contentProperty, context.getWriteContext().writeWorkbookHolder().getGlobalConfiguration());
        }
        if (delegateWriteConverter != null) {
            return ((Converter) delegateWriteConverter).convertToExcelData(context);
        }
        T value = context.getValue();
        return new WriteCellData<>(value != null ? value.toString() : "");
    }

    private static Map<ConverterKeyBuild.ConverterKey, Converter<?>> snapshotConverters(
            Map<ConverterKeyBuild.ConverterKey, Converter<?>> source) {
        if (source == null || source.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<ConverterKeyBuild.ConverterKey, Converter<?>> copy = new HashMap<>(source.size() * 2);
        for (Map.Entry<ConverterKeyBuild.ConverterKey, Converter<?>> entry : source.entrySet()) {
            if (!(entry.getValue() instanceof AutoMappingConverter)) {
                copy.put(entry.getKey(), entry.getValue());
            }
        }
        return Collections.unmodifiableMap(copy);
    }
}
