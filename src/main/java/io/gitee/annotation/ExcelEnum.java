package io.gitee.annotation;

import io.gitee.enums.UnmatchedStrategy;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Excel 枚举转换注解
 * <p>
 * 支持导入导出时的枚举双向转换，无需手动指定 {@code converter}（使用本库引擎时自动生效；
 * 若直调原生 FastExcel，可配合 {@code @ExcelProperty(converter = ExcelMappingConverter.class)} 使用）。
 * </p>
 *
 * <p>使用示例：</p>
 * <pre>
 * // 1. 枚举实现 ExcelEnum 接口，字段为码值类型（零反射开销）
 * &#64;ExcelProperty("订单状态")
 * &#64;ExcelEnum(OrderStatusEnum.class)
 * private Integer status;
 *
 * // 2. 适配第三方/历史枚举（通过字段名或 getter 方法名指定）
 * &#64;ExcelProperty("订单状态")
 * &#64;ExcelEnum(value = LegacyStatusEnum.class, valueField = "code", labelField = "desc")
 * private Integer status;
 *
 * // 3. 字段本身为枚举类型（可省略 value 属性）
 * &#64;ExcelProperty("支付方式")
 * &#64;ExcelEnum(labelField = "desc")
 * private PayTypeEnum payType;
 * </pre>
 *
 * @author HaiTao_G
 * @since 2.2.0
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ExcelEnum {

    /**
     * 关联的枚举类
     * <p>
     * 当字段本身就是枚举类型时可省略，默认使用字段自身类型。
     * </p>
     *
     * @return 枚举类
     */
    Class<? extends Enum<?>> value() default NoneEnum.class;

    /**
     * 枚举码值对应的字段名或无参方法名（如 "code" 或 "getCode"）
     * <p>
     * 若枚举已实现 {@link io.gitee.mapping.ExcelEnumValue} 接口，则优先使用接口方法，无需指定。
     * 若未实现接口且此项为空，默认使用 {@link Enum#name()}。
     * </p>
     *
     * @return 码值字段名或方法名
     */
    String valueField() default "";

    /**
     * 枚举展示标签对应的字段名或无参方法名（如 "desc"、"label" 或 "getDesc"）
     * <p>
     * 若枚举已实现 {@link io.gitee.mapping.ExcelEnumValue} 接口，则优先使用接口方法，无需指定。
     * 若未实现接口且此项为空，默认使用 {@link Enum#name()}。
     * </p>
     *
     * @return 标签字段名或方法名
     */
    String labelField() default "";

    /**
     * 多值分隔符（如字段值为 "1,2" 时导出为 "待支付,已支付"），默认逗号
     *
     * @return 分隔符
     */
    String separator() default ",";

    /**
     * 未匹配到枚举项时的处理策略，默认保留原值
     *
     * @return 未匹配策略
     */
    UnmatchedStrategy onUnmatched() default UnmatchedStrategy.KEEP_ORIGINAL;

    /**
     * 当 {@link #onUnmatched()} 为 {@link UnmatchedStrategy#DEFAULT_VALUE} 时使用的默认值
     *
     * @return 默认值
     */
    String defaultValue() default "";

    /**
     * 占位枚举，表示未显式指定枚举类
     */
    enum NoneEnum {
    }
}
