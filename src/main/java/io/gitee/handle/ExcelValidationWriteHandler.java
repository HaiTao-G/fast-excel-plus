package io.gitee.handle;

import cn.idev.excel.write.handler.SheetWriteHandler;
import cn.idev.excel.write.metadata.holder.WriteSheetHolder;
import cn.idev.excel.write.metadata.holder.WriteWorkbookHolder;
import io.gitee.annotation.ExcelValidation;
import io.gitee.annotation.ValidationType;
import io.gitee.mapping.FieldMappingMeta;
import io.gitee.mapping.MappingMetadataCache;
import io.gitee.service.ValidationOptionsProvider;
import io.gitee.util.ExcelColumnIndexResolver;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddressList;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.beans.BeanUtils;
import org.springframework.context.ApplicationContext;
import org.springframework.util.PropertyPlaceholderHelper;

import java.lang.reflect.Field;
import java.util.*;
import java.util.function.UnaryOperator;

/**
 * Excel 数据验证写处理器
 * <p>
 * 按 Sheet 独立解析 {@link ExcelValidation} 并生成 POI 数据校验规则：
 * <ul>
 *     <li>支持 {@code {key}} 占位符国际化（覆盖 {@code options}、错误提示与输入提示）</li>
 *     <li>支持 4 级下拉选项解析：编程式 {@code validationOptions} &gt; {@link ValidationOptionsProvider}
 *         &gt; 注解静态 {@code options} &gt; 同字段 {@code @ExcelDict}/{@code @ExcelMap}/{@code @ExcelEnum} 标签</li>
 *     <li>当下拉列表总长超过 Excel 255 字符上限或选项包含逗号时，自动降级为隐藏 Sheet 区域公式引用（兼容 SXSSF）</li>
 * </ul>
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-17
 */
@Slf4j
public class ExcelValidationWriteHandler implements SheetWriteHandler {

    private static final int MAX_EXPLICIT_LIST_CHARS = 255;
    static final String HIDDEN_SHEET_NAME = "_fep_validation_dict";

    private static final PropertyPlaceholderHelper PLACEHOLDER_HELPER =
            new PropertyPlaceholderHelper("{", "}", null, true);

    private final Class<?> defaultDataClass;
    private final Integer customFirstRow;
    private final int lastRow;
    private final ApplicationContext applicationContext;
    private final Map<String, List<String>> dynamicOptions;
    private final UnaryOperator<String> i18nResolver;
    private final Locale locale;

    /**
     * 构造数据验证写处理器（默认作用于表头下一行至 65535 行）
     */
    public ExcelValidationWriteHandler() {
        this(null, null, 65535, null, null, null, null);
    }

    /**
     * 使用指定实体类构造数据验证写处理器（默认作用于表头下一行至 65535 行）
     */
    public ExcelValidationWriteHandler(Class<?> dataClass) {
        this(dataClass, null, 65535, null, null, null, null);
    }

    /**
     * 使用指定实体类及自定义生效行范围（0-based）构造数据验证写处理器
     */
    public ExcelValidationWriteHandler(Class<?> dataClass, int firstRow, int lastRow) {
        this(dataClass, Math.max(0, firstRow), Math.max(Math.max(0, firstRow), lastRow), null, null, null, null);
    }

