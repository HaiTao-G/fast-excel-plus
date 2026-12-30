package io.gitee.handle;

import cn.idev.excel.annotation.ExcelProperty;
import io.gitee.annotation.*;
import io.gitee.convert.DictConverter;
import io.gitee.programmatic.ExcelExportEngine;
import io.gitee.programmatic.FastExcelPlus;
import io.gitee.service.DictService;
import io.gitee.service.ValidationOptionsProvider;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apache.poi.ss.usermodel.DataValidationConstraint;
import org.apache.poi.xssf.usermodel.XSSFDataValidation;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.context.support.StaticMessageSource;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * @ExcelValidation 国际化、动态选项提供者、映射联动及超长隐藏 Sheet 降级测试
 */
class ExcelValidationEnhancementTest {

    // ========== 1. 占位符国际化 + FORMULA {current_cell} 兼容 ==========

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class I18nValidationRow {
        @ExcelProperty("{col.gender}")
        @ExcelValidation(
                type = ValidationType.LIST,
                options = {"{gender.male}", "{gender.female}", "{unmatched.keep}"},
                errorTitle = "{err.title}",
                errorMessage = "{err.gender}",
                promptTitle = "{prompt.title}",
                promptMessage = "{prompt.gender}",
                showPromptBox = true
        )
        private String gender;

        @ExcelProperty("{col.age}")
        @ExcelValidation(type = ValidationType.FORMULA, formula = "{current_cell}>=18", errorMessage = "{err.age}")
        private Integer age;
    }

