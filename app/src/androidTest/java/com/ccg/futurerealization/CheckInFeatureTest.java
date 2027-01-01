package com.ccg.futurerealization;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ccg.futurerealization.bean.*;
import com.ccg.futurerealization.backup.LedgerBackup;
import com.ccg.futurerealization.backup.LedgerBackupStore;
import com.ccg.futurerealization.db.CheckInStore;
import com.ccg.futurerealization.view.activity.AnnualReportActivity;
import com.ccg.futurerealization.view.activity.BackupActivity;
import com.ccg.futurerealization.view.activity.NotesActivity;
import com.ccg.futurerealization.view.fragment.OtherFragment;
import org.junit.*;
import org.junit.runner.RunWith;
import org.litepal.LitePal;
import org.litepal.LitePalDB;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.concurrent.Callable;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class CheckInFeatureTest {
    private final Instrumentation instrumentation=InstrumentationRegistry.getInstrumentation();
    private Context context;
    private Activity activity;
    private static final String DB="checkin_feature_test";
    public static class ClockedData extends OtherFragment {
        static volatile long now;
        @Override protected long currentCheckInTime() { return now; }
    }
    @Before public void setup() {
        context=instrumentation.getTargetContext(); LitePal.deleteDatabase(DB); LitePalDB database=new LitePalDB(DB,1);
        for(Class<?> type:new Class<?>[]{Account.class,AccountCategory.class,DoSth.class,Note.class,CheckInRecord.class}) database.addClassName(type.getName());
        LitePal.use(database); LitePal.getDatabase();
    }
    @After public void cleanup() { if(activity!=null) instrumentation.runOnMainSync(() -> activity.finish()); instrumentation.waitForIdleSync(); LitePal.deleteDatabase(DB); LitePal.useDefault(); }
    private long time(String date) throws Exception { return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.ROOT).parse(date+" 08:30:00").getTime(); }
    @Test public void counterResetsAndIncreasesOnResumeWithoutDuplicateDailyRecords() throws Exception {
        ClockedData.now=time("2026-12-30");
        activity=instrumentation.startActivitySync(new Intent(context,NotesActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));
        instrumentation.runOnMainSync(() -> ((NotesActivity)activity).getSupportFragmentManager().beginTransaction().replace(R.id.notes_container,new ClockedData()).commitNow());
        waitUntil(() -> text(R.id.checkin_status).contains("还没有记录"));
        click(R.id.checkin_button); waitUntil(() -> text(R.id.checkin_day).equals("day0"));
        assertEquals(1,LitePal.count(CheckInRecord.class));
        returnAt("2026-12-31"); waitUntil(() -> text(R.id.checkin_day).equals("day1"));
        returnAt("2027-01-01"); waitUntil(() -> text(R.id.checkin_day).equals("day2"));
        click(R.id.checkin_button); waitUntil(() -> text(R.id.checkin_day).equals("day0"));
        instrumentation.runOnMainSync(() -> assertFalse(activity.findViewById(R.id.checkin_button).isEnabled()));
        instrumentation.waitForIdleSync(); assertEquals(2,LitePal.count(CheckInRecord.class));
        assertFalse(CheckInStore.recordAt(ClockedData.now+3600000L)); assertEquals(2,LitePal.count(CheckInRecord.class));
    }
    @Test public void annualMonthlyAndDailySummaryShowRecordedDatesEvenWithoutAccounts() throws Exception {
        for(String date:new String[]{"2026-01-02","2026-02-03","2026-12-31","2027-01-01"}) CheckInStore.recordAt(time(date));
        activity=instrumentation.startActivitySync(new Intent(context,AnnualReportActivity.class).putExtra("year",2026).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));
        waitUntil(() -> text(R.id.annual_checkin_summary).contains("2026年全年 3天"));
        click(R.id.annual_checkin_card); closeDialog();
        clickRow(0); waitUntil(() -> text(R.id.annual_checkin_summary).contains("2026年1月 1天"));
        clickRow(1); waitUntil(() -> text(R.id.annual_checkin_summary).contains("2026-01-02 1天"));
        assertTrue(text(R.id.annual_checkin_detail).contains("2026-01-02 08:30:00"));
        click(R.id.annual_checkin_card); closeDialog();
        click(R.id.annual_by_category); waitUntil(() -> text(R.id.annual_checkin_summary).contains("2026年全年 3天"));
        click(R.id.annual_next); waitUntil(() -> text(R.id.annual_checkin_summary).contains("2027年全年 1天"));
    }
    @Test public void backupRestoreRetainsCounterAndRecordFailureRollsBackWholeRestore() throws Exception {
        CheckInStore.recordAt(time("2026-12-30")); CheckInStore.recordAt(time("2027-01-01"));
        LedgerBackup backup=LedgerBackup.decode(LedgerBackupStore.exportLedger(context)); assertEquals(6,backup.version); assertEquals(2,backup.data.checkIns.size());
        LitePal.deleteAll(CheckInRecord.class); LedgerBackupStore.restoreLedger(context,backup);
        assertEquals(1,CheckInStore.statusAt(time("2027-01-02")).days);
        try { LedgerBackupStore.restoreLedger(context,backup); fail("must not duplicate records"); } catch(IllegalArgumentException expected) { }
        assertEquals(2,LitePal.count(CheckInRecord.class));
        LitePal.deleteAll(CheckInRecord.class);
        LedgerBackup.Category root=new LedgerBackup.Category(); root.id=1; root.name="食"; root.type=1; backup.data.categories.add(root);
        LedgerBackup.Category leaf=new LedgerBackup.Category(); leaf.id=2; leaf.parentId=1; leaf.name="午餐"; leaf.type=1; backup.data.categories.add(leaf);
        LedgerBackup.Entry account=new LedgerBackup.Entry(); account.date="2027-01-01"; account.type=1; account.categoryId=2; account.amountCents=125; backup.data.accounts.add(account);
        LitePal.getDatabase().execSQL("CREATE TRIGGER abort_checkin BEFORE INSERT ON checkinrecord BEGIN SELECT RAISE(ABORT,'test failure'); END");
        try { LedgerBackupStore.restoreLedger(context,backup); fail("must roll back"); } catch(RuntimeException expected) { }
        assertEquals(0,LitePal.count(CheckInRecord.class)); assertEquals(0,LitePal.count(Account.class)); assertEquals(0,LitePal.count(AccountCategory.class));
    }
    private void returnAt(String date) throws Exception {
        Instrumentation.ActivityMonitor monitor=instrumentation.addMonitor(BackupActivity.class.getName(),null,false);
        instrumentation.runOnMainSync(() -> activity.startActivity(new Intent(activity,BackupActivity.class)));
        Activity child=instrumentation.waitForMonitorWithTimeout(monitor,8000); instrumentation.removeMonitor(monitor); assertNotNull(child);
        ClockedData.now=time(date); instrumentation.runOnMainSync(() -> child.finish()); instrumentation.waitForIdleSync();
    }
    private void closeDialog() throws Exception {
        waitUntil(() -> { android.view.accessibility.AccessibilityNodeInfo root=instrumentation.getUiAutomation().getRootInActiveWindow(); if(root==null) return false; for(android.view.accessibility.AccessibilityNodeInfo node:root.findAccessibilityNodeInfosByText("关闭")) if("关闭".contentEquals(node.getText()) && node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)) return true; return false; });
    }
    private void clickRow(int position) throws Exception {
        instrumentation.runOnMainSync(() -> ((RecyclerView)activity.findViewById(R.id.annual_list)).scrollToPosition(position));
        waitUntil(() -> { boolean[] ready={false}; instrumentation.runOnMainSync(() -> ready[0]=((RecyclerView)activity.findViewById(R.id.annual_list)).findViewHolderForAdapterPosition(position)!=null); return ready[0]; });
        instrumentation.runOnMainSync(() -> ((RecyclerView)activity.findViewById(R.id.annual_list)).findViewHolderForAdapterPosition(position).itemView.performClick());
    }
    private void click(int id) { instrumentation.runOnMainSync(() -> activity.findViewById(id).performClick()); }
    private String text(int id) { String[] text={""}; instrumentation.runOnMainSync(() -> { TextView view=activity.findViewById(id); if(view!=null) text[0]=view.getText().toString(); }); return text[0]; }
    private void waitUntil(Callable<Boolean> condition) throws Exception { long end=System.currentTimeMillis()+10000; while(System.currentTimeMillis()<end) { if(condition.call()) return; Thread.sleep(80); } fail("Timed out waiting for check-in UI"); }
}
