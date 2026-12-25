package io.gitee.validation.rule;

import io.gitee.annotation.cross.AtLeastOne;
import io.gitee.util.ValidationHelper;
import io.gitee.validation.cache.FieldAccessorCache;
import io.gitee.vo.FieldError;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 至少一个非空校验规则实现
 *
 * @author HaiTao_G
 * @since 2026-01-09
 */
public class AtLeastOneRule implements CrossValidationRule {

    private final AtLeastOne annotation;

    /** 构造基于 {@link AtLeastOne} 注解的多字段最少必填数校验规则 */
    public AtLeastOneRule(AtLeastOne annotation) {
        this.annotation = annotation;
    }

    /** 校验指定的一组字段中至少有 {@code min} 个字段非空 */
    @Override
    public List<FieldError> validate(Object target, Class<?>... groups) {
        List<FieldError> errors = new ArrayList<>();

        if (!matchGroups(groups)) {
            return errors;
        }

        String[] fields = annotation.fields();
        int min = annotation.min();
        int filledCount = 0;

        for (String fieldName : fields) {
            Object value = FieldAccessorCache.getFieldValue(target, fieldName);
            if (ValidationHelper.isNotEmpty(value)) {
                filledCount++;
            }
        }

        if (filledCount < min) {
            String fieldNames = Arrays.stream(fields)
                    .map(f -> ValidationHelper.getExcelFieldName(target.getClass(), f))
                    .collect(Collectors.joining("、"));

            errors.add(FieldError.builder()
                    .fieldName(fieldNames)
                    .propertyName(String.join(",", fields))
                    .errorType("AtLeastOne")
                    .message(annotation.message())
                    .fullMessage("【" + fieldNames + "】" + annotation.message())
                    .build());
        }

        return errors;
    }

    /** 获取当前规则所属的校验分组 */
    @Override
    public Class<?>[] getGroups() {
        return annotation.groups();
    }
}

