package io.gitee.handle;

import cn.idev.excel.write.handler.SheetWriteHandler;
import cn.idev.excel.write.metadata.holder.WriteSheetHolder;
import cn.idev.excel.write.metadata.holder.WriteWorkbookHolder;
import io.gitee.annotation.ExcelValidation;
import io.gitee.annotation.ValidationType;
import io.gitee.util.ExcelColumnIndexResolver;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.hssf.usermodel.HSSFSheet;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddressList;
import org.apache.poi.ss.util.CellReference;

import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Excel 数据验证写处理器
 * <p>
 * 按 Sheet 独立解析 {@link ExcelValidation} 并生成 POI 数据校验规则。
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-17
 */
@Slf4j
public class ExcelValidationWriteHandler implements SheetWriteHandler {

    private static final int MAX_EXPLICIT_LIST_CHARS = 255;

    private final Class<?> defaultDataClass;
    private final int firstRow;
    private final int lastRow;
    private final boolean explicitRowRange;

    /**
     * 构造数据验证写处理器（默认作用于表头下一行至 65535 行）
     */
    public ExcelValidationWriteHandler() {
        this.defaultDataClass = null;
        this.firstRow = 1;
        this.lastRow = 65535;
        this.explicitRowRange = false;
    }

    /**
     * 使用指定实体类构造数据验证写处理器（默认作用于表头下一行至 65535 行）
     */
    public ExcelValidationWriteHandler(Class<?> dataClass) {
        this.defaultDataClass = dataClass;
        this.firstRow = 1;
        this.lastRow = 65535;
        this.explicitRowRange = false;
    }

    /**
     * 使用指定实体类及自定义生效行范围（0-based）构造数据验证写处理器
     */
    public ExcelValidationWriteHandler(Class<?> dataClass, int firstRow, int lastRow) {
        this.defaultDataClass = dataClass;
        this.firstRow = Math.max(0, firstRow);
        this.lastRow = Math.max(this.firstRow, lastRow);
        this.explicitRowRange = true;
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
        Map<Integer, ExcelValidation> validations = resolveValidations(writeSheetHolder, clazz);
        if (validations.isEmpty()) {
            return;
        }

        Sheet sheet = writeSheetHolder.getSheet();
        DataValidationHelper helper = sheet.getDataValidationHelper();
        int effectiveFirstRow = explicitRowRange
                ? firstRow
                : ExcelColumnIndexResolver.resolveHeadRowNumber(writeSheetHolder);
        int effectiveLastRow = Math.max(effectiveFirstRow, lastRow);

        for (Map.Entry<Integer, ExcelValidation> entry : validations.entrySet()) {
            int columnIndex = entry.getKey();
            ExcelValidation validation = entry.getValue();
            try {
                DataValidationConstraint constraint = createConstraint(
                        sheet, helper, validation, columnIndex, effectiveFirstRow);
                if (constraint == null) {
                    continue;
                }
                CellRangeAddressList regions = new CellRangeAddressList(
                        effectiveFirstRow, effectiveLastRow, columnIndex, columnIndex);
                DataValidation dataValidation = helper.createValidation(constraint, regions);

                if (validation.showErrorBox()) {
                    dataValidation.setShowErrorBox(true);
                    dataValidation.setErrorStyle(DataValidation.ErrorStyle.STOP);
                    dataValidation.createErrorBox(validation.errorTitle(), validation.errorMessage());
                } else if (!validation.errorMessage().isEmpty()) {
                    dataValidation.setShowErrorBox(true);
                    dataValidation.setErrorStyle(DataValidation.ErrorStyle.WARNING);
                    dataValidation.createErrorBox(validation.errorTitle(), validation.errorMessage());
                } else {
                    dataValidation.setShowErrorBox(false);
                }

                if (validation.showPromptBox() && !validation.promptMessage().isEmpty()) {
                    dataValidation.setShowPromptBox(true);
                    dataValidation.createPromptBox(validation.promptTitle(), validation.promptMessage());
                }

                sheet.addValidationData(dataValidation);
            } catch (Exception e) {
                log.error("Failed to add validation for column {}", columnIndex, e);
            }
        }
    }

    private Map<Integer, ExcelValidation> resolveValidations(WriteSheetHolder writeSheetHolder, Class<?> clazz) {
        Map<Integer, ExcelValidation> map = new LinkedHashMap<>();
        for (Map.Entry<Field, Integer> entry : ExcelColumnIndexResolver.resolveFieldColumnIndexes(writeSheetHolder, clazz).entrySet()) {
            ExcelValidation ann = entry.getKey().getAnnotation(ExcelValidation.class);
            if (ann != null && ann.enabled()) {
                map.put(entry.getValue(), ann);
            }
        }
        return map;
    }

    private DataValidationConstraint createConstraint(Sheet sheet, DataValidationHelper helper,
                                                      ExcelValidation validation, int columnIndex, int startRow) {
        ValidationType type = validation.type();
        switch (type) {
            case LIST: {
                String[] options = validation.options();
                if (options.length == 0) {
                    return null;
                }
                int totalLen = String.join(",", options).length();
                if (totalLen > MAX_EXPLICIT_LIST_CHARS) {
                    log.warn("Explicit LIST validation exceeds Excel 255-char limit ({} chars) on column {}, skipping",
                            totalLen, columnIndex);
                    return null;
                }
                return helper.createExplicitListConstraint(options);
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

    private String formatNumber(double value, boolean asInteger) {
        return asInteger ? String.valueOf((long) value) : String.valueOf(value);
    }
}
