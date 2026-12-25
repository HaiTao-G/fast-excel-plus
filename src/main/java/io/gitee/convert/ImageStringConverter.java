package io.gitee.convert;

import cn.idev.excel.converters.Converter;
import cn.idev.excel.enums.CellDataTypeEnum;
import cn.idev.excel.metadata.GlobalConfiguration;
import cn.idev.excel.metadata.data.ReadCellData;
import cn.idev.excel.metadata.data.WriteCellData;
import cn.idev.excel.metadata.property.ExcelContentProperty;
import lombok.extern.slf4j.Slf4j;

/**
 * 图片字符串转换器
 * <p>
 * 用于处理String类型的图片字段
 * 导入时：保持原样（假设是Base64格式）
 * 导出时：由ImageWriteHandler处理
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-25
 */
@Slf4j
public class ImageStringConverter implements Converter<String> {

    /** 绑定 {@code String} 类型的图片字段（URL / 本地路径 / Base64） */
    @Override
    public Class<?> supportJavaTypeKey() {
        return String.class;
    }

    /** 对应 Excel 字符串单元格 */
    @Override
    public CellDataTypeEnum supportExcelTypeKey() {
        return CellDataTypeEnum.STRING;
    }

    /**
     * 导入时：读取单元格中的 URL 或 Base64 文本（纯 Base64 自动补齐 {@code data:image/png;base64,} 前缀）
     */
    @Override
    public String convertToJavaData(ReadCellData<?> cellData, ExcelContentProperty contentProperty,
                                   GlobalConfiguration globalConfiguration) {
        // 读取单元格中的字符串（可能是 Base64 图片数据或网络 URL）
        String stringValue = cellData.getStringValue();
        if (stringValue != null && !stringValue.trim().isEmpty()) {
            String trimmed = stringValue.trim();
            if (trimmed.startsWith("data:") || trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                return trimmed;
            }
            // 纯 Base64 文本补充默认 PNG 前缀
            return "data:image/png;base64," + trimmed;
        }
        return null;
    }

    /**
     * 导出时：单元格文本置空并保留原始图片字符串在 {@link WriteCellData#setData(Object)} 中供 {@link io.gitee.handle.ImageWriteHandler} 加载绘制
     */
    @Override
    public WriteCellData<?> convertToExcelData(String value, ExcelContentProperty contentProperty,
                                               GlobalConfiguration globalConfiguration) {
        // 写入时返回空字符串，实际图片由ImageWriteHandler处理
        // 但需要保留原始值供 ImageWriteHandler 使用
        WriteCellData<String> cellData = new WriteCellData<>();
        cellData.setType(CellDataTypeEnum.STRING);
        cellData.setStringValue("");
        cellData.setData(value); // 保留原始值供 ImageWriteHandler 处理
        return cellData;
    }
}