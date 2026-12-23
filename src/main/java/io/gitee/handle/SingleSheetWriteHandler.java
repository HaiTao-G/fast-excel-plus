package io.gitee.handle;

import io.gitee.annotation.ExportExcel;
import io.gitee.config.ExcelConfigProperties;
import io.gitee.enhance.WriterBuilderEnhancer;
import io.gitee.kit.ExcelException;
import cn.idev.excel.converters.Converter;
import org.springframework.beans.factory.ObjectProvider;

import javax.servlet.http.HttpServletResponse;
import java.util.Collections;
import java.util.List;

/**
 * 功能:
 *
 * @author HaiTao_G
 * @version 1.0
 * @since 2021/3/29
 */
public class SingleSheetWriteHandler extends AbstractSheetWriteHandler {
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

    @Override
    public void write(Object obj, HttpServletResponse response, ExportExcel responseExcel) {
        List<?> eleList = (List<?>) obj;
        exportWithEngine(Collections.singletonList(eleList), response, responseExcel);
    }
}
