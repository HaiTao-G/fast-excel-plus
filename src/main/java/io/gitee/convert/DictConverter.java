package io.gitee.convert;

import cn.idev.excel.converters.Converter;
import cn.idev.excel.enums.CellDataTypeEnum;
import cn.idev.excel.metadata.GlobalConfiguration;
import cn.idev.excel.metadata.data.ReadCellData;
import cn.idev.excel.metadata.data.WriteCellData;
import cn.idev.excel.metadata.property.ExcelContentProperty;
import io.gitee.service.DictService;

/**
 * 字典转换器
 * <p>
 * 用于 Excel 导入导出时的字典值转换，内部统一委托给 {@link ExcelMappingConverter}，保持 100% 向后兼容。
 * </p>
 * <ul>
 *     <li>导出时：将字典值转换为字典标签（如：1 -> 男）</li>
 *     <li>导入时：将字典标签转换为字典值并自动适配字段类型（如：男 -> 1 或 "1"）</li>
 * </ul>
 *
 * @author HaiTao_G
 * @since 2025-11-15
 */
public class DictConverter implements Converter<Object> {

    /**
     * 字典服务，从 Spring 容器中获取
     */
    private static volatile DictService dictService;

    /**
     * 设置字典服务（由 Spring 容器自动注入，也可在非 Spring 环境下手动调用）
     *
     * @param dictService 字典服务
     */
    public static void setDictService(DictService dictService) {
        DictConverter.dictService = dictService;
    }

    /**
     * 获取当前配置的字典服务
     *
     * @return 字典服务，未配置时返回 null
     */
    public static DictService getDictService() {
        return dictService;
    }

    /** 支持任意 Java 字段类型（自动适配 String / Integer / Long 等码值类型） */
    @Override
    public Class<?> supportJavaTypeKey() {
        return Object.class;
    }

    /** Excel 侧字典展示标签为字符串类型 */
    @Override
    public CellDataTypeEnum supportExcelTypeKey() {
        return CellDataTypeEnum.STRING;
    }

    /**
     * 导入时：将 Excel 单元格中的字典标签转换为目标字段类型的字典码值
     */
    @Override
    public Object convertToJavaData(ReadCellData<?> cellData, ExcelContentProperty contentProperty,
                                    GlobalConfiguration globalConfiguration) {
        return ExcelMappingConverter.INSTANCE.convertToJavaData(cellData, contentProperty, globalConfiguration);
    }

    /**
     * 导出时：将实体字段中的字典码值转换为 Excel 展示标签
     */
    @Override
    public WriteCellData<?> convertToExcelData(Object value, ExcelContentProperty contentProperty,
                                               GlobalConfiguration globalConfiguration) {
        return ExcelMappingConverter.INSTANCE.convertToExcelData(value, contentProperty, globalConfiguration);
    }
}
