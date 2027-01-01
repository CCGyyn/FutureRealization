package com.ccg.futurerealization;

import android.app.Activity;
import android.app.Instrumentation;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ccg.futurerealization.bean.*;
import com.ccg.futurerealization.view.activity.AnnualReportActivity;
import com.ccg.futurerealization.view.activity.XlsExportActivity;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.junit.*;
import org.junit.runner.RunWith;
import org.litepal.LitePal;
import org.litepal.LitePalDB;
import java.io.File;
import java.io.FileInputStream;
import java.lang.reflect.Method;
import java.util.concurrent.Callable;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class DataCenterTest {
    private Instrumentation instrumentation;
    private Context context;
    private Activity activity;
    private static final String DB="data_center_test";
    @Before public void setup() {
        instrumentation=InstrumentationRegistry.getInstrumentation(); context=instrumentation.getTargetContext();
        AccessibilityServiceInfo info=instrumentation.getUiAutomation().getServiceInfo(); info.flags|=AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS; instrumentation.getUiAutomation().setServiceInfo(info);
        LitePal.deleteDatabase(DB); LitePalDB database=new LitePalDB(DB,1);
        for(Class<?> type:new Class<?>[]{Account.class,AccountCategory.class,DoSth.class,Note.class}) database.addClassName(type.getName());
        database.addClassName(com.ccg.futurerealization.bean.CheckInRecord.class.getName());
        LitePal.use(database); LitePal.getDatabase();
        AccountCategory food=category("食","午餐",1),income=category("收","工资",0);
        account(income,"2026-01-02","09:00:00",10001); account(food,"2026-01-02","12:30:01",305); account(food,"2026-01-31",null,207); account(income,"2026-02-01",null,50);
        account(food,"2024-02-29",null,1); account(food,"2025-12-31",null,500);
        DoSth goal=new DoSth(); goal.setFuture_content("旧计划"); goal.setType(1); goal.setAbandoned(true); assertTrue(goal.save());
        Note note=new Note(); note.setTitle("数据"); note.setContent("=1+1\n123.45"); note.setUpdatedAt(1234567890000L); assertTrue(note.save());
    }
    @After public void cleanup() { if(activity!=null) instrumentation.runOnMainSync(() -> activity.finish()); instrumentation.waitForIdleSync(); LitePal.deleteDatabase(DB); LitePal.useDefault(); }
    private AccountCategory category(String parentName,String name,int type) {
        AccountCategory parent=new AccountCategory(); parent.setCategory(parentName); parent.setPid(0L); parent.setType(type); assertTrue(parent.save());
        AccountCategory child=new AccountCategory(); child.setCategory(name); child.setPid(parent.getId()); child.setType(type); assertTrue(child.save()); return child;
    }
    private void account(AccountCategory category,String date,String time,int cents) {
        Account row=new Account(); row.setAccountCategory(category); row.setDate(date); row.setTime(time); row.setType(category.getType()); row.setAmount(cents); row.setRemark("完整备注 "+date); assertTrue(row.save());
    }
    @Test public void yearMonthDayAndYearPickerKeepExactTotalsAndShowOriginalRecords() throws Exception {
        activity=instrumentation.startActivitySync(new Intent(context,AnnualReportActivity.class).putExtra("year",2026).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));
        waitUntil(() -> text(R.id.annual_income).equals("¥100.51"));
        assertEquals("¥5.12",text(R.id.annual_expense)); assertEquals("¥95.39",text(R.id.annual_balance));
        assertTrue(text(R.id.annual_status).contains("全年 4 笔"));
        clickRow(0);
        waitUntil(() -> text(R.id.annual_path).contains("2026年1月") && text(R.id.annual_income).equals("¥100.01"));
        assertEquals("¥5.12",text(R.id.annual_expense));
        clickRow(1);
        waitUntil(() -> text(R.id.annual_path).contains("2026-01-02"));
        assertEquals("¥3.05",text(R.id.annual_expense)); assertEquals("¥96.96",text(R.id.annual_balance));
        String[] title={""}; instrumentation.runOnMainSync(() -> title[0]=((TextView)((RecyclerView)activity.findViewById(R.id.annual_list)).findViewHolderForAdapterPosition(0).itemView.findViewById(R.id.annual_row_title)).getText().toString());
        assertTrue(title[0].contains("12:30:01"));
        clickRow(0); clickLabel("关闭");
        click(R.id.annual_back); click(R.id.annual_back);
        click(R.id.annual_previous); waitUntil(() -> text(R.id.annual_year).contains("2025") && text(R.id.annual_expense).equals("¥5.00"));
        click(R.id.annual_year); setPickerYear("2024"); clickLabel("查看");
        waitUntil(() -> text(R.id.annual_year).contains("2024") && text(R.id.annual_expense).equals("¥0.01"));
        clickRow(1);
        waitUntil(() -> text(R.id.annual_path).contains("2024年2月"));
        int[] count={0}; instrumentation.runOnMainSync(() -> count[0]=((RecyclerView)activity.findViewById(R.id.annual_list)).getAdapter().getItemCount()); assertEquals(29,count[0]);
    }
    @Test public void annualCategoryViewIncludesAllMonthsAndShowsDatedRecordsByIncomeType() throws Exception {
        AccountCategory lunch=LitePal.where("category = ? and type = ?","午餐","1").findFirst(AccountCategory.class);
        account(lunch,"2026-12-20","18:40:00",601);
        AccountCategory breakfast=new AccountCategory(); breakfast.setCategory("早餐"); breakfast.setPid(lunch.getPid()); breakfast.setType(1); assertTrue(breakfast.save());
        account(breakfast,"2026-03-01",null,701);
        AccountCategory sameIncome=category("食","午餐",0); account(sameIncome,"2026-04-15","08:00:00",9900);
        activity=instrumentation.startActivitySync(new Intent(context,AnnualReportActivity.class).putExtra("year",2026).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));
        waitUntil(() -> text(R.id.annual_expense).equals("¥18.14"));
        clickRow(0); waitUntil(() -> text(R.id.annual_path).contains("2026年1月"));
        click(R.id.annual_by_category);
        waitUntil(() -> text(R.id.annual_path).equals("2026年 · 支出分类"));
        clickRow(0); waitUntil(() -> text(R.id.annual_path).contains("支出 / 食"));
        assertEquals("¥18.14",text(R.id.annual_expense));
        clickRow(0); waitUntil(() -> text(R.id.annual_path).endsWith("/ 午餐"));
        assertEquals("¥11.13",text(R.id.annual_expense)); assertEquals("¥0.00",text(R.id.annual_income));
        waitUntil(() -> rowCount()==3);
        assertTrue(rowTitle(0).contains("2026-12-20  18:40:00"));
        Instrumentation.ActivityMonitor monitor=instrumentation.addMonitor(AnnualReportActivity.class.getName(),null,false);
        instrumentation.runOnMainSync(() -> activity.recreate());
        Activity replacement=instrumentation.waitForMonitorWithTimeout(monitor,8000); instrumentation.removeMonitor(monitor); assertNotNull(replacement); activity=replacement;
        waitUntil(() -> text(R.id.annual_expense).equals("¥11.13") && rowCount()==3);
        assertTrue(text(R.id.annual_path).endsWith("/ 午餐"));
        clickRow(0); clickLabel("关闭");
        click(R.id.annual_category_income); waitUntil(() -> text(R.id.annual_path).equals("2026年 · 收入分类"));
        clickRow(1); waitUntil(() -> text(R.id.annual_path).contains("收入 / 食"));
        clickRow(0); waitUntil(() -> text(R.id.annual_income).equals("¥99.00") && rowCount()==1);
        assertEquals("¥0.00",text(R.id.annual_expense)); assertTrue(rowTitle(0).contains("2026-04-15"));
        click(R.id.annual_previous); waitUntil(() -> text(R.id.annual_year).contains("2025") && text(R.id.annual_status).contains("暂无收入"));
        click(R.id.annual_category_expense); waitUntil(() -> rowCount()==1);
        clickRow(0); clickRow(0); waitUntil(() -> text(R.id.annual_expense).equals("¥5.00") && rowCount()==1);
        assertTrue(rowTitle(0).contains("2025-12-31"));
        click(R.id.annual_by_month); waitUntil(() -> rowCount()==12); assertTrue(text(R.id.annual_path).contains("全年收支"));
    }
    private int rowCount() {
        int[] count={0}; instrumentation.runOnMainSync(() -> { RecyclerView rows=activity.findViewById(R.id.annual_list); if(rows.getAdapter()!=null) count[0]=rows.getAdapter().getItemCount(); }); return count[0];
    }
    private String rowTitle(int position) throws Exception {
        waitUntil(() -> { boolean[] ready={false}; instrumentation.runOnMainSync(() -> ready[0]=((RecyclerView)activity.findViewById(R.id.annual_list)).findViewHolderForAdapterPosition(position)!=null); return ready[0]; });
        String[] text={""}; instrumentation.runOnMainSync(() -> text[0]=((TextView)((RecyclerView)activity.findViewById(R.id.annual_list)).findViewHolderForAdapterPosition(position).itemView.findViewById(R.id.annual_row_title)).getText().toString()); return text[0];
    }

    @Test public void chosenXlsDocumentContainsAllModulesAndAllYears() throws Exception {
        File file=new File(context.getCacheDir(),"all-data-test.xls");
        try {
            activity=instrumentation.startActivitySync(new Intent(context,XlsExportActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));
            Method result=XlsExportActivity.class.getDeclaredMethod("onActivityResult",int.class,int.class,Intent.class); result.setAccessible(true);
            instrumentation.runOnMainSync(() -> { try { result.invoke(activity,301,Activity.RESULT_OK,new Intent().setData(Uri.fromFile(file))); } catch(Exception e) { throw new AssertionError(e); } });
            waitUntil(() -> text(R.id.xls_export_status).startsWith("导出成功"));
            try(FileInputStream input=new FileInputStream(file); HSSFWorkbook book=new HSSFWorkbook(input)) {
                assertEquals(5,book.getNumberOfSheets()); assertEquals(6,book.getSheet("账单").getLastRowNum());
                assertEquals(4,book.getSheet("分类").getLastRowNum()); assertEquals("已放弃",book.getSheet("目标").getRow(1).getCell(2).getStringCellValue());
                assertEquals("=1+1\n123.45",book.getSheet("笔记").getRow(1).getCell(1).getStringCellValue());
                assertEquals(100.01,book.getSheet("账单").getRow(1).getCell(5).getNumericCellValue(),.000001);
            }
            assertEquals(6,LitePal.count(Account.class));
        } finally { file.delete(); }
    }
    private void click(int id) { instrumentation.runOnMainSync(() -> activity.findViewById(id).performClick()); }
    private void clickRow(int position) throws Exception {
        instrumentation.runOnMainSync(() -> ((RecyclerView)activity.findViewById(R.id.annual_list)).scrollToPosition(position));
        waitUntil(() -> { boolean[] ready={false}; instrumentation.runOnMainSync(() -> ready[0]=((RecyclerView)activity.findViewById(R.id.annual_list)).findViewHolderForAdapterPosition(position)!=null); return ready[0]; });
        instrumentation.runOnMainSync(() -> ((RecyclerView)activity.findViewById(R.id.annual_list)).findViewHolderForAdapterPosition(position).itemView.performClick());
    }
    private String text(int id) { String[] value={""}; instrumentation.runOnMainSync(() -> { TextView view=activity.findViewById(id); if(view!=null) value[0]=view.getText().toString(); }); return value[0]; }
    private void clickLabel(String label) throws Exception {
        waitUntil(() -> { AccessibilityNodeInfo root=instrumentation.getUiAutomation().getRootInActiveWindow(); if(root==null) return false; for(AccessibilityNodeInfo node:root.findAccessibilityNodeInfosByText(label)) if(label.contentEquals(node.getText()) && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true; return false; });
    }
    private void setPickerYear(String year) throws Exception {
        waitUntil(() -> { AccessibilityNodeInfo root=instrumentation.getUiAutomation().getRootInActiveWindow(); if(root==null) return false; for(AccessibilityNodeInfo node:root.findAccessibilityNodeInfosByViewId("android:id/numberpicker_input")) { node.performAction(AccessibilityNodeInfo.ACTION_FOCUS); Bundle args=new Bundle(); args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,year); if(node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args)) return true; } return false; });
    }
    private void waitUntil(Callable<Boolean> condition) throws Exception { long end=System.currentTimeMillis()+12000; while(System.currentTimeMillis()<end) { if(condition.call()) return; Thread.sleep(80); } fail("Timed out waiting for data-center UI"); }
}
