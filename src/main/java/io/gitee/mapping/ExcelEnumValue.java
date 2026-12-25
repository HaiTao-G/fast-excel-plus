package io.gitee.mapping;

/**
 * Excel 枚举双向转换标准协议接口
 * <p>
 * 枚举类实现此接口后：
 * <ul>
 *     <li>若实体字段本身是该枚举类型：无需任何注解即可自动完成导入导出转换</li>
 *     <li>若实体字段是码值类型（如 Integer / String）：仅需标注 {@code @ExcelEnum(MyEnum.class)} 即可，零反射开销且重构安全</li>
 * </ul>
 * </p>
 *
 * @param <V> 枚举对应的码值类型（如 Integer、String、Long 等）
 * @author HaiTao_G
 * @since 2.2.0
 */
public interface ExcelEnumValue<V> {

    /**
     * 获取枚举的码值（用于与 Java 基础字段映射，如 1、"PAID"）
     *
     * @return 枚举码值
     */
    V getExcelValue();

    /**
     * 获取枚举在 Excel 中的展示标签（如 "已支付"）
     *
     * @return 展示标签
     */
    String getExcelLabel();
}
