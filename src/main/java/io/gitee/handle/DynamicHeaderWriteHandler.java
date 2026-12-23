package io.gitee.handle;

import io.gitee.annotation.DynamicHeaders;
import io.gitee.annotation.ExportExcel;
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
 * DynamicHeader 处理器
 * <p>
 * 自动检测实体类中的 @DynamicHeaders 注解，并委托给 ExcelExportEngine 处理动态表头
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-21
 */
public class DynamicHeaderWriteHandler extends AbstractSheetWriteHandler {

    public DynamicHeaderWriteHandler(ExcelConfigProperties configProperties,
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
        return hasDynamicHeadersAnnotation(dataClass);
    }

    @Override
    public void write(Object obj, HttpServletResponse response, ExportExcel responseExcel) {
        List<?> objList = (List<?>) obj;
        if (objList.isEmpty()) {
            throw new ExcelException("DynamicHeaders 导出不支持空数据");
        }
        exportWithEngine(Collections.singletonList(objList), response, responseExcel);
    }

    private boolean hasDynamicHeadersAnnotation(Class<?> clazz) {
        Field[] fields = clazz.getDeclaredFields();
        for (Field field : fields) {
            DynamicHeaders dynamicHeaders = field.getAnnotation(DynamicHeaders.class);
            if (dynamicHeaders != null && dynamicHeaders.enabled()) {
                return true;
            }
        }
        return false;
    }
}
