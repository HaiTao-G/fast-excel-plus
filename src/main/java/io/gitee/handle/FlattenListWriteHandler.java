package io.gitee.handle;

import io.gitee.annotation.ExportExcel;
import io.gitee.annotation.FlattenList;
import io.gitee.config.ExcelConfigProperties;
import io.gitee.enhance.WriterBuilderEnhancer;
import io.gitee.kit.ExcelException;
import cn.idev.excel.converters.Converter;
import org.springframework.beans.factory.ObjectProvider;

import javax.servlet.http.HttpServletResponse;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.List;

/**
 * FlattenList 处理器
 * <p>
 * 自动检测实体类中的 @FlattenList 注解，并委托给 ExcelExportEngine 处理 List 字段展开
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-21
 */
public class FlattenListWriteHandler extends AbstractSheetWriteHandler {

    public FlattenListWriteHandler(ExcelConfigProperties configProperties,
                                   ObjectProvider<List<Converter<?>>> converterProvider,
                                   WriterBuilderEnhancer excelWriterBuilderEnhance) {
        super(configProperties, converterProvider, excelWriterBuilderEnhance);
    }

    @Override
    public boolean support(Object obj) {
        if (!(obj instanceof List)) {
            throw new ExcelException("@ResponseExcel 返回值必须为List类型");
        }

        List<?> objList = (List<?>) obj;
        if (objList.isEmpty() || objList.get(0) instanceof List) {
            return false;
        }

        Class<?> dataClass = objList.get(0).getClass();
        return hasFlattenListAnnotation(dataClass);
    }

    @Override
    public void write(Object obj, HttpServletResponse response, ExportExcel responseExcel) {
        List<?> objList = (List<?>) obj;
        if (objList.isEmpty()) {
            throw new ExcelException("FlattenList 导出不支持空数据");
        }
        exportWithEngine(Collections.singletonList(objList), response, responseExcel);
    }

    private boolean hasFlattenListAnnotation(Class<?> clazz) {
        Field[] fields = clazz.getDeclaredFields();
        for (Field field : fields) {
            FlattenList flattenList = field.getAnnotation(FlattenList.class);
            if (flattenList != null) {
                return true;
            }
        }
        return false;
    }
}
