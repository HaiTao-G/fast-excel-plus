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

    /** 水印文本内容（支持 ${date}、${time}、${datetime}、${user.name} 占位符） */
    private String text;
    /** 是否启用水印 */
    private boolean enabled = true;
    /** 水印字体名称 */
    private String fontName = "Arial";
    /** 水印字号大小 */
    private int fontSize = 48;
    /** 水印十六进制颜色值（如 #D3D3D3） */
    private String color = "#D3D3D3";
    /** 水印旋转角度（度，负数为逆时针倾斜） */
    private int rotation = -45;
    /** 水印不透明度（0.0 ~ 1.0） */
    private double opacity = 0.3;
    /** 水印平铺水平间距（像素） */
    private int horizontalSpacing = 200;
    /** 水印平铺垂直间距（像素） */
    private int verticalSpacing = 150;
    /** 水印覆盖起始行（0-based） */
    private int startRow = 0;
    /** 水印覆盖起始列（0-based） */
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
