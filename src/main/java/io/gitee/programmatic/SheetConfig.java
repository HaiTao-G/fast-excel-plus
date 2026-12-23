package io.gitee.programmatic;

import io.gitee.annotation.Sheet;
import io.gitee.head.HeadGenerator;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 编程式导出 Sheet 配置 - 对标 @Sheet 注解
 *
 * @author HaiTao_G
 * @since 2.1.0
 */
@Data
@Accessors(chain = true)
public class SheetConfig {

    private int sheetNo = -1;
    private String sheetName = "Sheet1";
    private Class<?> dataClass;
    private List<?> data = new ArrayList<>();
    private List<String> includes = new ArrayList<>();
    private List<String> excludes = new ArrayList<>();
    private boolean onlyExcelProperty = false;
    private boolean autoMerge = false;
    private int validationStartRow = -1;
    private int validationEndRow = -1;
    private Class<? extends HeadGenerator> headGenerateClass;

    /**
     * 从 @Sheet 注解构建配置对象
     */
    public static SheetConfig fromAnnotation(Sheet annotation, List<?> data) {
        SheetConfig config = new SheetConfig();
        config.setSheetNo(annotation.sheetNo());
        config.setSheetName(annotation.sheetName());
        List<?> safeData = data != null ? data : Collections.emptyList();
        config.setData(safeData);
        if (!safeData.isEmpty()) {
            config.setDataClass(safeData.get(0).getClass());
        } else if (annotation.clazz() != Void.class) {
            config.setDataClass(annotation.clazz());
        }
        if (annotation.includes().length > 0) {
            config.getIncludes().addAll(Arrays.asList(annotation.includes()));
        }
        if (annotation.excludes().length > 0) {
            config.getExcludes().addAll(Arrays.asList(annotation.excludes()));
        }
        config.setOnlyExcelProperty(annotation.onlyExcelProperty());
        config.setAutoMerge(annotation.autoMerge());
        config.setValidationStartRow(annotation.validationStartRow());
        config.setValidationEndRow(annotation.validationEndRow());
        config.setHeadGenerateClass(annotation.headGenerateClass());
        return config;
    }
}
