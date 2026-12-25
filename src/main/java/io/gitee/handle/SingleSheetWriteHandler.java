package io.gitee.handle;

import io.gitee.annotation.ExportExcel;
import io.gitee.config.ExcelConfigProperties;
import io.gitee.enhance.WriterBuilderEnhancer;
import io.gitee.kit.ExcelException;
import cn.idev.excel.converters.Converter;
import org.springframework.beans.factory.ObjectProvider;

import java.util.Collections;
import java.util.List;

/**
 * 单 Sheet 声明式导出写入处理器
 * <p>
 * 负责处理 {@code @ExportExcel} 控制器方法返回的普通单层 {@code List<?>}（含空列表导出仅表头的场景）。
 * </p>
 *
 * @author HaiTao_G
 * @version 1.0
 * @since 2021/3/29
 */
public class SingleSheetWriteHandler extends AbstractSheetWriteHandler {
    /**
     * 构造单 Sheet 写入处理器
     */
    public SingleSheetWriteHandler(ExcelConfigProperties configProperties,
                                   ObjectProvider<List<Converter<?>>> converterProvider, WriterBuilderEnhancer excelWriterBuilderEnhance) {
        super(configProperties, converterProvider, excelWriterBuilderEnhance);
    }

    /**
     * obj 是List 且（list为空 或 list中的元素不是List）才返回true
     * 支持空List导出只有表头的Excel
     *
     * @param obj 返回对象
     * @return boolean
     */
    @Override
    public boolean support(Object obj) {
        if (obj instanceof List) {
            List<?> objList = (List<?>) obj;
            // 支持空List或者非嵌套List
            return objList.isEmpty() || !(objList.get(0) instanceof List);
        } else {
            throw new ExcelException("@ResponseExcel 返回值必须为List类型");
        }
    }

    /**
     * 将单层数据列表包装为单 Sheet 数据集合并委托给 {@link io.gitee.programmatic.ExcelExportEngine} 写出
     */
    @Override
    public void write(Object obj, Object response, ExportExcel responseExcel) {
        List<?> eleList = (List<?>) obj;
        exportWithEngine(Collections.singletonList(eleList), response, responseExcel);
    }
}
