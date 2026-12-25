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

    /** Sheet 序号（0-based，-1 表示按添加顺序递增） */
    private int sheetNo = -1;
    /** Sheet 名称 */
    private String sheetName = "Sheet1";
    /** 当前 Sheet 绑定的实体数据类型（用于解析表头与字段注解） */
    private Class<?> dataClass;
    /** 当前 Sheet 待写入的数据行集合 */
    private List<?> data = new ArrayList<>();
    /** 当前 Sheet 仅导出的字段名白名单 */
    private List<String> includes = new ArrayList<>();
    /** 当前 Sheet 需排除的字段名黑名单 */
    private List<String> excludes = new ArrayList<>();
    /** 是否仅导出标注了 @ExcelProperty 的字段 */
    private boolean onlyExcelProperty = false;
    /** 是否自动合并标注了 @ExcelMerge 字段的连续相同值单元格 */
    private boolean autoMerge = false;
    /** 数据验证规则起始行（0-based，-1 表示自动从表头下一行开始） */
    private int validationStartRow = -1;
    /** 数据验证规则结束行（0-based，-1 表示默认覆盖至 65535 行） */
    private int validationEndRow = -1;
    /** 当前 Sheet 专属的自定义表头生成器类型 */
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
