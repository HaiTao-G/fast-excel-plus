package io.gitee.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 多重条件格式容器注解（供同一字段重复标注多个 {@link ConditionalFormat} 时自动聚合使用）
 *
 * @author HaiTao_G
 * @since 2025-11-19
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ConditionalFormats {

	/**
	 * 条件格式规则数组
	 */
	ConditionalFormat[] value();

}
