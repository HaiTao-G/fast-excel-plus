package io.gitee.audit;

import cn.idev.excel.FastExcel;
import cn.idev.excel.annotation.ExcelProperty;
import io.gitee.annotation.ConditionalFormat;
import io.gitee.annotation.ExcelComment;
import io.gitee.annotation.FlattenList;
import io.gitee.annotation.RelatedSheet;
import io.gitee.annotation.cross.UniqueCombination;
import io.gitee.mapping.MappingTypeConverter;
import io.gitee.programmatic.FastExcelPlus;
import io.gitee.util.ImageUtils;
import io.gitee.util.ListEntityExpander;
import io.gitee.util.MultiSheetRelationProcessor;
import io.gitee.validation.CrossFieldValidators;
import io.gitee.validation.cache.FieldAccessorCache;
import io.gitee.vo.FieldError;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 覆盖核心业务审计修复的单元测试
 */
class AuditFixesTest {

    // ========== 1. 多 Sheet 批注与条件格式不重复注册 ==========

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SheetWithCommentAndFormat {
        @ExcelProperty("名称")
        @ExcelComment(headerComment = "表头说明")
        private String name;

        @ExcelProperty("分数")
        @ConditionalFormat(type = ConditionalFormat.FormatType.DATA_BAR)
        private Integer score;
    }

    @Test
    void multiSheetCommentAndConditionalFormatRegisteredOnce() throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        List<SheetWithCommentAndFormat> rows = Collections.singletonList(new SheetWithCommentAndFormat("A", 90));

