package io.gitee.programmatic;

import io.gitee.vo.ErrorMessage;
import lombok.Getter;

import java.util.Collections;
import java.util.List;

/**
 * 编程式 Excel 导入结果，同时包含校验通过的数据列表和校验失败的错误信息列表
 *
 * @param <T> 目标数据类型
 * @author HaiTao_G
 * @since 2.1.0
 */
@Getter
public class ImportResult<T> {

    private final List<T> data;
    private final List<ErrorMessage> errors;

    public ImportResult(List<T> data, List<ErrorMessage> errors) {
        this.data = data != null ? data : Collections.emptyList();
        this.errors = errors != null ? errors : Collections.emptyList();
    }

    /**
     * 是否存在校验错误
     */
    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    /**
     * 校验通过的数据条数
     */
    public int getSuccessCount() {
        return data.size();
    }

    /**
     * 校验失败的行数
     */
    public int getErrorCount() {
        return errors.size();
    }
}
