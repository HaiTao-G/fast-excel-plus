package io.gitee.enums;

/**
 * 映射转换未匹配时的处理策略
 *
 * @author HaiTao_G
 * @since 2.2.0
 */
public enum UnmatchedStrategy {

    /**
     * 保留原值（默认，兼容历史行为）
     * <p>
     * 导出时原样输出 value.toString()；
     * 导入时若原值可转换为目标字段类型则转换，否则返回 null（或交由目标类型处理）。
     * </p>
     */
    KEEP_ORIGINAL,

    /**
     * 未匹配时返回 null（导出时输出空字符串）
     */
    NULL,

    /**
     * 未匹配时使用注解中指定的 defaultValue
     */
    DEFAULT_VALUE,

    /**
     * 未匹配时抛出异常（适合导入严格校验模式）
     */
    THROW_EXCEPTION
}
