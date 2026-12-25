package io.gitee.handle;

import io.gitee.annotation.ExportExcel;
import io.gitee.config.ExcelConfigProperties;
import io.gitee.enhance.WriterBuilderEnhancer;
import io.gitee.kit.ExcelException;
import cn.idev.excel.converters.Converter;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;

/**
 * 多 Sheet 声明式导出写入处理器
 * <p>
 * 负责处理 {@code @ExportExcel} 控制器方法返回的嵌套 {@code List<List<?>>}，将每个子列表按顺序写入对应的 Sheet。
 * </p>
 *
 * @author HaiTao_G
 * @version 1.0
 * @since 2021/3/29
 */
public class ManySheetWriteHandler extends AbstractSheetWriteHandler {
    /**
     * 构造多 Sheet 写入处理器
     */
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

    /**
     * 将嵌套的多 Sheet 数据列表委托给 {@link io.gitee.programmatic.ExcelExportEngine} 写出
     */
    @Override
    @SuppressWarnings("unchecked")
    public void write(Object obj, Object response, ExportExcel responseExcel) {
        List<List<?>> objList = (List<List<?>>) obj;
        exportWithEngine(objList, response, responseExcel);
    }
}
