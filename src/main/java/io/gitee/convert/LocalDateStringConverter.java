package io.gitee.convert;

import io.gitee.constant.DateConstant;
import io.gitee.constant.StringPool;
import io.gitee.util.StringUtil;
import cn.idev.excel.converters.Converter;
import cn.idev.excel.enums.CellDataTypeEnum;
import cn.idev.excel.metadata.GlobalConfiguration;
import cn.idev.excel.metadata.data.ReadCellData;
import cn.idev.excel.metadata.data.WriteCellData;
import cn.idev.excel.metadata.property.ExcelContentProperty;

import java.text.ParseException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * {@link LocalDate} 与 Excel 字符串单元格双向转换器
 * <p>
 * 支持自定义 {@code @DateTimeFormat} 格式，未指定格式时默认按 {@code yyyy-MM-dd} 解析与格式化，并兼容单数字月/日（如 {@code 2026-1-5}）自动补零。
 * </p>
 *
 * @author HaiTao_G
 * @version 1.0
 * @since 2021/3/29
 */
public enum LocalDateStringConverter implements Converter<LocalDate> {
    /**
     * 单例实例
     */
    INSTANCE;

    /** 绑定 {@link LocalDate} 类型 */
    @Override
    public Class supportJavaTypeKey() {
        return LocalDate.class;
    }

    /** 对应 Excel 字符串单元格 */
    @Override
    public CellDataTypeEnum supportExcelTypeKey() {
        return CellDataTypeEnum.STRING;
    }

    /**
     * 导入时：将日期字符串解析为 {@link LocalDate}
     */
    @Override
    public LocalDate convertToJavaData(ReadCellData cellData, ExcelContentProperty contentProperty,
                                       GlobalConfiguration globalConfiguration) throws ParseException {
        if (contentProperty == null || contentProperty.getDateTimeFormatProperty() == null) {
            // 判断时间类型长度
            if (cellData.getStringValue().length() < DateConstant.NORM_DATE_PATTERN.length() && cellData.getStringValue().contains(StringPool.DASH)) {
                String[] time = cellData.getStringValue().split(StringPool.DASH);
                String sb = time[0] +
                        StringPool.DASH +
                        StringUtil.padPre(time[1], 2, "0") +
                        StringPool.DASH +
                        StringUtil.padPre(time[2], 2, "0");
                cellData.setStringValue(sb);
            }
            return LocalDate.parse(cellData.getStringValue());
        } else {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern(contentProperty.getDateTimeFormatProperty().getFormat());
            return LocalDate.parse(cellData.getStringValue(), formatter);
        }
    }

    /**
     * 导出时：将 {@link LocalDate} 格式化为日期字符串写入单元格
     */
    @Override
    public WriteCellData<String> convertToExcelData(LocalDate value, ExcelContentProperty contentProperty,
                                                    GlobalConfiguration globalConfiguration) {
        DateTimeFormatter formatter;
        if (contentProperty == null || contentProperty.getDateTimeFormatProperty() == null) {
            formatter = DateTimeFormatter.ISO_LOCAL_DATE;
        } else {
            formatter = DateTimeFormatter.ofPattern(contentProperty.getDateTimeFormatProperty().getFormat());
        }
        return new WriteCellData<>(value.format(formatter));
    }
}
