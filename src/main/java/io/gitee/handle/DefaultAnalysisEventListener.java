package io.gitee.handle;

import io.gitee.annotation.ExcelLine;
import io.gitee.kit.Validators;
import io.gitee.vo.ErrorMessage;
import io.gitee.vo.FieldError;
import cn.idev.excel.context.AnalysisContext;
import lombok.extern.slf4j.Slf4j;

import java.lang.reflect.Field;
import java.util.*;

/**
 * 默认的 AnalysisEventListener
 *
 * @author HaiTao_G
 */
@Slf4j
public class DefaultAnalysisEventListener extends ListAnalysisEventListener<Object> {

    private final List<Object> list = new ArrayList<>();

    private final List<ErrorMessage> errorMessageList = new ArrayList<>();

    private Long lineNum = 1L;

    @Override
    public void invoke(Object o, AnalysisContext analysisContext) {
        lineNum++;

        Set<FieldError> fieldErrorSet = Validators.validateToFieldErrors(o);
        if (!fieldErrorSet.isEmpty()) {
            errorMessageList.add(new ErrorMessage(lineNum, fieldErrorSet));
        } else {
            Field[] fields = o.getClass().getDeclaredFields();
            for (Field field : fields) {
                if (field.isAnnotationPresent(ExcelLine.class) && field.getType() == Long.class) {
                    try {
                        field.setAccessible(true);
                        field.set(o, lineNum);
                    } catch (IllegalAccessException e) {
                        log.error("设置行号失败: {}", e.getMessage(), e);
                    }
                }
            }
            list.add(o);
        }
    }

    @Override
    public void doAfterAllAnalysed(AnalysisContext analysisContext) {
        log.debug("Excel read analysed");
    }

    @Override
    public List<Object> getList() {
        return list;
    }

    @Override
    public List<ErrorMessage> getErrors() {
        return errorMessageList;
    }

}
