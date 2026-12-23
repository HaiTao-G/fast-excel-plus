package io.gitee.handle;

import io.gitee.annotation.ExportExcel;
import io.gitee.annotation.FlattenProperty;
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
 * FlattenProperty 处理器
 * <p>
 * 自动检测实体类中的 @FlattenProperty 注解，并委托给 ExcelExportEngine 处理嵌套对象展开
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-21
 */
public class FlattenPropertyWriteHandler extends AbstractSheetWriteHandler {

    public FlattenPropertyWriteHandler(ExcelConfigProperties configProperties,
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
        return hasFlattenPropertyAnnotation(dataClass);
    }

    @Override
    public void write(Object obj, HttpServletResponse response, ExportExcel responseExcel) {
        List<?> objList = (List<?>) obj;
        if (objList.isEmpty()) {
            throw new ExcelException("FlattenProperty 导出不支持空数据");
        }
        exportWithEngine(Collections.singletonList(objList), response, responseExcel);
    }

    private boolean hasFlattenPropertyAnnotation(Class<?> clazz) {
        Field[] fields = clazz.getDeclaredFields();
        for (Field field : fields) {
            FlattenProperty flattenProperty = field.getAnnotation(FlattenProperty.class);
            if (flattenProperty != null) {
                return true;
            }
        }
        return false;
    }
}
