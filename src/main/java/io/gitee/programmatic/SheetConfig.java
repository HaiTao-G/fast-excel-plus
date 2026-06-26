package io.gitee.programmatic;

import io.gitee.head.HeadGenerator;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 编程式导出 Sheet 配置 - 对标 @Sheet 注解
 *
 * @author HaiTao_G
 * @since 2.1.0
 */
@Data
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
}
