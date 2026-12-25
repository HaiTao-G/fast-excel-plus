package io.gitee.convert;

import cn.idev.excel.converters.Converter;
import cn.idev.excel.enums.CellDataTypeEnum;
import cn.idev.excel.metadata.GlobalConfiguration;
import cn.idev.excel.metadata.data.ReadCellData;
import cn.idev.excel.metadata.data.WriteCellData;
import cn.idev.excel.metadata.property.ExcelContentProperty;
import io.gitee.mapping.FieldMappingMeta;
import io.gitee.mapping.MappingMetadataCache;
import io.gitee.mapping.MappingTypeConverter;

import java.lang.reflect.Field;

/**
 * 统一 Excel 映射转换器
 * <p>
 * 统一支持 {@code @ExcelEnum}、{@code @ExcelMap}、{@code @ExcelDict} 以及实现了 {@link io.gitee.mapping.ExcelEnumValue} 接口的枚举字段。
 * </p>
 * <ul>
 *     <li>通过 {@code @ExportExcel} / {@code @ImportExcel} / {@code FastExcelPlus} 使用时自动生效，无需显式指定本类</li>
 *     <li>直接调用原生 {@code FastExcel.write/read} 时，可显式指定 {@code @ExcelProperty(converter = ExcelMappingConverter.class)}</li>
 * </ul>
 *
 * @author HaiTao_G
 * @since 2.2.0
 */
public class ExcelMappingConverter implements Converter<Object> {

    public static final ExcelMappingConverter INSTANCE = new ExcelMappingConverter();

    /** 支持任意 Java 字段类型（显式指定于 @ExcelProperty(converter = ...) 时通用） */
    @Override
    public Class<?> supportJavaTypeKey() {
        return Object.class;
    }

    /** Excel 侧展示标签为字符串类型 */
    @Override
    public CellDataTypeEnum supportExcelTypeKey() {
        return CellDataTypeEnum.STRING;
    }

    /**
     * 导入时：读取单元格文本并根据字段上的映射元数据反向还原为目标类型的 Java 值
     */
    @Override
    public Object convertToJavaData(ReadCellData<?> cellData,
                                    ExcelContentProperty contentProperty,
                                    GlobalConfiguration globalConfiguration) {
        String cellText = MappingTypeConverter.extractCellText(cellData);
        if (contentProperty == null || contentProperty.getField() == null) {
            return cellText;
        }
        Field field = contentProperty.getField();
        FieldMappingMeta meta = MappingMetadataCache.getFieldMeta(field);
        if (meta == null) {
            return MappingTypeConverter.convertToTargetType(cellText, field.getType());
        }
        return meta.toJavaValue(cellText, field.getType());
    }

    /**
     * 导出时：根据字段上的映射元数据将 Java 码值或枚举转换为 Excel 展示标签
     */
    @Override
    public WriteCellData<?> convertToExcelData(Object value,
                                               ExcelContentProperty contentProperty,
                                               GlobalConfiguration globalConfiguration) {
        if (value == null) {
            return new WriteCellData<>("");
        }
        if (contentProperty == null || contentProperty.getField() == null) {
            return new WriteCellData<>(value.toString());
        }
        Field field = contentProperty.getField();
        FieldMappingMeta meta = MappingMetadataCache.getFieldMeta(field);
        if (meta == null) {
            return new WriteCellData<>(value.toString());
        }
        String label = meta.toExcelLabel(value);
        return new WriteCellData<>(label != null ? label : "");
    }
}
