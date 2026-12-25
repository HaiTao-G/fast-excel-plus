package io.gitee.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Excel 读取错误明细模型
 * <p>
 * 配合 {@link io.gitee.listener.ErrorCollectingReadListener} 在不中断解析的情况下收集行级读取错误。
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-19
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExcelReadError {

    /**
     * Sheet 索引（0-based）
     */
    private Integer sheetIndex;

    /**
     * Sheet 名称
     */
    private String sheetName;

    /**
     * 行索引（0-based）
     */
    private Integer rowIndex;

    /**
     * Excel 行号（1-based，含表头）
     */
    private Integer excelRowNumber;

    /**
     * 列索引（0-based）
     */
    private Integer columnIndex;

    /**
     * 列名称（表头名或字段名）
     */
    private String columnName;

    /**
     * 触发错误的单元格原始值
     */
    private Object cellValue;

    /**
     * 错误类型
     */
    private ErrorType errorType;

    /**
     * 错误原因描述
     */
    private String errorMessage;

    /**
     * 原始异常对象（可选）
     */
    private Throwable exception;

    /**
     * 实体字段名称
     */
    private String fieldName;

    /**
     * 期望的 Java 类型
     */
    private Class<?> expectedType;

    /**
     * 错误类型枚举
     */
    public enum ErrorType {
        TYPE_CONVERSION,
        VALIDATION,
        REQUIRED_FIELD_EMPTY,
        INVALID_FORMAT,
        DUPLICATE_VALUE,
        UNKNOWN
    }

    /**
     * 返回包含 Sheet 名、Excel 行号（1-based）、列名、错误原因与单元格值的可读文本
     */
    public String getFormattedMessage() {
        StringBuilder sb = new StringBuilder();
        if (sheetName != null) {
            sb.append("Sheet [").append(sheetName).append("] ");
        }
        if (excelRowNumber != null) {
            sb.append("Row ").append(excelRowNumber).append(" ");
        }
        if (columnName != null) {
            sb.append("Column [").append(columnName).append("] ");
        }
        sb.append(": ").append(errorMessage);
        if (cellValue != null) {
            sb.append(" (Value: ").append(cellValue).append(")");
        }
        return sb.toString();
    }
}
