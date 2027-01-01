package com.ccg.futurerealization.view.fragment;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.ccg.futurerealization.R;
import com.ccg.futurerealization.base.BaseFragment;
import com.ccg.futurerealization.db.CheckInStore;
import com.ccg.futurerealization.utils.CheckInDates;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class OtherFragment extends BaseFragment {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private TextView day,status;
    private Button record;
    private boolean busy;
    private int request;
    private final Runnable midnight=() -> { refresh(false); scheduleMidnight(); };

    @Override protected void onCreateViewBefore(@NonNull LayoutInflater inflater,@Nullable ViewGroup container,@Nullable Bundle state) { }
    @Override protected int getContentViewId() { return R.layout.other_fragment; }
    @Override protected void onCreateViewInit(View root) {
        root.findViewById(R.id.open_annual_report).setOnClickListener(v -> startActivity(new android.content.Intent(requireContext(),com.ccg.futurerealization.view.activity.AnnualReportActivity.class)));
        root.findViewById(R.id.open_xls_export).setOnClickListener(v -> startActivity(new android.content.Intent(requireContext(),com.ccg.futurerealization.view.activity.XlsExportActivity.class)));
        root.findViewById(R.id.open_xls_import).setOnClickListener(v -> startActivity(new android.content.Intent(requireContext(),com.ccg.futurerealization.view.activity.XlsImportActivity.class)));
        root.findViewById(R.id.open_backup).setOnClickListener(v -> startActivity(new android.content.Intent(requireContext(),com.ccg.futurerealization.view.activity.BackupActivity.class)));
        day=root.findViewById(R.id.checkin_day); status=root.findViewById(R.id.checkin_status); record=root.findViewById(R.id.checkin_button);
        record.setOnClickListener(v -> refresh(true)); status.setOnClickListener(v -> refresh(false));
    }
    @Override public void onResume() { super.onResume(); refresh(false); scheduleMidnight(); }
    @Override public void onPause() { handler.removeCallbacks(midnight); super.onPause(); }
    @Override public void setUserVisibleHint(boolean visible) {
        super.setUserVisibleHint(visible);
        if(visible && isResumed() && getView()!=null) { refresh(false); scheduleMidnight(); }
        else if(!visible) handler.removeCallbacks(midnight);
    }
    protected long currentCheckInTime() { return System.currentTimeMillis(); }

    private void scheduleMidnight() {
        handler.removeCallbacks(midnight);
        if(!isResumed() || !getUserVisibleHint() || getView()==null) return;
        long now=currentCheckInTime();
        handler.postDelayed(midnight,Math.max(1000,CheckInDates.nextMidnight(now,TimeZone.getDefault())-now));
    }
    private void refresh(boolean write) {
        if(!isAdded() || getView()==null || busy) return;
        final View root=getView(); final android.app.Activity activity=requireActivity(); final int serial=++request;
        if(write) { busy=true; record.setEnabled(false); }
        worker.execute(() -> {
            try {
                if(write) CheckInStore.recordAt(currentCheckInTime());
                CheckInStore.Status result=CheckInStore.statusAt(currentCheckInTime());
                activity.runOnUiThread(() -> {
                    if(!isAdded() || getView()!=root || serial!=request) return;
                    busy=false; day.setText(result.last==null ? "day —" : "day"+result.days);
                    status.setText(result.last==null ? "还没有记录，点击下方开始" : result.todayRecorded ? "今天已记录 · "+result.last.getTime() : "上次："+result.last.getDate()+" "+result.last.getTime());
                    record.setEnabled(!result.todayRecorded);
                });
            } catch(Exception e) {
                activity.runOnUiThread(() -> {
                    if(!isAdded() || getView()!=root || serial!=request) return;
                    busy=false;
                    if(write) { record.setEnabled(true); Toast.makeText(requireContext(),"记录失败，请重试",Toast.LENGTH_LONG).show(); }
                    else { status.setText("读取失败，点击此处重试"); record.setEnabled(false); }
                });
            }
        });
    }
    @Override public void onDestroyView() { handler.removeCallbacks(midnight); request++; busy=false; day=null; status=null; record=null; super.onDestroyView(); }
    @Override public void onDestroy() { worker.shutdown(); super.onDestroy(); }
}