    /**
     * 使用完整上下文构造数据验证写处理器（支持动态下拉选项、国际化解析与多级表头自动起始行）
     *
     * @param dataClass          默认实体类
     * @param customFirstRow     自定义起始行（0-based）；为 null 时自动按当前 Sheet 表头行数确定
     * @param lastRow            结束行（0-based）
     * @param applicationContext 可选的 Spring ApplicationContext（用于解析 {@link ValidationOptionsProvider} Bean）
     * @param dynamicOptions     可选的编程式动态下拉选项表（key -> 选项列表）
     * @param i18nResolver       可选的国际化占位符解析器（输入 key，返回译文；返回 null 时保留原占位符）
     * @param locale             当前导出语种（为空时回退系统默认 Locale）
     */
    public ExcelValidationWriteHandler(Class<?> dataClass,
                                       Integer customFirstRow,
                                       int lastRow,
                                       ApplicationContext applicationContext,
                                       Map<String, List<String>> dynamicOptions,
                                       UnaryOperator<String> i18nResolver,
                                       Locale locale) {
        this.defaultDataClass = dataClass;
        this.customFirstRow = customFirstRow != null ? Math.max(0, customFirstRow) : null;
        this.lastRow = lastRow >= 0 ? lastRow : 65535;
        this.applicationContext = applicationContext;
        this.dynamicOptions = dynamicOptions != null ? dynamicOptions : Collections.emptyMap();
        this.i18nResolver = i18nResolver;
        this.locale = locale != null ? locale : Locale.getDefault();
    }

    /**
     * Sheet 创建后扫描字段上的 {@link ExcelValidation} 注解并向对应列写入下拉列表、数值/日期/长度区间或公式约束
     */
    @Override
    public void afterSheetCreate(WriteWorkbookHolder writeWorkbookHolder, WriteSheetHolder writeSheetHolder) {
        Class<?> clazz = writeSheetHolder.getClazz() != null ? writeSheetHolder.getClazz() : defaultDataClass;
        if (clazz == null) {
            return;
        }
        Map<Integer, FieldValidationEntry> validations = resolveValidations(writeSheetHolder, clazz);
        if (validations.isEmpty()) {
            return;
        }

        Sheet sheet = writeSheetHolder.getSheet();
        DataValidationHelper helper = sheet.getDataValidationHelper();
        int effectiveFirstRow = customFirstRow != null
                ? customFirstRow
                : ExcelColumnIndexResolver.resolveHeadRowNumber(writeSheetHolder);
        int effectiveLastRow = Math.max(effectiveFirstRow, lastRow);

        Map<ProviderCacheKey, List<String>> providerCache = new HashMap<>();

        for (Map.Entry<Integer, FieldValidationEntry> entry : validations.entrySet()) {
            int columnIndex = entry.getKey();
            FieldValidationEntry item = entry.getValue();
            ExcelValidation validation = item.validation;
            try {
                DataValidationConstraint constraint = createConstraint(
                        sheet, helper, item.field, validation, columnIndex, effectiveFirstRow, providerCache);
                if (constraint == null) {
                    continue;
                }
                CellRangeAddressList regions = new CellRangeAddressList(
                        effectiveFirstRow, effectiveLastRow, columnIndex, columnIndex);
                DataValidation dataValidation = helper.createValidation(constraint, regions);

                String resolvedErrorTitle = resolveText(validation.errorTitle());
                String resolvedErrorMessage = resolveText(validation.errorMessage());
                if (validation.showErrorBox()) {
                    dataValidation.setShowErrorBox(true);
                    dataValidation.setErrorStyle(DataValidation.ErrorStyle.STOP);
                    dataValidation.createErrorBox(resolvedErrorTitle, resolvedErrorMessage);
                } else if (!resolvedErrorMessage.isEmpty()) {
                    dataValidation.setShowErrorBox(true);
                    dataValidation.setErrorStyle(DataValidation.ErrorStyle.WARNING);
                    dataValidation.createErrorBox(resolvedErrorTitle, resolvedErrorMessage);
                } else {
                    dataValidation.setShowErrorBox(false);
                }

                String resolvedPromptMessage = resolveText(validation.promptMessage());
                if (validation.showPromptBox() && !resolvedPromptMessage.isEmpty()) {
                    dataValidation.setShowPromptBox(true);
                    dataValidation.createPromptBox(resolveText(validation.promptTitle()), resolvedPromptMessage);
                }

                sheet.addValidationData(dataValidation);
            } catch (Exception e) {
                log.error("Failed to add validation for column {}", columnIndex, e);
            }
        }
    }

