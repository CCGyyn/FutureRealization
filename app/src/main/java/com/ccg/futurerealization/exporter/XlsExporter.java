package com.ccg.futurerealization.exporter;

import com.ccg.futurerealization.backup.LedgerBackup;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.hssf.usermodel.HSSFDataFormat;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Excel 97-2003 workbook. Each module has its own sheet; large modules continue on new sheets. */
public final class XlsExporter {
    private XlsExporter() { }
    public static void write(LedgerBackup.Data data, OutputStream output) throws IOException {
        LedgerBackup.validate(data);
        try (HSSFWorkbook workbook = new HSSFWorkbook()) {
            final short moneyFormat = HSSFDataFormat.getBuiltinFormat("0.00");
            Map<Long, LedgerBackup.Category> categories = new HashMap<>();
            for (LedgerBackup.Category category : data.categories) categories.put(category.id, category);
            Pages accounts = new Pages(workbook, "账单", new String[]{"日期", "时间", "收支类型", "一级分类", "二级分类", "金额（元）", "备注"}, new int[]{14,12,12,16,16,16,52});
            for (LedgerBackup.Entry entry : data.accounts) {
                LedgerBackup.Category category = categories.get(entry.categoryId), parent = categories.get(category.parentId);
                Row row = accounts.row();
                text(row,0,entry.date); text(row,1,entry.time == null ? "时间未记录" : entry.time); text(row,2,entry.type == 0 ? "收入" : "支出");
                text(row,3,parent == null ? category.name : parent.name); text(row,4,category.name);
                // Reuse the default format: creating POI styles/colors requires desktop AWT.
                Cell amount = row.createCell(5); amount.setCellValue(entry.amountCents / 100d);
                amount.getCellStyle().setDataFormat(moneyFormat); text(row,6,entry.remark);
            }
            accounts.finish();
            Pages categoryPages = new Pages(workbook, "分类", new String[]{"分类编号", "上级分类编号", "收支类型", "一级分类", "分类名称", "分类层级"}, new int[]{16,18,12,20,20,14});
            for (LedgerBackup.Category category : data.categories) {
                LedgerBackup.Category parent = categories.get(category.parentId);
                Row row = categoryPages.row(); text(row,0,Long.toString(category.id)); text(row,1,Long.toString(category.parentId));
                text(row,2,category.type == 0 ? "收入" : "支出"); text(row,3,parent == null ? category.name : parent.name); text(row,4,category.name); text(row,5,category.parentId == 0 ? "一级分类" : "二级分类");
            }
            categoryPages.finish();
            Pages goals = new Pages(workbook, "目标", new String[]{"目标内容", "目标类型", "目标状态"}, new int[]{70,16,16});
            if (data.goals != null) for (LedgerBackup.Goal goal : data.goals) {
                Row row = goals.row(); text(row,0,goal.content); text(row,1,goal.type == 1 ? "长期目标" : goal.type == 2 ? "短期目标" : "普通目标");
                text(row,2,Boolean.TRUE.equals(goal.abandoned) ? "已放弃" : Boolean.TRUE.equals(goal.completed) ? "已完成" : "进行中");
            }
            goals.finish();
            Pages notes = new Pages(workbook, "笔记", new String[]{"标题", "正文", "更新时间", "更新时间戳（毫秒）"}, new int[]{30,80,24,26});
            SimpleDateFormat date = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT);
            if (data.notes != null) for (LedgerBackup.Memo note : data.notes) {
                Row row = notes.row(); text(row,0,note.title); text(row,1,note.content); text(row,2,date.format(new Date(note.updatedAt))); text(row,3,Long.toString(note.updatedAt));
            }
            notes.finish();
            Pages checkIns = new Pages(workbook, "打了记录", new String[]{"日期", "时间", "记录时间戳（毫秒）"}, new int[]{16,14,26});
            if (data.checkIns != null) for (LedgerBackup.CheckIn record : data.checkIns) {
                Row row = checkIns.row(); text(row,0,record.date); text(row,1,record.time); text(row,2,Long.toString(record.recordedAt));
            }
            checkIns.finish(); workbook.write(output);
        }
    }
    private static void text(Row row, int column, String value) {
        // Always use literal text, including notes/remarks beginning with '='.
        row.createCell(column, CellType.STRING).setCellValue(value == null ? "" : value);
    }
    private static final class Pages {
        final HSSFWorkbook workbook; final String name; final String[] columns; final int[] widths;
        Sheet sheet; int page, next;
        Pages(HSSFWorkbook workbook, String name, String[] columns, int[] widths) {
            this.workbook=workbook; this.name=name; this.columns=columns; this.widths=widths; open();
        }
        void open() {
            sheet = workbook.createSheet(++page == 1 ? name : name + "（" + page + "）");
            Row titles = sheet.createRow(0); titles.setHeightInPoints(26);
            for (int i=0;i<columns.length;i++) { Cell cell=titles.createCell(i); cell.setCellValue(columns[i]); sheet.setColumnWidth(i,widths[i]*256); }
            sheet.createFreezePane(0,1); next=1;
        }
        Row row() { if(next == 65536) { finish(); open(); } return sheet.createRow(next++); }
        void finish() { sheet.setAutoFilter(new CellRangeAddress(0,Math.max(0,next-1),0,columns.length-1)); }
    }
}
