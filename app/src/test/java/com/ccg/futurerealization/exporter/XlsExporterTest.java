package com.ccg.futurerealization.exporter;

import com.ccg.futurerealization.backup.LedgerBackup;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.CellType;
import org.junit.Test;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import static org.junit.Assert.*;

public class XlsExporterTest {
    private LedgerBackup.Data fixture() {
        LedgerBackup.Data data=new LedgerBackup.Data(); data.goals=new ArrayList<>(); data.notes=new ArrayList<>();
        LedgerBackup.Category root=new LedgerBackup.Category(); root.id=1; root.name="食"; root.type=1; data.categories.add(root);
        LedgerBackup.Category leaf=new LedgerBackup.Category(); leaf.id=2; leaf.parentId=1; leaf.name="午餐"; leaf.type=1; data.categories.add(leaf);
        LedgerBackup.Entry entry=new LedgerBackup.Entry(); entry.date="2024-02-29"; entry.time="12:30:01"; entry.type=1; entry.categoryId=2; entry.amountCents=1251; entry.remark="=1+1\n中文"; data.accounts.add(entry);
        LedgerBackup.Goal goal=new LedgerBackup.Goal(); goal.content="旧计划"; goal.type=1; goal.completed=false; goal.abandoned=true; data.goals.add(goal);
        LedgerBackup.Memo note=new LedgerBackup.Memo(); note.title="记录"; note.content="=SUM(1,2)\n体重 65.2 🍚"; note.updatedAt=1234567890000L; data.notes.add(note);
        return data;
    }
    private HSSFWorkbook workbook(LedgerBackup.Data data) throws Exception {
        ByteArrayOutputStream output=new ByteArrayOutputStream(); XlsExporter.write(data,output); return new HSSFWorkbook(new ByteArrayInputStream(output.toByteArray()));
    }
    @Test public void exportsSeparateModulesNumericMoneyLiteralTextAndGoalStatus() throws Exception {
        try(HSSFWorkbook book=workbook(fixture())) {
            assertEquals(5,book.getNumberOfSheets());
            assertEquals("食",book.getSheet("账单").getRow(1).getCell(3).getStringCellValue());
            assertEquals("午餐",book.getSheet("账单").getRow(1).getCell(4).getStringCellValue());
            assertEquals(12.51,book.getSheet("账单").getRow(1).getCell(5).getNumericCellValue(),.000001);
            assertEquals("0.00",book.getSheet("账单").getRow(1).getCell(5).getCellStyle().getDataFormatString());
            assertEquals(CellType.STRING,book.getSheet("账单").getRow(1).getCell(6).getCellTypeEnum());
            assertEquals("已放弃",book.getSheet("目标").getRow(1).getCell(2).getStringCellValue());
            assertEquals("=SUM(1,2)\n体重 65.2 🍚",book.getSheet("笔记").getRow(1).getCell(1).getStringCellValue());
            assertEquals("1234567890000",book.getSheet("笔记").getRow(1).getCell(3).getStringCellValue());
        }
    }
    @Test public void continuesAfterXlsRowLimitWithoutDroppingRecords() throws Exception {
        LedgerBackup.Data data=fixture(); LedgerBackup.Goal goal=data.goals.get(0); data.goals.clear();
        for(int i=0;i<65536;i++) data.goals.add(goal);
        try(HSSFWorkbook book=workbook(data)) {
            assertEquals(65535,book.getSheet("目标").getLastRowNum()); assertEquals(1,book.getSheet("目标（2）").getLastRowNum());
            assertEquals("旧计划",book.getSheet("目标（2）").getRow(1).getCell(0).getStringCellValue());
            assertNotNull(book.getSheet("笔记"));
        }
    }
    @Test public void exportsCheckInDatesAndOriginalTimesOnTheirOwnSheet() throws Exception {
        LedgerBackup.Data data=fixture(); data.checkIns=new ArrayList<>(); LedgerBackup.CheckIn record=new LedgerBackup.CheckIn();
        record.date="2027-01-01"; record.time="08:30:00"; record.recordedAt=1798763400000L; data.checkIns.add(record);
        try(HSSFWorkbook book=workbook(data)) {
            assertEquals("2027-01-01",book.getSheet("打了记录").getRow(1).getCell(0).getStringCellValue());
            assertEquals("08:30:00",book.getSheet("打了记录").getRow(1).getCell(1).getStringCellValue());
        }
    }

    @Test public void emptyModulesStillHaveNamedSheetsAndHeaders() throws Exception {
        LedgerBackup.Data data=new LedgerBackup.Data();
        try(HSSFWorkbook book=workbook(data)) { assertEquals(5,book.getNumberOfSheets()); for(int i=0;i<5;i++) assertEquals(0,book.getSheetAt(i).getLastRowNum()); }
    }
}
