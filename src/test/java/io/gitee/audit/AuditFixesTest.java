package io.gitee.audit;

import cn.idev.excel.FastExcel;
import cn.idev.excel.annotation.ExcelProperty;
import cn.idev.excel.converters.Converter;
import cn.idev.excel.enums.CellDataTypeEnum;
import cn.idev.excel.metadata.GlobalConfiguration;
import cn.idev.excel.metadata.data.ReadCellData;
import cn.idev.excel.metadata.data.WriteCellData;
import cn.idev.excel.metadata.property.ExcelContentProperty;
import io.gitee.annotation.ConditionalFormat;
import io.gitee.annotation.ExcelComment;
import io.gitee.annotation.ExcelMap;
import io.gitee.annotation.ExcelMerge;
import io.gitee.annotation.ExcelValidation;
import io.gitee.annotation.FlattenList;
import io.gitee.annotation.RelatedSheet;
import io.gitee.annotation.ValidationType;
import io.gitee.annotation.cross.UniqueCombination;
import io.gitee.listener.ErrorCollectingReadListener;
import io.gitee.mapping.MappingTypeConverter;
import io.gitee.model.ExcelReadError;
import io.gitee.programmatic.FastExcelPlus;
import io.gitee.util.ExcelEncryptionUtil;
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

    // ========== 8. ExcelEncryptionUtil 与 ErrorCollectingReadListener 恢复验证 ==========

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TypedRow {
        @ExcelProperty("姓名")
        private String name;

        @ExcelProperty("年龄")
        private Integer age;
    }

    @Test
    void excelEncryptionUtilEncryptsAndDecryptsAgileFile() throws Exception {
        Path plain = Files.createTempFile("fep-plain-", ".xlsx");
        Path encrypted = Files.createTempFile("fep-enc-", ".xlsx");
        Path decrypted = Files.createTempFile("fep-dec-", ".xlsx");
        try {
            FastExcelPlus.export(Collections.singletonList(new TypedRow("张三", 28)))
                    .dataClass(TypedRow.class)
                    .writeToFile(plain.toString());
            assertFalse(ExcelEncryptionUtil.isEncrypted(plain.toFile()));

            ExcelEncryptionUtil.encryptFile(
                    plain.toFile(), encrypted.toFile(), "P@ss123", ExcelEncryptionUtil.EncryptionAlgorithm.AGILE);
            assertTrue(ExcelEncryptionUtil.isEncrypted(encrypted.toFile()));

            assertThrows(io.gitee.kit.ExcelException.class,
                    () -> ExcelEncryptionUtil.decryptFile(encrypted.toFile(), decrypted.toFile(), "wrong-pwd"));

            ExcelEncryptionUtil.decryptFile(encrypted.toFile(), decrypted.toFile(), "P@ss123");
            assertFalse(ExcelEncryptionUtil.isEncrypted(decrypted.toFile()));

            List<TypedRow> rows = FastExcelPlus.read(decrypted.toFile(), TypedRow.class).doRead();
            assertEquals(1, rows.size());
            assertEquals("张三", rows.get(0).getName());
            assertEquals(28, rows.get(0).getAge());
        } finally {
            Files.deleteIfExists(plain);
            Files.deleteIfExists(encrypted);
            Files.deleteIfExists(decrypted);
        }
    }

    @Test
    void errorCollectingReadListenerContinuesOnTypeConversionError() {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcel.write(bos)
                .head(Arrays.asList(Collections.singletonList("姓名"), Collections.singletonList("年龄")))
                .sheet("员工表")
                .doWrite(Arrays.asList(
                        Arrays.asList("Alice", "25"),
                        Arrays.asList("Bob", "not-a-number"),
                        Arrays.asList("Charlie", "30")
                ));

        List<TypedRow> consumed = new java.util.ArrayList<>();
        ErrorCollectingReadListener<TypedRow> listener = new ErrorCollectingReadListener<TypedRow>()
                .setContinueOnError(true)
                .setDataConsumer(consumed::addAll);

        FastExcel.read(new ByteArrayInputStream(bos.toByteArray()), TypedRow.class, listener)
                .sheet()
                .doRead();

        assertEquals(2, listener.getValidDataCount());
        assertEquals(2, consumed.size());
        assertTrue(listener.hasErrors());
        assertEquals(1, listener.getErrorCount());

        ExcelReadError err = listener.getErrors().get(0);
        assertEquals(ExcelReadError.ErrorType.TYPE_CONVERSION, err.getErrorType());
        assertEquals(3, err.getExcelRowNumber());
        assertEquals("年龄", err.getColumnName());
        assertEquals("not-a-number", err.getCellValue());
        assertTrue(err.getFormattedMessage().contains("Column [年龄]"));
    }

    // ========== 9. 自定义 Converter 与自动映射共存、裁剪列索引对齐、RelatedSheet 自动映射 ==========

    public static class TrimUpperStringConverter implements Converter<String> {
        @Override
        public Class<?> supportJavaTypeKey() {
            return String.class;
        }

        @Override
        public CellDataTypeEnum supportExcelTypeKey() {
            return CellDataTypeEnum.STRING;
        }

        @Override
        public String convertToJavaData(ReadCellData<?> cellData, ExcelContentProperty contentProperty,
                                        GlobalConfiguration globalConfiguration) {
            String v = cellData.getStringValue();
            return v == null ? null : v.trim().toUpperCase(java.util.Locale.ROOT);
        }

        @Override
        public WriteCellData<?> convertToExcelData(String value, ExcelContentProperty contentProperty,
                                                   GlobalConfiguration globalConfiguration) {
            return new WriteCellData<>(value == null ? "" : value.trim().toUpperCase(java.util.Locale.ROOT));
        }
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CoexistRow {
        @ExcelProperty("姓名")
        private String name;

        @ExcelProperty("状态")
        @ExcelMap({"1=启用", "0=禁用"})
        private String status;
    }

    @Test
    void customConverterCoexistsWithAutoMappingOnExportAndImport() throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(Collections.singletonList(new CoexistRow("  alice  ", "1")))
                .dataClass(CoexistRow.class)
                .converter(new TrimUpperStringConverter())
                .writeTo(bos);

        byte[] excelBytes = bos.toByteArray();
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(excelBytes))) {
            XSSFSheet sheet = wb.getSheetAt(0);
            assertEquals("ALICE", sheet.getRow(1).getCell(0).getStringCellValue(), "普通字段应走自定义 Converter");
            assertEquals("启用", sheet.getRow(1).getCell(1).getStringCellValue(), "映射字段应走 @ExcelMap");
        }

        // 构造含小写未修剪普通字段与映射标签的回读文件
        ByteArrayOutputStream importBos = new ByteArrayOutputStream();
        FastExcel.write(importBos)
                .head(Arrays.asList(Collections.singletonList("姓名"), Collections.singletonList("状态")))
                .sheet("s1")
                .doWrite(Collections.singletonList(Arrays.asList("  bob  ", "禁用")));

        List<CoexistRow> imported = FastExcelPlus.read(importBos.toByteArray(), CoexistRow.class)
                .converter(new TrimUpperStringConverter())
                .doRead();
        assertEquals(1, imported.size());
        assertEquals("BOB", imported.get(0).getName(), "导入普通字段应走自定义 Converter");
        assertEquals("0", imported.get(0).getStatus(), "导入映射字段不应被自定义 Converter 覆盖");
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PrunedWriteRow {
        @ExcelProperty("内部密级")
        private String secret;

        @ExcelProperty("部门")
        @ExcelMerge
        @ExcelComment(headerComment = "部门说明")
        private String dept;

        @ExcelProperty("绩效")
        @ExcelValidation(type = ValidationType.INTEGER, min = 0, max = 100)
        @ConditionalFormat(type = ConditionalFormat.FormatType.TOP_PERCENT, rank = 20)
        private Integer score;
    }

    @Test
    void excludedColumnsShiftWriteHandlerTargetsAndPercentFormulaIsLocaleSafe() throws Exception {
        java.util.Locale originalLocale = java.util.Locale.getDefault();
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try {
            // 模拟逗号作为小数点的法语 Locale
            java.util.Locale.setDefault(java.util.Locale.FRANCE);
            FastExcelPlus.export(Arrays.asList(
                            new PrunedWriteRow("S1", "研发", 95),
                            new PrunedWriteRow("S2", "研发", 80)))
                    .dataClass(PrunedWriteRow.class)
                    .exclude("secret")
                    .autoMerge(true)
                    .writeTo(bos);
        } finally {
            java.util.Locale.setDefault(originalLocale);
        }

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bos.toByteArray()))) {
            XSSFSheet sheet = wb.getSheetAt(0);
            // 排除 secret 后：dept 在第 0 列 (A)，score 在第 1 列 (B)
            assertEquals(1, sheet.getNumMergedRegions());
            assertEquals("A2:A3", sheet.getMergedRegion(0).formatAsString());
            assertNotNull(sheet.getRow(0).getCell(0).getCellComment());
            assertNull(sheet.getRow(0).getCell(1).getCellComment());

            assertEquals(1, sheet.getDataValidations().size());
            assertEquals(1, sheet.getDataValidations().get(0).getRegions().getCellRangeAddress(0).getFirstColumn());

            String cfFormula = sheet.getSheetConditionalFormatting()
                    .getConditionalFormattingAt(0).getRule(0).getFormula1();
            assertTrue(cfFormula.contains("0.8000"), "非英文 Locale 下公式小数点必须为 '.'，实际: " + cfFormula);
            assertTrue(cfFormula.contains("$B$2:$B$3"), "裁剪列后条件格式应指向 B 列，实际: " + cfFormula);
        }
    }

    @Data
    @AllArgsConstructor
    public static class MappedChildItem {
        @ExcelProperty("明细状态")
        @ExcelMap({"1=已发货", "0=待发货"})
        private Integer itemStatus;
    }

    @Data
    @AllArgsConstructor
    public static class MappedParentOrder {
        @ExcelProperty("订单状态")
        @ExcelMap({"1=已支付", "0=待支付"})
        private Integer orderStatus;

        @RelatedSheet(sheetName = "发货明细", relationKey = "orderStatus", createHyperlink = false, dataType = MappedChildItem.class)
        private List<MappedChildItem> items;
    }

    @Test
    void relatedSheetSupportsAutoMappingOnMainAndChildSheets() throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FastExcelPlus.export(Collections.singletonList(
                        new MappedParentOrder(1, Collections.singletonList(new MappedChildItem(1)))))
                .sheetName("主订单")
                .dataClass(MappedParentOrder.class)
                .writeTo(bos);

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bos.toByteArray()))) {
            assertEquals("已支付", wb.getSheet("主订单").getRow(1).getCell(0).getStringCellValue());
            assertEquals("已发货", wb.getSheet("发货明细").getRow(1).getCell(0).getStringCellValue());
        }
    }
}
