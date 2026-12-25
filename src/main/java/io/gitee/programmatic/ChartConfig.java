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

    /** 图表标题 */
    private String title = "";
    /** 是否启用图表生成 */
    private boolean enabled = true;
    /** 图表类型（折线图、柱状图、条形图、面积图、饼图、散点图） */
    private ChartType type = ChartType.LINE;
    /** X 轴（分类轴）对应的实体字段名或表头名 */
    private String xAxisField = "";
    /** Y 轴（数值系列）对应的实体字段名或表头名数组 */
    private String[] yAxisFields = {};
    /** 图表绘制区域左上角起始行（0-based） */
    private int startRow = 0;
    /** 图表绘制区域左上角起始列（0-based） */
    private int startColumn = 0;
    /** 图表绘制区域右下角结束行（0-based） */
    private int endRow = 15;
    /** 图表绘制区域右下角结束列（0-based） */
    private int endColumn = 10;
    /** X 轴显示标题 */
    private String xAxisTitle = "";
    /** Y 轴显示标题 */
    private String yAxisTitle = "";
    /** 是否显示图例 */
    private boolean showLegend = true;
    /** 图例位置 */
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
