package com.ccg.futurerealization;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.widget.EditText;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.ccg.futurerealization.bean.*;
import com.ccg.futurerealization.event.BookKeepingEvent;
import com.ccg.futurerealization.view.activity.BackupActivity;
import com.ccg.futurerealization.view.activity.NotesActivity;
import com.ccg.futurerealization.view.fragment.BookKeepingFragment;
import org.greenrobot.eventbus.EventBus;
import org.junit.*;
import org.junit.runner.RunWith;
import org.litepal.LitePal;
import org.litepal.LitePalDB;
import java.util.concurrent.Callable;
import static org.junit.Assert.*;

/** Controlled clock, real fragment lifecycle and real background/foreground transitions. */
@RunWith(AndroidJUnit4.class)
public class MealDefaultLifecycleTest {
    private final Instrumentation instrumentation=InstrumentationRegistry.getInstrumentation();
    private NotesActivity activity;
    private static final String DB="meal_default_lifecycle_test";
    public static class ClockedLedger extends BookKeepingFragment {
        static volatile int hour;
        @Override protected int currentMealHour() { return hour; }
    }
    @Before public void setup() {
        LitePal.deleteDatabase(DB); LitePalDB database=new LitePalDB(DB,1);
        for(Class<?> type:new Class<?>[]{Account.class,AccountCategory.class,DoSth.class,Note.class}) database.addClassName(type.getName());
        database.addClassName(com.ccg.futurerealization.bean.CheckInRecord.class.getName());
        LitePal.use(database); LitePal.getDatabase(); ClockedLedger.hour=8;
        Context context=instrumentation.getTargetContext();
        activity=(NotesActivity)instrumentation.startActivitySync(new Intent(context,NotesActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));
        instrumentation.runOnMainSync(() -> activity.getSupportFragmentManager().beginTransaction().replace(R.id.notes_container,new ClockedLedger()).commitNow());
    }
    @After public void cleanup() {
        if(activity!=null) instrumentation.runOnMainSync(() -> activity.finish());
        instrumentation.waitForIdleSync(); LitePal.deleteDatabase(DB); LitePal.useDefault();
    }
    @Test public void returningFromBackgroundUpdatesMealsButPreservesAnUnfinishedEntry() throws Exception {
        waitUntil(() -> selected().contains("早餐"));
        backgroundAndReturnAt(12); waitUntil(() -> selected().contains("午餐"));
        instrumentation.runOnMainSync(() -> {
            AccountCategory breakfast=LitePal.where("category = ? and type = ?","早餐","1").findFirst(AccountCategory.class);
            EventBus.getDefault().post(new BookKeepingEvent(breakfast));
            ((EditText)activity.findViewById(R.id.send_msg)).setText("12.50");
        });
        backgroundAndReturnAt(18); waitUntil(() -> selected().contains("早餐"));
        instrumentation.runOnMainSync(() -> assertEquals("12.50",((EditText)activity.findViewById(R.id.send_msg)).getText().toString()));
        instrumentation.runOnMainSync(() -> ((EditText)activity.findViewById(R.id.send_msg)).setText(""));
        backgroundAndReturnAt(18); waitUntil(() -> selected().contains("晚餐"));
        backgroundAndReturnAt(15); waitUntil(() -> selected().contains("晚餐"));
        assertEquals(0,LitePal.count(Account.class));
    }
    private void backgroundAndReturnAt(int hour) {
        Instrumentation.ActivityMonitor monitor=instrumentation.addMonitor(BackupActivity.class.getName(),null,false);
        instrumentation.runOnMainSync(() -> activity.startActivity(new Intent(activity,BackupActivity.class)));
        Activity child=instrumentation.waitForMonitorWithTimeout(monitor,8000); instrumentation.removeMonitor(monitor); assertNotNull(child);
        ClockedLedger.hour=hour;
        instrumentation.runOnMainSync(() -> child.finish()); instrumentation.waitForIdleSync();
    }
    private String selected() {
        String[] result={""}; instrumentation.runOnMainSync(() -> { TextView view=activity.findViewById(R.id.book_keep_type); if(view!=null) result[0]=view.getText().toString(); }); return result[0];
    }
    private void waitUntil(Callable<Boolean> condition) throws Exception { long end=System.currentTimeMillis()+10000; while(System.currentTimeMillis()<end) { if(condition.call()) return; Thread.sleep(80); } fail("Meal default did not update on resume"); }
}
