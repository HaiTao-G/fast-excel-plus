package io.gitee.handle;

import io.gitee.annotation.ExportExcel;
import io.gitee.config.ExcelConfigProperties;
import io.gitee.enhance.WriterBuilderEnhancer;
import io.gitee.kit.ExcelException;
import cn.idev.excel.converters.Converter;
import org.springframework.beans.factory.ObjectProvider;

import javax.servlet.http.HttpServletResponse;
import java.util.List;

/**
 * 功能:
 *
 * @author HaiTao_G
 * @version 1.0
 * @since 2021/3/29
 */
public class ManySheetWriteHandler extends AbstractSheetWriteHandler {
    public ManySheetWriteHandler(ExcelConfigProperties configProperties,
                                 ObjectProvider<List<Converter<?>>> converterProvider, WriterBuilderEnhancer excelWriterBuilderEnhance) {
        super(configProperties, converterProvider, excelWriterBuilderEnhance);
    }

    /**
     * 当List不为空且List中的元素也是List 才返回true
     * 注意：空List会被SingleSheetWriteHandler处理
     *
     * @param obj 返回对象
     * @return boolean
     */
    @Override
    public boolean support(Object obj) {
        if (obj instanceof List) {
            List<?> objList = (List<?>) obj;
            // 只处理非空的嵌套List，空List交给SingleSheetWriteHandler处理
            return !objList.isEmpty() && objList.get(0) instanceof List;
        } else {
            throw new ExcelException("@ResponseExcel 返回值必须为List类型");
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public void write(Object obj, HttpServletResponse response, ExportExcel responseExcel) {
        List<List<?>> objList = (List<List<?>>) obj;
        exportWithEngine(objList, response, responseExcel);
    }
}
