package io.gitee.convert;

import cn.idev.excel.converters.Converter;
import cn.idev.excel.enums.CellDataTypeEnum;
import cn.idev.excel.metadata.GlobalConfiguration;
import cn.idev.excel.metadata.data.ReadCellData;
import cn.idev.excel.metadata.data.WriteCellData;
import cn.idev.excel.metadata.property.ExcelContentProperty;
import lombok.extern.slf4j.Slf4j;

import java.util.Base64;

/**
 * 图片字节数组转换器
 * <p>
 * 用于处理 byte[] 类型的图片字段
 * 导入时：将Base64字符串转换为byte[]
 * 导出时：将byte[]转换为Base64字符串
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-25
 */
@Slf4j
public class ImageBytesConverter implements Converter<byte[]> {

    /** 绑定 {@code byte[]} 类型的图片字段 */
    @Override
    public Class<?> supportJavaTypeKey() {
        return byte[].class;
    }

    /** 对应 Excel 字符串单元格（Base64 文本） */
    @Override
    public CellDataTypeEnum supportExcelTypeKey() {
        return CellDataTypeEnum.STRING;
    }

    /**
     * 导入时：将单元格中的 Base64 字符串（兼容带或不带 {@code data:image/...;base64,} 前缀）解码为图片字节数组
     */
    @Override
    public byte[] convertToJavaData(ReadCellData<?> cellData, ExcelContentProperty contentProperty,
                                   GlobalConfiguration globalConfiguration) {
        try {
            String stringValue = cellData.getStringValue();
            if (stringValue == null || stringValue.isEmpty()) {
                return null;
            }

            // 处理Base64格式的图片数据
            if (stringValue.startsWith("data:")) {
                // 移除data:image/png;base64,前缀
                int commaIndex = stringValue.indexOf(",");
                if (commaIndex > 0) {
                    String base64Only = stringValue.substring(commaIndex + 1);
                    return Base64.getDecoder().decode(base64Only);
                }
            } else {
                // 直接的Base64字符串
                return Base64.getDecoder().decode(stringValue);
            }
        } catch (Exception e) {
            log.error("转换图片数据失败: {}", e.getMessage());
        }
        return null;
    }

    /**
     * 导出时：返回空文本占位（实际图片绘制由 {@link io.gitee.handle.ImageWriteHandler} 完成）
     */
    @Override
    public WriteCellData<?> convertToExcelData(byte[] value, ExcelContentProperty contentProperty,
                                               GlobalConfiguration globalConfiguration) {
        // 写入时返回空字符串，实际图片由ImageWriteHandler处理
        WriteCellData<String> cellData = new WriteCellData<>();
        cellData.setType(CellDataTypeEnum.STRING);
        cellData.setStringValue("");
        return cellData;
    }
}