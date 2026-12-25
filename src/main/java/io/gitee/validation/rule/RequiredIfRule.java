package io.gitee.validation.rule;

import io.gitee.annotation.cross.Condition;
import io.gitee.annotation.cross.RequiredIf;
import io.gitee.util.ValidationHelper;
import io.gitee.validation.cache.FieldAccessorCache;
import io.gitee.vo.FieldError;

import java.util.ArrayList;
import java.util.List;

/**
 * 条件必填校验规则实现
 *
 * @author HaiTao_G
 * @since 2026-01-09
 */
public class RequiredIfRule implements CrossValidationRule {

    private final String fieldName;
    private final RequiredIf annotation;

    /** 构造基于 {@link RequiredIf} 注解的条件必填校验规则 */
    public RequiredIfRule(String fieldName, RequiredIf annotation) {
        this.fieldName = fieldName;
        this.annotation = annotation;
    }

    /** 当依赖字段满足单条件或复合条件时，校验当前字段必须非空 */
    @Override
    public List<FieldError> validate(Object target, Class<?>... groups) {
        List<FieldError> errors = new ArrayList<>();

        if (!matchGroups(groups)) {
            return errors;
        }

        // 检查条件是否满足
        boolean conditionMet = checkCondition(target);

        if (conditionMet) {
            // 条件满足时，检查当前字段是否有值
            Object fieldValue = FieldAccessorCache.getFieldValue(target, fieldName);
            if (ValidationHelper.isEmpty(fieldValue)) {
                errors.add(ValidationHelper.buildFieldError(
                        target.getClass(), fieldName, "RequiredIf", annotation.message()));
            }
        }

        return errors;
    }

    /**
     * 检查条件是否满足
     */
    private boolean checkCondition(Object target) {
        Condition[] conditions = annotation.conditions();

        // 多条件模式
        if (conditions.length > 0) {
            return ValidationHelper.checkMultipleConditions(target, conditions);
        }

        // 单条件模式
        String dependField = annotation.field();
        String hasValue = annotation.hasValue();

        Object dependValue = FieldAccessorCache.getFieldValue(target, dependField);

        if (hasValue.isEmpty()) {
            // 只要依赖字段非空即触发
            return ValidationHelper.isNotEmpty(dependValue);
        } else {
            // 依赖字段值必须等于指定值（安全比较，处理 null）
            return ValidationHelper.safeEquals(hasValue, dependValue);
        }
    }

    /** 获取当前规则所属的校验分组 */
    @Override
    public Class<?>[] getGroups() {
        return annotation.groups();
    }
}

