package io.gitee.validation.rule;

import io.gitee.annotation.cross.MutualExclusive;
import io.gitee.util.ValidationHelper;
import io.gitee.validation.cache.FieldAccessorCache;
import io.gitee.vo.FieldError;

import java.util.ArrayList;
import java.util.List;

/**
 * 互斥校验规则实现
 *
 * @author HaiTao_G
 * @since 2026-01-09
 */
public class MutualExclusiveRule implements CrossValidationRule {

    private final String fieldName;
    private final MutualExclusive annotation;

    /** 构造基于 {@link MutualExclusive} 注解的多字段互斥非空校验规则 */
    public MutualExclusiveRule(String fieldName, MutualExclusive annotation) {
        this.fieldName = fieldName;
        this.annotation = annotation;
    }

    /** 当当前字段非空时，校验所有声明互斥的字段均必须为空 */
    @Override
    public List<FieldError> validate(Object target, Class<?>... groups) {
        List<FieldError> errors = new ArrayList<>();

        if (!matchGroups(groups)) {
            return errors;
        }

        Object currentValue = FieldAccessorCache.getFieldValue(target, fieldName);

        // 如果当前字段为空，跳过校验
        if (ValidationHelper.isEmpty(currentValue)) {
            return errors;
        }

        // 检查互斥字段是否有值
        String[] mutualFields = annotation.fields();
        for (String mutualField : mutualFields) {
            Object mutualValue = FieldAccessorCache.getFieldValue(target, mutualField);
            if (ValidationHelper.isNotEmpty(mutualValue)) {
                String excelFieldName = ValidationHelper.getExcelFieldName(target.getClass(), fieldName);
                String conflictExcelFieldName = ValidationHelper.getExcelFieldName(target.getClass(), mutualField);

                errors.add(FieldError.builder()
                        .fieldName(excelFieldName)
                        .propertyName(fieldName)
                        .errorType("MutualExclusive")
                        .message(annotation.message())
                        .fullMessage("【" + excelFieldName + "】与【" + conflictExcelFieldName + "】" + annotation.message())
                        .build());
                break; // 只报告第一个冲突
            }
        }

        return errors;
    }

    /** 获取当前规则所属的校验分组 */
    @Override
    public Class<?>[] getGroups() {
        return annotation.groups();
    }
}

