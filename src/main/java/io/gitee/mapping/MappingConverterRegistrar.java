package io.gitee.mapping;

import cn.idev.excel.enums.CellDataTypeEnum;
import cn.idev.excel.read.builder.ExcelReaderBuilder;
import cn.idev.excel.read.builder.ExcelReaderSheetBuilder;
import cn.idev.excel.write.builder.ExcelWriterSheetBuilder;
import io.gitee.convert.AutoMappingConverter;

import java.util.Set;

/**
 * 映射转换器按需自动注册器
 * <p>
 * 仅当实体类存在 {@code @ExcelEnum} / {@code @ExcelMap} / {@code @ExcelDict} 或 {@link ExcelEnumValue} 枚举字段时，
 * 才为涉及的 Java 类型注册 {@link AutoMappingConverter}；无映射字段的实体类零开销。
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
     * <p>
     * 在 Sheet 级别注册可确保 FastExcel 拷贝独立的 converterMap，不污染全局 DefaultConverterLoader 缓存。
     * </p>
     */
    public static void registerForWriteSheet(ExcelWriterSheetBuilder sheetBuilder, Class<?> dataClass) {
        if (sheetBuilder == null || dataClass == null) {
            return;
        }
        Set<Class<?>> mappedTypes = MappingMetadataCache.getMappedJavaTypes(dataClass);
        for (Class<?> type : mappedTypes) {
            sheetBuilder.registerConverter(new AutoMappingConverter<>(type, null));
        }
    }

    /**
     * 为导入 ReaderBuilder 按需注册映射转换器
     */
    public static void registerForRead(ExcelReaderBuilder readerBuilder, Class<?> dataClass) {
        if (readerBuilder == null || dataClass == null) {
            return;
        }
        Set<Class<?>> mappedTypes = MappingMetadataCache.getMappedJavaTypes(dataClass);
        for (Class<?> type : mappedTypes) {
            for (CellDataTypeEnum cellType : READ_CELL_TYPES) {
                readerBuilder.registerConverter(new AutoMappingConverter<>(type, cellType));
            }
        }
    }

    /**
     * 为多 Sheet 导入的 SheetBuilder 按需注册映射转换器
     */
    public static void registerForReadSheet(ExcelReaderSheetBuilder sheetBuilder, Class<?> dataClass) {
        if (sheetBuilder == null || dataClass == null) {
            return;
        }
        Set<Class<?>> mappedTypes = MappingMetadataCache.getMappedJavaTypes(dataClass);
        for (Class<?> type : mappedTypes) {
            for (CellDataTypeEnum cellType : READ_CELL_TYPES) {
                sheetBuilder.registerConverter(new AutoMappingConverter<>(type, cellType));
            }
        }
    }
}