    @Test
    void testPlaceholderI18nWithCustomResolverAndSpringMessageSource() throws Exception {
        Map<String, String> enMessages = new HashMap<>();
        enMessages.put("gender.male", "Male");
        enMessages.put("gender.female", "Female");
        enMessages.put("err.title", "Validation Error");
        enMessages.put("err.gender", "Please choose Male or Female");
        enMessages.put("prompt.title", "Input Hint");
        enMessages.put("prompt.gender", "Select gender");
        enMessages.put("err.age", "Age must be >= 18");

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(Collections.singletonList(new I18nValidationRow("Male", 20)))
                .dataClass(I18nValidationRow.class)
                .i18nResolver(enMessages::get)
                .writeTo(bos);

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bos.toByteArray()))) {
            List<XSSFDataValidation> validations = wb.getSheetAt(0).getDataValidations();
            assertEquals(2, validations.size());

            XSSFDataValidation genderVal = validations.get(0);
            assertArrayEquals(new String[]{"Male", "Female", "{unmatched.keep}"},
                    genderVal.getValidationConstraint().getExplicitListValues());
            assertEquals("Validation Error", genderVal.getErrorBoxTitle());
            assertEquals("Please choose Male or Female", genderVal.getErrorBoxText());
            assertEquals("Input Hint", genderVal.getPromptBoxTitle());
            assertEquals("Select gender", genderVal.getPromptBoxText());

            XSSFDataValidation ageVal = validations.get(1);
            assertEquals("B2>=18", ageVal.getValidationConstraint().getFormula1());
            assertEquals("Age must be >= 18", ageVal.getErrorBoxText());
        }

        // Spring ApplicationContext + MessageSource 自动适配（无需手动传 i18nResolver，表头与校验同步按 Locale 翻译）
        StaticApplicationContext ctx = new StaticApplicationContext();
        StaticMessageSource ms = ctx.getStaticMessageSource();
        ms.addMessage("col.gender", Locale.US, "Gender");
        ms.addMessage("col.age", Locale.US, "Age");
        ms.addMessage("gender.male", Locale.US, "Man");
        ms.addMessage("gender.female", Locale.US, "Woman");
        ms.addMessage("err.title", Locale.US, "Error");
        ms.addMessage("err.gender", Locale.US, "Invalid gender");
        ctx.refresh();

        ExcelExportEngine engine = new ExcelExportEngine();
        engine.setApplicationContext(ctx);

        ByteArrayOutputStream springBos = new ByteArrayOutputStream();
        FastExcelPlus.export(Collections.singletonList(new I18nValidationRow("Man", 20)))
                .engine(engine)
                .dataClass(I18nValidationRow.class)
                .i18nHeader(true)
                .locale(Locale.US)
                .writeTo(springBos);

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(springBos.toByteArray()))) {
            XSSFSheet sheet = wb.getSheetAt(0);
            assertEquals("Gender", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("Age", sheet.getRow(0).getCell(1).getStringCellValue());
            XSSFDataValidation genderVal = sheet.getDataValidations().get(0);
            assertArrayEquals(new String[]{"Man", "Woman", "{unmatched.keep}"},
                    genderVal.getValidationConstraint().getExplicitListValues());
            assertEquals("Invalid gender", genderVal.getErrorBoxText());
        }
    }

    // ========== 2. ValidationOptionsProvider + 编程式覆盖 + 映射注解自动复用 ==========

    public static class LocaleCountryOptionsProvider implements ValidationOptionsProvider {
        @Override
        public List<String> getOptions(String key, Field field, Locale locale) {
            if (Locale.US.equals(locale)) {
                return Arrays.asList("China", "United States", "Japan");
            }
            return Arrays.asList("中国", "美国", "日本");
        }
    }

    public enum StatusEnum {
        ACTIVE("启用"),
        DISABLED("禁用");
        private final String label;
        StatusEnum(String label) { this.label = label; }
        public String getLabel() { return label; }
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DynamicAndMappingRow {
        @ExcelProperty("国家")
        @ExcelValidation(type = ValidationType.LIST, optionsProvider = LocaleCountryOptionsProvider.class, optionsKey = "country_key")
        private String country;

        @ExcelProperty("部门")
        @ExcelMap(key = "dept")
        @ExcelValidation(type = ValidationType.LIST)
        private Long deptId;

        @ExcelProperty("状态")
        @ExcelEnum(labelField = "label")
        @ExcelValidation(type = ValidationType.LIST)
        private StatusEnum status;

        @ExcelProperty("字典角色")
        @ExcelDict(dictType = "sys_role")
        @ExcelValidation(type = ValidationType.LIST)
        private String role;
    }

    @Test
    void testDynamicProviderPriorityAndMappingReuse() throws Exception {
        DictService prevDict = DictConverter.getDictService();
        DictConverter.setDictService(new DictService() {
            @Override
            public String getLabel(String dictType, String dictValue) {
                return "admin".equals(dictValue) ? "Admin" : dictValue;
            }
            @Override
            public String getValue(String dictType, String dictLabel) {
                return "Admin".equals(dictLabel) ? "admin" : dictLabel;
            }
            @Override
            public List<String> getLabels(String dictType) {
                return "sys_role".equals(dictType) ? Arrays.asList("Admin", "Editor", "Viewer") : Collections.emptyList();
            }
        });

        try {
            Map<Long, String> deptMap = new LinkedHashMap<>();
            deptMap.put(1L, "Engineering");
            deptMap.put(2L, "Product");

            // 1) Provider 按 Locale.US 返回 + 映射自动复用
            ByteArrayOutputStream bos1 = new ByteArrayOutputStream();
            FastExcelPlus.export(Collections.singletonList(new DynamicAndMappingRow("China", 1L, StatusEnum.ACTIVE, "admin")))
                    .dataClass(DynamicAndMappingRow.class)
                    .locale(Locale.US)
                    .mapping("dept", deptMap)
                    .writeTo(bos1);

            try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bos1.toByteArray()))) {
                List<XSSFDataValidation> vals = wb.getSheetAt(0).getDataValidations();
                assertEquals(4, vals.size());
                assertArrayEquals(new String[]{"China", "United States", "Japan"},
                        vals.get(0).getValidationConstraint().getExplicitListValues());
                assertArrayEquals(new String[]{"Engineering", "Product"},
                        vals.get(1).getValidationConstraint().getExplicitListValues());
                assertArrayEquals(new String[]{"启用", "禁用"},
                        vals.get(2).getValidationConstraint().getExplicitListValues());
                assertArrayEquals(new String[]{"Admin", "Editor", "Viewer"},
                        vals.get(3).getValidationConstraint().getExplicitListValues());
            }

            // 2) 编程式 validationOptions 优先级高于 optionsProvider
            ByteArrayOutputStream bos2 = new ByteArrayOutputStream();
            FastExcelPlus.export(Collections.singletonList(new DynamicAndMappingRow("Germany", 1L, StatusEnum.ACTIVE, "admin")))
                    .dataClass(DynamicAndMappingRow.class)
                    .locale(Locale.US)
                    .mapping("dept", deptMap)
                    .validationOptions("country_key", "Germany", "France")
                    .writeTo(bos2);

            try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bos2.toByteArray()))) {
                XSSFDataValidation countryVal = wb.getSheetAt(0).getDataValidations().get(0);
                assertArrayEquals(new String[]{"Germany", "France"},
                        countryVal.getValidationConstraint().getExplicitListValues());
            }
        } finally {
            DictConverter.setDictService(prevDict);
        }
    }

    // ========== 3. 超 255 字符与含逗号选项自动降级隐藏 Sheet（SXSSF 多列超过 150 项不刷盘报错） ==========

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LongListRow {
        @ExcelProperty("长下拉列A")
        @ExcelValidation(type = ValidationType.LIST)
        private String colA;

        @ExcelProperty("长下拉列B")
        @ExcelValidation(type = ValidationType.LIST)
        private String colB;

        @ExcelProperty("含逗号选项")
        @ExcelValidation(type = ValidationType.LIST, options = {"New York, US", "London, UK"})
        private String city;
    }

    @Test
    void testLongOptionsAndCommaOptionsUseHiddenSheetInSxssfMode() throws Exception {
        List<String> longOptsA = new ArrayList<>();
        List<String> longOptsB = new ArrayList<>();
        for (int i = 1; i <= 150; i++) {
            longOptsA.add("Department-Option-Alpha-" + i);
            longOptsB.add("Category-Option-Beta-" + i);
        }

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(Collections.singletonList(new LongListRow(longOptsA.get(0), longOptsB.get(0), "New York, US")))
                .dataClass(LongListRow.class)
                .inMemory(false) // 验证 SXSSF 流式模式多列 > 100 行字典写入无异常
                .validationOptions("colA", longOptsA)
                .validationOptions("colB", longOptsB)
                .writeTo(bos);

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bos.toByteArray()))) {
            XSSFSheet dataSheet = wb.getSheetAt(0);
            XSSFSheet hiddenSheet = wb.getSheet(ExcelValidationWriteHandler.HIDDEN_SHEET_NAME);
            assertNotNull(hiddenSheet, "超长或含逗号选项应创建隐藏字典 Sheet");
            assertTrue(wb.isSheetHidden(wb.getSheetIndex(hiddenSheet)), "字典 Sheet 必须为隐藏状态");

            List<XSSFDataValidation> vals = dataSheet.getDataValidations();
            assertEquals(3, vals.size());
            assertEquals(DataValidationConstraint.ValidationType.LIST, vals.get(0).getValidationConstraint().getValidationType());
            assertEquals("'_fep_validation_dict'!$A$1:$A$150", vals.get(0).getValidationConstraint().getFormula1());
            assertEquals("'_fep_validation_dict'!$B$1:$B$150", vals.get(1).getValidationConstraint().getFormula1());
            assertEquals("'_fep_validation_dict'!$C$1:$C$2", vals.get(2).getValidationConstraint().getFormula1());

            assertEquals("Department-Option-Alpha-150", hiddenSheet.getRow(149).getCell(0).getStringCellValue());
            assertEquals("Category-Option-Beta-150", hiddenSheet.getRow(149).getCell(1).getStringCellValue());
            assertEquals("New York, US", hiddenSheet.getRow(0).getCell(2).getStringCellValue());
        }
    }

    // ========== 4. 多级表头默认起始行自动适配 ==========

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MultiHeadValidationRow {
        @ExcelProperty({"基本信息", "性别"})
        @ExcelValidation(type = ValidationType.LIST, options = {"男", "女"})
        private String gender;
    }

    @Test
    void testMultiLevelHeaderDefaultValidationStartRow() throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(Collections.singletonList(new MultiHeadValidationRow("男")))
                .dataClass(MultiHeadValidationRow.class)
                .writeTo(bos);

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bos.toByteArray()))) {
            XSSFDataValidation val = wb.getSheetAt(0).getDataValidations().get(0);
            assertEquals(2, val.getRegions().getCellRangeAddress(0).getFirstRow(),
                    "两级表头未显式指定 validationStartRow 时应从第 2 行(0-based)开始生效");
        }
    }
}