        FastExcelPlus.export()
                .sheet("S1", SheetWithCommentAndFormat.class, rows)
                .sheet("S2", SheetWithCommentAndFormat.class, rows)
                .writeTo(bos);

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bos.toByteArray()))) {
            XSSFSheet s1 = wb.getSheet("S1");
            XSSFSheet s2 = wb.getSheet("S2");
            assertNotNull(s1.getRow(0).getCell(0).getCellComment());
            assertNotNull(s2.getRow(0).getCell(0).getCellComment());
            assertEquals(1, s1.getSheetConditionalFormatting().getNumConditionalFormattings());
            assertEquals(1, s2.getSheetConditionalFormatting().getNumConditionalFormattings());
        }
    }

    // ========== 2. ListEntityExpander 笛卡尔积 ==========

    @Data
    @AllArgsConstructor
    public static class TagA {
        @ExcelProperty("A")
        private String a;
    }

    @Data
    @AllArgsConstructor
    public static class TagB {
        @ExcelProperty("B")
        private String b;
    }

    @Data
    @AllArgsConstructor
    public static class CartesianDTO {
        @ExcelProperty("ID")
        private String id;

        @FlattenList(order = 1, multiListStrategy = FlattenList.MultiListStrategy.CARTESIAN)
        private List<TagA> listA;

        @FlattenList(order = 2, multiListStrategy = FlattenList.MultiListStrategy.CARTESIAN)
        private List<TagB> listB;
    }

    @Test
    void listEntityExpanderCartesianProducesFullProduct() {
        CartesianDTO dto = new CartesianDTO(
                "1",
                Arrays.asList(new TagA("a1"), new TagA("a2")),
                Arrays.asList(new TagB("b1"), new TagB("b2"), new TagB("b3"))
        );

        List<Map<String, Object>> rows = ListEntityExpander.expandData(Collections.singletonList(dto));
        assertEquals(6, rows.size());
        assertEquals("a1", rows.get(0).get("A"));
        assertEquals("b1", rows.get(0).get("B"));
        assertEquals("a1", rows.get(2).get("A"));
        assertEquals("b3", rows.get(2).get("B"));
        assertEquals("a2", rows.get(3).get("A"));
        assertEquals("b1", rows.get(3).get("B"));
        assertEquals("a2", rows.get(5).get("A"));
        assertEquals("b3", rows.get(5).get("B"));
    }

    // ========== 3. UniqueCombination ignoreNull=false 与分隔符防碰撞 ==========

    @Data
    @AllArgsConstructor
    @UniqueCombination(fields = {"col1", "col2"}, ignoreNull = false, message = "组合重复")
    public static class UniqueRow {
        @ExcelProperty("列1")
        private String col1;
        @ExcelProperty("列2")
        private String col2;
    }

    @Test
    void uniqueValidatorHandlesIgnoreNullFalseAndPipeValuesWithoutCollision() {
        CrossFieldValidators.UniqueValidator validator = CrossFieldValidators.createUniqueValidator(UniqueRow.class);

        // 值含 '|' 不应碰撞
        assertTrue(validator.validate(new UniqueRow("a|b", "c"), 1).isEmpty());
        assertTrue(validator.validate(new UniqueRow("a", "b|c"), 2).isEmpty());

        // ignoreNull = false 时，相同空值组合应被判重
        assertTrue(validator.validate(new UniqueRow("x", null), 3).isEmpty());
        List<FieldError> dupErrors = validator.validate(new UniqueRow("x", null), 4);
        assertEquals(1, dupErrors.size());
    }

    // ========== 4. MultiSheetRelationProcessor 超链接真实行号定位 ==========

    @Data
    @AllArgsConstructor
    public static class ChildItem {
        @ExcelProperty("商品")
        private String itemName;
    }

    @Data
    @AllArgsConstructor
    public static class ParentOrder {
        @ExcelProperty(value = "订单号", index = 0)
        private String orderNo;

        @ExcelProperty(value = "明细", index = 1)
        @RelatedSheet(sheetName = "明细", relationKey = "orderNo", dataType = ChildItem.class)
        private List<ChildItem> items;
    }

    @Test
    void multiSheetRelationHyperlinksPointToExactRelatedStartRow() {
        List<ParentOrder> orders = Arrays.asList(
                new ParentOrder("O1", Arrays.asList(new ChildItem("i1"), new ChildItem("i2"))),
                new ParentOrder("O2", Collections.singletonList(new ChildItem("i3")))
        );

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        var writer = FastExcel.write(bos).build();
        try {
            List<MultiSheetRelationProcessor.HyperlinkInfo> links =
                    MultiSheetRelationProcessor.exportWithRelations(writer, orders, "订单", ParentOrder.class);
            assertEquals(2, links.size());
            assertEquals(1, links.get(0).relatedRowIndex); // O1 -> 第 1 行（表头下一行）
            assertEquals(3, links.get(1).relatedRowIndex); // O2 -> 跳过 O1 的 2 条明细，指向第 3 行
        } finally {
            writer.finish();
        }
    }

    // ========== 5. FieldAccessorCache 缺失字段与正常读取 ==========

    @Test
    void fieldAccessorCacheHandlesPresentAndMissingFields() {
        UniqueRow row = new UniqueRow("v1", "v2");
        assertEquals("v1", FieldAccessorCache.getFieldValue(row, "col1"));
        assertNull(FieldAccessorCache.getFieldValue(row, "nonExistentField"));
        assertNull(FieldAccessorCache.getField(UniqueRow.class, "nonExistentField"));
    }

    // ========== 6. MappingTypeConverter 整数溢出不再静默截断 ==========

    @Test
    void mappingTypeConverterRejectsOverflowingNumber() {
        assertThrows(ArithmeticException.class,
                () -> MappingTypeConverter.convertToTargetType(Long.MAX_VALUE, Integer.class));
        assertEquals(42, MappingTypeConverter.convertToTargetType(42L, Integer.class));
    }

    // ========== 7. ImageUtils 相对路径与私网开关 ==========

    @Test
    void imageUtilsBase64ToFileSupportsRelativeFilenameAndPrivateNetworkToggle() throws Exception {
        String tinyPngBase64 = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==";
        String relFile = "ponytail-test-tiny-img.png";
        Path path = Paths.get(relFile);
        try {
            assertTrue(ImageUtils.base64ToFile(tinyPngBase64, relFile));
            assertTrue(Files.exists(path));
        } finally {
            Files.deleteIfExists(path);
        }

        boolean original = ImageUtils.isAllowPrivateNetwork();
        try {
            ImageUtils.setAllowPrivateNetwork(false);
            assertFalse(ImageUtils.isAllowPrivateNetwork());
            ImageUtils.setAllowPrivateNetwork(true);
            assertTrue(ImageUtils.isAllowPrivateNetwork());
        } finally {
            ImageUtils.setAllowPrivateNetwork(original);
        }
    }
}
