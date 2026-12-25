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

    /** 目标实体类类型 */
    private Class<T> dataClass;
    /** 指定读取的 Sheet 序号（0-based，与 sheetName 均为空时默认读首个 Sheet） */
    private Integer sheetNo;
    /** 指定读取的 Sheet 名称 */
    private String sheetName;
    /** 表头占用的行数（为空时按实体类 @ExcelProperty 层级自动推断） */
    private Integer headRowNumber;
    /** 加密 Excel 文件的解密密码 */
    private String password;
    /** 是否忽略空白行（默认 true） */
    private boolean ignoreEmptyRow = true;
    /** 单元格图片读取模式（AUTO / DRAWING / BASE64） */
    private ImportExcel.ImageReadMode imageReadMode = ImportExcel.ImageReadMode.AUTO;
    /** 自定义行解析与校验监听器实例（优先级高于 readListenerClass） */
    private ListAnalysisEventListener<T> readListener;
    /** 自定义行解析与校验监听器类型（默认 DefaultAnalysisEventListener） */
    private Class<? extends ListAnalysisEventListener<?>> readListenerClass = DefaultAnalysisEventListener.class;
    /** 按类型注册的自定义 Converter 列表 */
    private List<Class<? extends Converter>> converterClasses = new ArrayList<>();
    /** 按实例注册的自定义 Converter 列表 */
    private List<Converter<?>> converters = new ArrayList<>();
    /** 导入进度回调监听器 */
    private ImportProgressListener progressListener;
    /** 触发导入进度回调的行数间隔（默认每 100 行） */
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
