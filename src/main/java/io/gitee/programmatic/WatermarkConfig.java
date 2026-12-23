package io.gitee.programmatic;

import io.gitee.annotation.ExcelWatermark;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 水印配置 - 对标 @ExcelWatermark 注解
 *
 * @author HaiTao_G
 * @since 2.1.0
 */
@Data
@Accessors(chain = true)
public class WatermarkConfig {

    private String text;
    private boolean enabled = true;
    private String fontName = "Arial";
    private int fontSize = 48;
    private String color = "#D3D3D3";
    private int rotation = -45;
    private double opacity = 0.3;
    private int horizontalSpacing = 200;
    private int verticalSpacing = 150;
    private int startRow = 0;
    private int startColumn = 0;

    /**
     * 从 @ExcelWatermark 注解构建配置对象
     */
    public static WatermarkConfig fromAnnotation(ExcelWatermark annotation) {
        if (annotation == null) {
            return null;
        }
        return new WatermarkConfig()
                .setText(annotation.text())
                .setEnabled(annotation.enabled())
                .setFontName(annotation.fontName())
                .setFontSize(annotation.fontSize())
                .setColor(annotation.color())
                .setRotation(annotation.rotation())
                .setOpacity(annotation.opacity())
                .setHorizontalSpacing(annotation.horizontalSpacing())
                .setVerticalSpacing(annotation.verticalSpacing())
                .setStartRow(annotation.startRow())
                .setStartColumn(annotation.startColumn());
    }
}
