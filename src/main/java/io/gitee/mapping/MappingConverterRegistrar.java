package io.gitee.mapping;

import cn.idev.excel.converters.Converter;
import cn.idev.excel.enums.CellDataTypeEnum;
import cn.idev.excel.read.builder.ExcelReaderBuilder;
import cn.idev.excel.read.builder.ExcelReaderSheetBuilder;
import cn.idev.excel.write.builder.ExcelWriterSheetBuilder;
import io.gitee.convert.AutoMappingConverter;

import java.util.Collection;
import java.util.Collections;
import java.util.Set;

/**
 * 映射转换器按需自动注册器
 * <p>
 * 仅当实体类存在 {@code @ExcelEnum} / {@code @ExcelMap} / {@code @ExcelDict} 或 {@link ExcelEnumValue} 枚举字段时，
 * 才为涉及的 Java 类型注册 {@link AutoMappingConverter}；无映射字段的实体类零开销。
 * 若用户同时注册了同类型的全局/配置级自定义 {@link Converter}，普通字段将优先委托给用户自定义转换器处理。
 * </p>
 *
 * @author HaiTao_G
 * @since 2.2.0
 */
public final class MappingConverterRegistrar {

    private static final CellDataTypeEnum[] READ_CELL_TYPES = {
            CellDataTypeEnum.STRING,
            CellDataTypeEnum.NUMBER,
            CellDataTypeEnum.BOOLEAN
    };

    private MappingConverterRegistrar() {
    }

    /**
     * 为导出 SheetBuilder 按需注册映射转换器
     */
    public static void registerForWriteSheet(ExcelWriterSheetBuilder sheetBuilder, Class<?> dataClass) {
        registerForWriteSheet(sheetBuilder, dataClass, Collections.emptyList());
    }

    /**
     * 为导出 SheetBuilder 按需注册映射转换器（支持链式委托用户自定义转换器）
     */
    public static void registerForWriteSheet(ExcelWriterSheetBuilder sheetBuilder,
                                             Class<?> dataClass,
                                             Collection<Converter<?>> customConverters) {
        if (sheetBuilder == null || dataClass == null) {
            return;
        }
        Set<Class<?>> mappedTypes = MappingMetadataCache.getMappedJavaTypes(dataClass);
        for (Class<?> type : mappedTypes) {
            Converter<?> fallback = findWriteFallback(type, customConverters);
            sheetBuilder.registerConverter(new AutoMappingConverter<>(type, null, fallback));
        }
    }

    /**
     * 为导入 ReaderBuilder 按需注册映射转换器
     */
    public static void registerForRead(ExcelReaderBuilder readerBuilder, Class<?> dataClass) {
        registerForRead(readerBuilder, dataClass, Collections.emptyList());
    }

    /**
     * 为导入 ReaderBuilder 按需注册映射转换器（支持链式委托用户自定义转换器）
     */
    public static void registerForRead(ExcelReaderBuilder readerBuilder,
                                       Class<?> dataClass,
                                       Collection<Converter<?>> customConverters) {
        if (readerBuilder == null || dataClass == null) {
            return;
        }
        Set<Class<?>> mappedTypes = MappingMetadataCache.getMappedJavaTypes(dataClass);
        for (Class<?> type : mappedTypes) {
            for (CellDataTypeEnum cellType : READ_CELL_TYPES) {
                Converter<?> fallback = findReadFallback(type, cellType, customConverters);
                readerBuilder.registerConverter(new AutoMappingConverter<>(type, cellType, fallback));
            }
        }
    }

    /**
     * 为多 Sheet 导入的 SheetBuilder 按需注册映射转换器
     */
    public static void registerForReadSheet(ExcelReaderSheetBuilder sheetBuilder, Class<?> dataClass) {
        registerForReadSheet(sheetBuilder, dataClass, Collections.emptyList());
    }

    /**
     * 为多 Sheet 导入的 SheetBuilder 按需注册映射转换器（支持链式委托用户自定义转换器）
     */
    public static void registerForReadSheet(ExcelReaderSheetBuilder sheetBuilder,
                                            Class<?> dataClass,
                                            Collection<Converter<?>> customConverters) {
        if (sheetBuilder == null || dataClass == null) {
            return;
        }
        Set<Class<?>> mappedTypes = MappingMetadataCache.getMappedJavaTypes(dataClass);
        for (Class<?> type : mappedTypes) {
            for (CellDataTypeEnum cellType : READ_CELL_TYPES) {
                Converter<?> fallback = findReadFallback(type, cellType, customConverters);
                sheetBuilder.registerConverter(new AutoMappingConverter<>(type, cellType, fallback));
            }
        }
    }

    private static Converter<?> findWriteFallback(Class<?> javaType, Collection<Converter<?>> customConverters) {
        if (customConverters == null || customConverters.isEmpty()) {
            return null;
        }
        Converter<?> matched = null;
        for (Converter<?> c : customConverters) {
            if (c != null && !(c instanceof AutoMappingConverter) && javaType.equals(c.supportJavaTypeKey())) {
                matched = c;
            }
        }
        return matched;
    }

    private static Converter<?> findReadFallback(Class<?> javaType,
                                                 CellDataTypeEnum cellType,
                                                 Collection<Converter<?>> customConverters) {
        if (customConverters == null || customConverters.isEmpty()) {
            return null;
        }
        Converter<?> exact = null;
        Converter<?> wildcard = null;
        for (Converter<?> c : customConverters) {
            if (c == null || c instanceof AutoMappingConverter || !javaType.equals(c.supportJavaTypeKey())) {
                continue;
            }
            CellDataTypeEnum supportedCell = c.supportExcelTypeKey();
            if (supportedCell == cellType) {
                exact = c;
            } else if (supportedCell == null) {
                wildcard = c;
            }
        }
        return exact != null ? exact : wildcard;
    }
}