    private Map<Integer, FieldValidationEntry> resolveValidations(WriteSheetHolder writeSheetHolder, Class<?> clazz) {
        Map<Integer, FieldValidationEntry> map = new LinkedHashMap<>();
        for (Map.Entry<Field, Integer> entry : ExcelColumnIndexResolver.resolveFieldColumnIndexes(writeSheetHolder, clazz).entrySet()) {
            Field field = entry.getKey();
            ExcelValidation ann = field.getAnnotation(ExcelValidation.class);
            if (ann != null && ann.enabled()) {
                map.put(entry.getValue(), new FieldValidationEntry(field, ann));
            }
        }
        return map;
    }

    private DataValidationConstraint createConstraint(Sheet sheet,
                                                      DataValidationHelper helper,
                                                      Field field,
                                                      ExcelValidation validation,
                                                      int columnIndex,
                                                      int startRow,
                                                      Map<ProviderCacheKey, List<String>> providerCache) {
        ValidationType type = validation.type();
        switch (type) {
            case LIST: {
                List<String> options = resolveListOptions(field, validation, providerCache);
                if (options.isEmpty()) {
                    return null;
                }
                int totalLen = String.join(",", options).length();
                boolean hasCommaInOption = false;
                for (String opt : options) {
                    if (opt.indexOf(',') >= 0) {
                        hasCommaInOption = true;
                        break;
                    }
                }
                if (totalLen > MAX_EXPLICIT_LIST_CHARS || hasCommaInOption) {
                    return createHiddenSheetListConstraint(sheet, helper, options);
                }
                return helper.createExplicitListConstraint(options.toArray(new String[0]));
            }
            case NUMBER_RANGE:
            case INTEGER:
            case DECIMAL: {
                int validationType = type == ValidationType.INTEGER
                        ? DataValidationConstraint.ValidationType.INTEGER
                        : DataValidationConstraint.ValidationType.DECIMAL;
                boolean hasMin = validation.min() != Double.MIN_VALUE && !Double.isInfinite(validation.min());
                boolean hasMax = validation.max() != Double.MAX_VALUE && !Double.isInfinite(validation.max());
                String minStr = formatNumber(validation.min(), type == ValidationType.INTEGER);
                String maxStr = formatNumber(validation.max(), type == ValidationType.INTEGER);

                if (hasMin && hasMax) {
                    return helper.createNumericConstraint(validationType,
                            DataValidationConstraint.OperatorType.BETWEEN, minStr, maxStr);
                }
                if (hasMin) {
                    return helper.createNumericConstraint(validationType,
                            DataValidationConstraint.OperatorType.GREATER_OR_EQUAL, minStr, null);
                }
                if (hasMax) {
                    return helper.createNumericConstraint(validationType,
                            DataValidationConstraint.OperatorType.LESS_OR_EQUAL, maxStr, null);
                }
                return null;
            }
            case DATE: {
                // XSSF 中 createDateConstraint 忽略 dateFormat，直接传 Excel 日期序列值避免 "1900-01-01" 被当算术减法
                if (sheet instanceof HSSFSheet) {
                    return helper.createDateConstraint(DataValidationConstraint.OperatorType.BETWEEN,
                            "1900-01-01", "2099-12-31", "yyyy-MM-dd");
                }
                return helper.createDateConstraint(DataValidationConstraint.OperatorType.BETWEEN,
                        "1", "73050", validation.dateFormat());
            }
            case TIME:
                return helper.createTimeConstraint(DataValidationConstraint.OperatorType.BETWEEN,
                        "00:00:00", "23:59:59");
            case TEXT_LENGTH: {
                if (validation.minLength() > 0 && validation.maxLength() < Integer.MAX_VALUE) {
                    return helper.createTextLengthConstraint(DataValidationConstraint.OperatorType.BETWEEN,
                            String.valueOf(validation.minLength()), String.valueOf(validation.maxLength()));
                }
                if (validation.minLength() > 0) {
                    return helper.createTextLengthConstraint(DataValidationConstraint.OperatorType.GREATER_OR_EQUAL,
                            String.valueOf(validation.minLength()), null);
                }
                if (validation.maxLength() < Integer.MAX_VALUE) {
                    return helper.createTextLengthConstraint(DataValidationConstraint.OperatorType.LESS_OR_EQUAL,
                            String.valueOf(validation.maxLength()), null);
                }
                return null;
            }
            case FORMULA: {
                if (validation.formula().isEmpty()) {
                    return null;
                }
                String currentCell = CellReference.convertNumToColString(columnIndex) + (startRow + 1);
                String formula = validation.formula().replace("{current_cell}", currentCell);
                return helper.createCustomConstraint(formula);
            }
            case ANY:
                return helper.createCustomConstraint("TRUE");
            default:
                log.warn("Unsupported validation type: {}", type);
                return null;
        }
    }

