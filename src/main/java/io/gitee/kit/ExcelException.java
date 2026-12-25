package io.gitee.kit;


import io.gitee.constant.FastExcelPlusCoreConstants;

/**
 * 功能:
 *
 * @author HaiTao_G
 * @version 1.0
 * @since 2021/3/29
 */
public class ExcelException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public ExcelException(String message) {
        super(FastExcelPlusCoreConstants.FAST_EXCEL_PLUS_TIP + message);
    }

    public ExcelException(String message, Throwable cause) {
        super(FastExcelPlusCoreConstants.FAST_EXCEL_PLUS_TIP + message, cause);
    }
}
