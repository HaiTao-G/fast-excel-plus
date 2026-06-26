package io.gitee.programmatic;

import lombok.Data;

/**
 * 水印配置 - 对标 @ExcelWatermark 注解
 *
 * @author HaiTao_G
 * @since 2.1.0
 */
@Data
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
}