    /**
     * 按 4 级优先级解析下拉列表选项：
     * 1. 编程式 validationOptions
     * 2. @ExcelValidation(optionsProvider)
     * 3. @ExcelValidation(options) 静态数组
     * 4. 同字段 @ExcelDict / @ExcelMap / @ExcelEnum 映射标签
     */
    private List<String> resolveListOptions(Field field,
                                            ExcelValidation validation,
                                            Map<ProviderCacheKey, List<String>> providerCache) {
        String effectiveKey = (validation.optionsKey() != null && !validation.optionsKey().isEmpty())
                ? validation.optionsKey()
                : field.getName();

        Collection<String> rawOptions = null;

        // 1. 编程式动态传入
        if (!dynamicOptions.isEmpty()) {
            List<String> fromConfig = dynamicOptions.get(effectiveKey);
            if (fromConfig != null && !fromConfig.isEmpty()) {
                rawOptions = fromConfig;
            }
        }

        // 2. 动态 OptionsProvider
        if ((rawOptions == null || rawOptions.isEmpty())
                && validation.optionsProvider() != ValidationOptionsProvider.NoneOptionsProvider.class) {
            rawOptions = resolveFromProvider(validation.optionsProvider(), effectiveKey, field, providerCache);
        }

        // 3. 静态 options 数组
        if ((rawOptions == null || rawOptions.isEmpty()) && validation.options().length > 0) {
            rawOptions = Arrays.asList(validation.options());
        }

        // 4. 自动联动同字段映射注解（@ExcelDict / @ExcelMap / @ExcelEnum）
        if (rawOptions == null || rawOptions.isEmpty()) {
            FieldMappingMeta meta = MappingMetadataCache.getFieldMeta(field);
            if (meta != null) {
                rawOptions = meta.getAllLabels();
            }
        }

        if (rawOptions == null || rawOptions.isEmpty()) {
            return Collections.emptyList();
        }

        // 过滤空项、解析 {key} 国际化占位符并去重保序
        Set<String> resolved = new LinkedHashSet<>(rawOptions.size() * 2);
        for (String item : rawOptions) {
            if (item == null) {
                continue;
            }
            String translated = resolveText(item).trim();
            if (!translated.isEmpty()) {
                resolved.add(translated);
            }
        }
        return new ArrayList<>(resolved);
    }

