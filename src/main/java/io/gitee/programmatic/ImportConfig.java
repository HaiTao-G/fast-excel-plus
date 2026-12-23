package io.gitee.programmatic;

import cn.idev.excel.converters.Converter;
import io.gitee.annotation.ImportExcel;
import io.gitee.handle.DefaultAnalysisEventListener;
import io.gitee.handle.ListAnalysisEventListener;
import io.gitee.listener.ImportProgressListener;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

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
}
