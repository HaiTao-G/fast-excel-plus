package io.gitee.convert;

import cn.idev.excel.converters.Converter;
import cn.idev.excel.enums.CellDataTypeEnum;
import cn.idev.excel.metadata.GlobalConfiguration;
import cn.idev.excel.metadata.data.ReadCellData;
import cn.idev.excel.metadata.data.WriteCellData;
import cn.idev.excel.metadata.property.ExcelContentProperty;

import java.util.List;

/**
 * 图片列表转换器
 * <p>
 * 用于处理 List 类型的图片字段，将列表转换为空字符串写入单元格
 * 实际的图片渲染由 ImageWriteHandler 处理
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-19
 */
public class ImageListConverter implements Converter<List> {

	/** 绑定 {@code List} 类型的多图字段 */
	@Override
	public Class<?> supportJavaTypeKey() {
		return List.class;
	}

	/** 对应 Excel 字符串占位单元格 */
	@Override
	public CellDataTypeEnum supportExcelTypeKey() {
		return CellDataTypeEnum.STRING;
	}

	/**
	 * 导入时：返回 null 占位，实际浮动图片由 {@link io.gitee.handle.HybridImageReadListener} 提取并回填到 List 字段
	 */
	@Override
	public List convertToJavaData(ReadCellData<?> cellData, ExcelContentProperty contentProperty,
			GlobalConfiguration globalConfiguration) {
		// 读取时不需要转换
		return null;
	}

	/**
	 * 导出时：单元格文本置空并将原始图片列表暂存于 {@link WriteCellData#setData(Object)} 供 {@link io.gitee.handle.ImageWriteHandler} 渲染
	 */
	@Override
	public WriteCellData<?> convertToExcelData(List value, ExcelContentProperty contentProperty,
			GlobalConfiguration globalConfiguration) {
		// 写入时返回空字符串，图片由 ImageWriteHandler 处理
		// 保留原始数据在 WriteCellData 中，以便 ImageWriteHandler 可以访问
		WriteCellData<List> cellData = new WriteCellData<>();
		cellData.setType(CellDataTypeEnum.STRING);
		cellData.setStringValue("");
		cellData.setData(value); // 保存原始 List 数据
		return cellData;
	}

}
