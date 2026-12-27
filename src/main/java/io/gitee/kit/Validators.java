package io.gitee.kit;

import cn.idev.excel.annotation.ExcelProperty;
import io.gitee.validation.cache.FieldAccessorCache;
import io.gitee.vo.FieldError;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * JSR-380 / Jakarta Bean Validation 双版本自适应校验工具
 * <p>
 * 运行期自动探测并同时兼容：
 * <ul>
 *     <li>Spring Boot 3.x / 4.x：{@code jakarta.validation.*}</li>
 *     <li>Spring Boot 2.x：{@code javax.validation.*}</li>
 *     <li>非 Spring 无校验依赖环境：自动降级为空校验，不抛类加载异常</li>
 * </ul>
 * </p>
 *
 * @author HaiTao_G
 */
@Slf4j
public final class Validators {

    private static final List<ValidatorAdapter> ADAPTERS;

    static {
        List<ValidatorAdapter> adapters = new ArrayList<>(2);
        ValidatorAdapter jakartaAdapter = tryCreateAdapter("jakarta.validation");
        if (jakartaAdapter != null) {
            adapters.add(jakartaAdapter);
        }
        ValidatorAdapter javaxAdapter = tryCreateAdapter("javax.validation");
        if (javaxAdapter != null) {
            adapters.add(javaxAdapter);
        }
        ADAPTERS = Collections.unmodifiableList(adapters);
    }

    private Validators() {
    }

    /**
     * 校验对象上的所有约束注解（兼容 jakarta.validation 与 javax.validation）
     *
     * @param object 待校验对象
     * @return 违反约束的条目集合（无错误时返回空集合）
     */
    public static Set<Violation> validate(Object object) {
        if (object == null || ADAPTERS.isEmpty()) {
            return Collections.emptySet();
        }
        Set<Violation> results = new LinkedHashSet<>();
        for (ValidatorAdapter adapter : ADAPTERS) {
            results.addAll(adapter.validate(object));
        }
        return results;
    }

    /**
     * 校验对象并直接构建结构化的 {@link FieldError} 集合
     *
     * @param object 待校验的 Excel 行对象
     * @return 字段错误集合（无错误时返回空集合）
     */
    public static Set<FieldError> validateToFieldErrors(Object object) {
        Set<Violation> violations = validate(object);
        if (violations.isEmpty()) {
            return Collections.emptySet();
        }
        Set<FieldError> fieldErrors = new LinkedHashSet<>();
        for (Violation violation : violations) {
            try {
                fieldErrors.add(buildFieldError(object, violation));
            } catch (Exception e) {
                log.error("字段校验结果解析错误: {}", e.getMessage(), e);
            }
        }
        return fieldErrors;
    }

    private static FieldError buildFieldError(Object target, Violation violation) {
        String propertyName = violation.getPropertyPath();
        Field field = FieldAccessorCache.getField(target.getClass(), propertyName);
        String message = violation.getMessage();
        String errorType = violation.getErrorType();

        if (field == null) {
            String fallbackFullMsg = (propertyName == null || propertyName.isEmpty())
                    ? message
                    : "【" + propertyName + "】" + message;
            return FieldError.builder()
                    .fieldName(propertyName)
                    .propertyName(propertyName)
                    .errorType(errorType)
                    .message(message)
                    .fullMessage(fallbackFullMsg)
                    .build();
        }

        field.setAccessible(true);
        String fieldName = Optional.ofNullable(field.getAnnotation(ExcelProperty.class))
                .filter(anno -> anno.value().length > 0 && !anno.value()[0].isEmpty())
                .map(anno -> anno.value()[0])
                .orElse(field.getName());

        Object fieldValue = null;
        try {
            fieldValue = field.get(target);
        } catch (Exception ignored) {
        }

        String fullMessage = (message != null && (message.contains(fieldName) || message.startsWith(fieldName)))
                ? message
                : "【" + fieldName + "】" + message;

        return FieldError.builder()
                .fieldName(fieldName)
                .propertyName(propertyName)
                .errorType(errorType)
                .message(message)
                .fullMessage(fullMessage)
                .fieldValue(fieldValue)
                .build();
    }

    private static ValidatorAdapter tryCreateAdapter(String packagePrefix) {
        try {
            ClassLoader cl = Validators.class.getClassLoader();
            Class<?> validationClass = Class.forName(packagePrefix + ".Validation", false, cl);
            Class<?> factoryClass = Class.forName(packagePrefix + ".ValidatorFactory", false, cl);
            Class<?> validatorClass = Class.forName(packagePrefix + ".Validator", false, cl);
            Class<?> violationClass = Class.forName(packagePrefix + ".ConstraintViolation", false, cl);
            Class<?> descriptorClass = Class.forName(packagePrefix + ".metadata.ConstraintDescriptor", false, cl);

            Object factory = validationClass.getMethod("buildDefaultValidatorFactory").invoke(null);
            Object validator = factoryClass.getMethod("getValidator").invoke(factory);
            Method validateMethod = validatorClass.getMethod("validate", Object.class, Class[].class);
            Method getPropertyPath = violationClass.getMethod("getPropertyPath");
            Method getMessage = violationClass.getMethod("getMessage");
            Method getDescriptor = violationClass.getMethod("getConstraintDescriptor");
            Method getAnnotation = descriptorClass.getMethod("getAnnotation");

            return new ValidatorAdapter(validator, validateMethod, getPropertyPath, getMessage, getDescriptor, getAnnotation);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * 单条 Bean Validation 约束违例结果（屏蔽 javax / jakarta 差异）
     */
    @Getter
    @EqualsAndHashCode
    @AllArgsConstructor
    public static final class Violation {
        /**
         * 触发违例的字段属性路径
         */
        private final String propertyPath;
        /**
         * 校验失败提示消息
         */
        private final String message;
        /**
         * 约束注解简称（如 NotBlank、Email、Min）
         */
        private final String errorType;
    }

    @AllArgsConstructor
    private static final class ValidatorAdapter {
        private final Object validator;
        private final Method validateMethod;
        private final Method getPropertyPath;
        private final Method getMessage;
        private final Method getDescriptor;
        private final Method getAnnotation;

        Set<Violation> validate(Object target) {
            try {
                Set<?> rawSet = (Set<?>) validateMethod.invoke(validator, target, new Class<?>[0]);
                if (rawSet == null || rawSet.isEmpty()) {
                    return Collections.emptySet();
                }
                Set<Violation> result = new LinkedHashSet<>(rawSet.size());
                for (Object raw : rawSet) {
                    Object pathObj = getPropertyPath.invoke(raw);
                    String path = pathObj != null ? pathObj.toString() : "";
                    String msg = (String) getMessage.invoke(raw);
                    String errorType = extractErrorType(raw);
                    result.add(new Violation(path, msg, errorType));
                }
                return result;
            } catch (Exception e) {
                log.debug("执行 Bean Validation 校验异常: {}", e.getMessage());
                return Collections.emptySet();
            }
        }

        private String extractErrorType(Object rawViolation) {
            try {
                Object descriptor = getDescriptor.invoke(rawViolation);
                if (descriptor != null) {
                    Object anno = getAnnotation.invoke(descriptor);
                    if (anno instanceof Annotation) {
                        return ((Annotation) anno).annotationType().getSimpleName();
                    }
                }
            } catch (Exception ignored) {
            }
            return "Unknown";
        }
    }
}
