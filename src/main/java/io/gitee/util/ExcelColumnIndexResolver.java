package io.gitee.util;

import cn.idev.excel.annotation.ExcelIgnore;
import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import cn.idev.excel.write.metadata.holder.WriteSheetHolder;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.*;

/**
 * 统一的实体类字段 -> Excel 列索引解析工具
 * <p>
 * 遵循 FastExcel 列顺序（父类字段在前，跳过 static/synthetic/@ExcelIgnore 字段），
 * 并正确处理显式 {@code @ExcelProperty(index = ...)} 与隐式递增索引的混用。
 * </p>
 */
public final class ExcelColumnIndexResolver {

    private ExcelColumnIndexResolver() {
    }

    /**
     * 解析实体类中所有参与导出的字段及其对应的 Excel 列索引（0-based）
     */
    public static Map<Field, Integer> resolveFieldColumnIndexes(Class<?> dataClass) {
        if (dataClass == null) {
            return Collections.emptyMap();
        }
        boolean ignoreUnannotated = dataClass.isAnnotationPresent(ExcelIgnoreUnannotated.class);
        List<Field> allFields = collectFieldsSuperFirst(dataClass);

        // 先占位显式指定了 index 的列，再为未指定 index 的字段分配最小空闲列号
        Map<Field, Integer> explicit = new LinkedHashMap<>();
        Set<Integer> usedIndexes = new HashSet<>();
        List<Field> implicit = new ArrayList<>();

        for (Field field : allFields) {
            int mods = field.getModifiers();
            if (Modifier.isStatic(mods) || field.isSynthetic() || field.isAnnotationPresent(ExcelIgnore.class)) {
                continue;
            }
            ExcelProperty prop = field.getAnnotation(ExcelProperty.class);
            if (ignoreUnannotated && prop == null) {
                continue;
            }
            if (prop != null && prop.index() >= 0) {
                explicit.put(field, prop.index());
                usedIndexes.add(prop.index());
            } else {
                implicit.add(field);
            }
        }

        Map<Field, Integer> result = new LinkedHashMap<>(explicit);
        int nextIndex = 0;
        for (Field field : implicit) {
            while (usedIndexes.contains(nextIndex)) {
                nextIndex++;
            }
            result.put(field, nextIndex);
            usedIndexes.add(nextIndex);
            nextIndex++;
        }
        return result;
    }

    /**
     * 安全获取当前 Sheet 的表头行数（默认 1）
     */
    public static int resolveHeadRowNumber(WriteSheetHolder writeSheetHolder) {
        if (writeSheetHolder != null && writeSheetHolder.getExcelWriteHeadProperty() != null) {
            int rows = writeSheetHolder.getExcelWriteHeadProperty().getHeadRowNumber();
            if (rows >= 0) {
                return rows;
            }
        }
        return 1;
    }

    /**
     * 按父类到子类顺序收集声明字段（子类同名字段覆盖父类）
     */
    public static List<Field> collectFieldsSuperFirst(Class<?> dataClass) {
        Deque<Class<?>> hierarchy = new ArrayDeque<>();
        for (Class<?> current = dataClass; current != null && current != Object.class; current = current.getSuperclass()) {
            hierarchy.push(current);
        }
        Map<String, Field> byName = new LinkedHashMap<>();
        for (Class<?> clazz : hierarchy) {
            for (Field field : clazz.getDeclaredFields()) {
                byName.put(field.getName(), field);
            }
        }
        return new ArrayList<>(byName.values());
    }
}
