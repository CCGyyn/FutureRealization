package com.ccg.futurerealization.view.activity;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.MenuItem;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import com.ccg.futurerealization.R;
import com.ccg.futurerealization.backup.LedgerBackup;
import com.ccg.futurerealization.backup.LedgerBackupStore;
import com.ccg.futurerealization.exporter.XlsExporter;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class XlsExportActivity extends AppCompatActivity {
    private static final int EXPORT=301;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private TextView status; private Button export; private boolean busy;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); setContentView(R.layout.activity_xls_export); setTitle("导出全部数据");
        if(getSupportActionBar()!=null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        status=findViewById(R.id.xls_export_status); export=findViewById(R.id.export_xls);
        export.setOnClickListener(v -> {
            if(busy) return;
            Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/vnd.ms-excel")
                    .putExtra(Intent.EXTRA_TITLE,"FutureRealization-all-"+new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.ROOT).format(new Date())+".xls");
            try { startActivityForResult(intent,EXPORT); }
            catch(android.content.ActivityNotFoundException e) { status.setText("没有可用的系统文件选择器，请启用系统“文件”应用。"); }
        });
    }
    @Override protected void onActivityResult(int request,int result,@Nullable Intent intent) {
        super.onActivityResult(request,result,intent);
        if(request!=EXPORT || result!=RESULT_OK || intent==null || intent.getData()==null || busy) return;
        exportTo(intent.getData());
    }
    private void exportTo(Uri uri) {
        busy=true; export.setEnabled(false); status.setText("正在导出全部数据，请稍候…");
        worker.execute(() -> {
            try {
                LedgerBackup.Data data=LedgerBackupStore.snapshot();
                try(OutputStream output=getContentResolver().openOutputStream(uri,"wt")) {
                    if(output==null) throw new java.io.IOException("无法打开所选文件");
                    XlsExporter.write(data,output); output.flush();
                }
                finishWork("导出成功\n账单："+data.accounts.size()+" 笔\n分类："+data.categories.size()+" 个\n目标："+data.goals.size()+" 个\n笔记："+data.notes.size()+" 篇\n打了记录："+data.checkIns.size()+" 天\n\n各模块已分别保存为工作表，可用 Excel 或 WPS 打开。");
            } catch(Exception | LinkageError e) { finishWork("导出失败："+(e instanceof java.io.IOException || e instanceof IllegalArgumentException ? e.getMessage() : "本地文件读写失败，请检查可用空间后重试")+"\n请重新导出，失败产生的文件可能不完整。"); }
        });
    }
    private void finishWork(String message) { runOnUiThread(() -> { if(!isFinishing() && !isDestroyed()) { busy=false; export.setEnabled(true); status.setText(message); } }); }
    @Override public boolean onOptionsItemSelected(MenuItem item) { if(item.getItemId()==android.R.id.home) { if(!busy) finish(); return true; } return super.onOptionsItemSelected(item); }
    @Override public void onBackPressed() { if(!busy) super.onBackPressed(); }
    @Override protected void onDestroy() { worker.shutdown(); super.onDestroy(); }
}
