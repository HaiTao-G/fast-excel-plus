package io.gitee.programmatic;

import io.gitee.annotation.ExcelChart;
import io.gitee.annotation.ExcelChart.ChartType;
import io.gitee.annotation.ExcelChart.LegendPosition;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 图表配置 - 对标 @ExcelChart 注解
 *
 * @author HaiTao_G
 * @since 2.1.0
 */
@Data
@Accessors(chain = true)
public class ChartConfig {

    private String title = "";
    private boolean enabled = true;
    private ChartType type = ChartType.LINE;
    private String xAxisField = "";
    private String[] yAxisFields = {};
    private int startRow = 0;
    private int startColumn = 0;
    private int endRow = 15;
    private int endColumn = 10;
    private String xAxisTitle = "";
    private String yAxisTitle = "";
    private boolean showLegend = true;
    private LegendPosition legendPosition = LegendPosition.BOTTOM;

    /**
     * 从 @ExcelChart 注解构建配置对象
     */
    public static ChartConfig fromAnnotation(ExcelChart annotation) {
        if (annotation == null) {
            return null;
        }
        return new ChartConfig()
                .setTitle(annotation.title())
                .setEnabled(annotation.enabled())
                .setType(annotation.type())
                .setXAxisField(annotation.xAxisField())
                .setYAxisFields(annotation.yAxisFields())
                .setStartRow(annotation.startRow())
                .setStartColumn(annotation.startColumn())
                .setEndRow(annotation.endRow())
                .setEndColumn(annotation.endColumn())
                .setXAxisTitle(annotation.xAxisTitle())
                .setYAxisTitle(annotation.yAxisTitle())
                .setShowLegend(annotation.showLegend())
                .setLegendPosition(annotation.legendPosition());
    }
}
