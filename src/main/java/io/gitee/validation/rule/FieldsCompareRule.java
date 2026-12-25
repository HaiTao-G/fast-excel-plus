package io.gitee.validation.rule;

import io.gitee.annotation.cross.CompareOperator;
import io.gitee.annotation.cross.FieldsCompare;
import io.gitee.util.ValidationHelper;
import io.gitee.validation.cache.FieldAccessorCache;
import io.gitee.vo.FieldError;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 字段比较校验规则实现
 *
 * @author HaiTao_G
 * @since 2026-01-09
 */
public class FieldsCompareRule implements CrossValidationRule {

    private final FieldsCompare annotation;

    /** 构造基于 {@link FieldsCompare} 注解的双字段大小/相等关系比较校验规则 */
    public FieldsCompareRule(FieldsCompare annotation) {
        this.annotation = annotation;
    }

    /** 比较同一行内两个字段（支持数值、日期等 Comparable 类型）是否满足指定比较运算符 */
    @Override
    public List<FieldError> validate(Object target, Class<?>... groups) {
        List<FieldError> errors = new ArrayList<>();

        if (!matchGroups(groups)) {
            return errors;
        }

        Object firstValue = FieldAccessorCache.getFieldValue(target, annotation.first());
        Object secondValue = FieldAccessorCache.getFieldValue(target, annotation.second());

        // 处理空值
        if (firstValue == null && secondValue == null) {
            if (annotation.allowBothNull()) {
                return errors;
            }
        }

        if (firstValue == null || secondValue == null) {
            // 如果只有一个为空，无法比较
            return errors;
        }

        // 执行比较
        int compareResult = compare(firstValue, secondValue);
        boolean valid = checkOperator(compareResult, annotation.operator());

        if (!valid) {
            errors.add(buildFieldError(target));
        }

        return errors;
    }

    /**
     * 比较两个值
     */
    @SuppressWarnings({ "unchecked", "rawtypes" })
    private int compare(Object first, Object second) {
        // 数值比较
        if (first instanceof Number && second instanceof Number) {
            BigDecimal bd1 = new BigDecimal(first.toString());
            BigDecimal bd2 = new BigDecimal(second.toString());
            return bd1.compareTo(bd2);
        }

        // 同类型 Comparable 比较（防止跨类型 ClassCastException）
        if (first instanceof Comparable && second instanceof Comparable
                && first.getClass().isAssignableFrom(second.getClass())) {
            return ((Comparable) first).compareTo(second);
        }

        // 字符串比较
        return String.valueOf(first).compareTo(String.valueOf(second));
    }

    /**
     * 检查比较结果是否满足操作符
     */
    private boolean checkOperator(int compareResult, CompareOperator operator) {
        switch (operator) {
            case EQUAL:
                return compareResult == 0;
            case NOT_EQUAL:
                return compareResult != 0;
            case LESS_THAN:
                return compareResult < 0;
            case LESS_THAN_OR_EQUAL:
                return compareResult <= 0;
            case GREATER_THAN:
                return compareResult > 0;
            case GREATER_THAN_OR_EQUAL:
                return compareResult >= 0;
            default:
                return false;
        }
    }

    /**
     * 构建错误信息
     */
    private FieldError buildFieldError(Object target) {
        String firstExcelName = ValidationHelper.getExcelFieldName(target.getClass(), annotation.first());
        String secondExcelName = ValidationHelper.getExcelFieldName(target.getClass(), annotation.second());

        return FieldError.builder()
                .fieldName(firstExcelName + "," + secondExcelName)
                .propertyName(annotation.first() + "," + annotation.second())
                .errorType("FieldsCompare")
                .message(annotation.message())
                .fullMessage("【" + firstExcelName + "】" + annotation.operator().getDescription()
                        + "【" + secondExcelName + "】" + annotation.message())
                .build();
    }

    /** 获取当前规则所属的校验分组 */
    @Override
    public Class<?>[] getGroups() {
        return annotation.groups();
    }
}