    private List<String> resolveFromProvider(Class<? extends ValidationOptionsProvider> providerClass,
                                             String key,
                                             Field field,
                                             Map<ProviderCacheKey, List<String>> providerCache) {
        ProviderCacheKey cacheKey = new ProviderCacheKey(providerClass, key, field);
        if (providerCache.containsKey(cacheKey)) {
            return providerCache.get(cacheKey);
        }

        ValidationOptionsProvider provider = null;
        if (applicationContext != null) {
            try {
                provider = applicationContext.getBean(providerClass);
            } catch (Exception ignored) {
                // 非 Spring Bean，降级为无参构造实例化
            }
        }
        if (provider == null) {
            try {
                provider = BeanUtils.instantiateClass(providerClass);
            } catch (Exception e) {
                log.warn("Failed to instantiate ValidationOptionsProvider: {}", providerClass.getName(), e);
                providerCache.put(cacheKey, Collections.emptyList());
                return Collections.emptyList();
            }
        }

        List<String> result;
        try {
            List<String> provided = provider.getOptions(key, field, locale);
            result = provided != null ? provided : Collections.emptyList();
        } catch (Exception e) {
            log.warn("ValidationOptionsProvider [{}] failed for key [{}]: {}",
                    providerClass.getName(), key, e.getMessage(), e);
            result = Collections.emptyList();
        }
        providerCache.put(cacheKey, result);
        return result;
    }

    /**
     * 将超长或含逗号的下拉选项写入隐藏字典 Sheet，并生成区域公式引用约束（兼容 SXSSF 流式模式）
     */
    private DataValidationConstraint createHiddenSheetListConstraint(Sheet sheet,
                                                                     DataValidationHelper helper,
                                                                     List<String> options) {
        Workbook workbook = sheet.getWorkbook();
        // SXSSF 模式下直接在底层 XSSFWorkbook 创建隐藏字典 Sheet，避免 SXSSF 滑动窗口刷盘导致多列写入冲突
        Workbook targetWorkbook = (workbook instanceof SXSSFWorkbook)
                ? ((SXSSFWorkbook) workbook).getXSSFWorkbook()
                : workbook;

        Sheet hiddenSheet = targetWorkbook.getSheet(HIDDEN_SHEET_NAME);
        if (hiddenSheet == null) {
            hiddenSheet = targetWorkbook.createSheet(HIDDEN_SHEET_NAME);
            int hiddenIndex = targetWorkbook.getSheetIndex(hiddenSheet);
            targetWorkbook.setSheetHidden(hiddenIndex, true);
        }

        Row firstRow = hiddenSheet.getRow(0);
        int dictColIndex = (firstRow == null || firstRow.getLastCellNum() < 0) ? 0 : firstRow.getLastCellNum();

        for (int i = 0; i < options.size(); i++) {
            Row row = hiddenSheet.getRow(i);
            if (row == null) {
                row = hiddenSheet.createRow(i);
            }
            Cell cell = row.createCell(dictColIndex);
            cell.setCellValue(options.get(i));
        }

        String colLetter = CellReference.convertNumToColString(dictColIndex);
        String formula = "'" + HIDDEN_SHEET_NAME + "'!$" + colLetter + "$1:$" + colLetter + "$" + options.size();
        return helper.createFormulaListConstraint(formula);
    }

    private String resolveText(String text) {
        if (text == null || text.isEmpty() || i18nResolver == null || text.indexOf('{') < 0) {
            return text != null ? text : "";
        }
        return PLACEHOLDER_HELPER.replacePlaceholders(text, i18nResolver::apply);
    }

    private String formatNumber(double value, boolean asInteger) {
        return asInteger ? String.valueOf((long) value) : String.valueOf(value);
    }

    private static final class FieldValidationEntry {
        private final Field field;
        private final ExcelValidation validation;

        private FieldValidationEntry(Field field, ExcelValidation validation) {
            this.field = field;
            this.validation = validation;
        }
    }

    private static final class ProviderCacheKey {
        private final Class<?> providerClass;
        private final String key;
        private final Field field;

        private ProviderCacheKey(Class<?> providerClass, String key, Field field) {
            this.providerClass = providerClass;
            this.key = key;
            this.field = field;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof ProviderCacheKey)) return false;
            ProviderCacheKey that = (ProviderCacheKey) o;
            return providerClass == that.providerClass
                    && Objects.equals(key, that.key)
                    && Objects.equals(field, that.field);
        }

        @Override
        public int hashCode() {
            return Objects.hash(providerClass, key, field);
        }
    }
}
