package io.gitee.annotation;

import java.lang.annotation.*;

/**
 * 验证行号问题
 *
 * @author HaiTao_G
 */
@Documented
@Target({ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
public @interface ExcelLine {

}
