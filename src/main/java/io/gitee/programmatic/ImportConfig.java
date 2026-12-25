package io.gitee.programmatic;

import cn.idev.excel.converters.Converter;
import io.gitee.annotation.ImportExcel;
import io.gitee.handle.DefaultAnalysisEventListener;
import io.gitee.handle.ListAnalysisEventListener;
import io.gitee.listener.ImportProgressListener;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 编程式导入配置 - 对标 @ImportExcel 和 @ImportProgress 注解
 *
 * @param <T> 目标数据类型
 * @author HaiTao_G
 * @since 2.1.0
 */
@Data
@Accessors(chain = true)
public class ImportConfig<T> {

    private Class<T> dataClass;
    private Integer sheetNo;
    private String sheetName;
    private Integer headRowNumber;
    private String password;
    private boolean ignoreEmptyRow = true;
    private ImportExcel.ImageReadMode imageReadMode = ImportExcel.ImageReadMode.AUTO;
    private ListAnalysisEventListener<T> readListener;
    private Class<? extends ListAnalysisEventListener<?>> readListenerClass = DefaultAnalysisEventListener.class;
    private List<Class<? extends Converter>> converterClasses = new ArrayList<>();
    private List<Converter<?>> converters = new ArrayList<>();
    private ImportProgressListener progressListener;
    private int progressInterval = 100;
    /**
     * 运行时动态键值映射表（key -> (Java值 -> Excel标签)），配合 @ExcelMap(key = "...") 使用
     */
    private Map<String, Map<?, String>> mappings = new LinkedHashMap<>();

    /**
     * 添加运行时动态键值映射表
     */
    public ImportConfig<T> addMapping(String key, Map<?, String> mapping) {
        if (key != null && !key.isEmpty() && mapping != null) {
            this.mappings.put(key, mapping);
        }
        return this;
    }
}
