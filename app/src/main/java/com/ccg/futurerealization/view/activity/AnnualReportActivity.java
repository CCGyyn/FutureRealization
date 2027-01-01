package com.ccg.futurerealization.view.activity;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.NumberPicker;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.ccg.futurerealization.R;
import com.ccg.futurerealization.bean.Account;
import com.ccg.futurerealization.bean.AccountCategory;
import com.ccg.futurerealization.bean.CheckInRecord;
import com.ccg.futurerealization.utils.AccountDetails;
import com.ccg.futurerealization.utils.AnnualSummary;
import com.ccg.futurerealization.utils.BookkeepingInput;
import com.ccg.futurerealization.utils.ReportTotals;
import org.litepal.LitePal;
import org.litepal.crud.LitePalSupport;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.disposables.Disposable;
import io.reactivex.rxjava3.schedulers.Schedulers;

/** One-year snapshot with year -> month -> day -> transaction drill-down. */
public class AnnualReportActivity extends AppCompatActivity {
    private int year,month;
    private String day,error;
    private boolean loading, byCategory, categoryIncome;
    private String categoryGroup, categoryLeaf;
    private Data data;
    private Disposable load;
    private TextView yearLabel,path,status,categories;
    private RecyclerView list;
    private static final class Data {
        final AnnualSummary summary; final Map<Long,AccountCategory> roots; final List<CheckInRecord> checkIns;
        Data(AnnualSummary summary,Map<Long,AccountCategory> roots,List<CheckInRecord> checkIns) { this.summary=summary; this.roots=roots; this.checkIns=checkIns; }
    }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); setContentView(R.layout.activity_annual_report); setTitle("年度总结");
        if(getSupportActionBar()!=null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        int current=Calendar.getInstance().get(Calendar.YEAR);
        year=state==null ? getIntent().getIntExtra("year",current) : state.getInt("year",current);
        if(year<1900 || year>2200) year=current;
        month=state==null ? 0 : state.getInt("month",0); if(month<0 || month>12) month=0;
        day=state==null ? null : state.getString("day");
        if(day!=null && (month==0 || !day.startsWith(String.format(Locale.ROOT,"%04d-%02d-",year,month)))) day=null;
        if(state!=null) {
            byCategory=state.getBoolean("by_category"); categoryIncome=state.getBoolean("category_income");
            categoryGroup=state.getString("category_group"); categoryLeaf=categoryGroup==null ? null : state.getString("category_leaf");
        }
        yearLabel=findViewById(R.id.annual_year); path=findViewById(R.id.annual_path); status=findViewById(R.id.annual_status); categories=findViewById(R.id.annual_categories);
        list=findViewById(R.id.annual_list); list.setLayoutManager(new LinearLayoutManager(this));
        yearLabel.setOnClickListener(v -> chooseYear());
        findViewById(R.id.annual_previous).setOnClickListener(v -> changeYear(year-1));
        findViewById(R.id.annual_next).setOnClickListener(v -> changeYear(year+1));
        findViewById(R.id.annual_back).setOnClickListener(v -> back());
        categories.setOnClickListener(v -> showCategories());
        findViewById(R.id.annual_checkin_card).setOnClickListener(v -> showCheckIns());
        findViewById(R.id.annual_by_month).setOnClickListener(v -> selectMode(false));
        findViewById(R.id.annual_by_category).setOnClickListener(v -> selectMode(true));
        findViewById(R.id.annual_category_expense).setOnClickListener(v -> selectType(false));
        findViewById(R.id.annual_category_income).setOnClickListener(v -> selectType(true));
        loadYear();
    }
    private void chooseYear() {
        NumberPicker picker=new NumberPicker(this); picker.setMinValue(1900); picker.setMaxValue(2200); picker.setValue(year); picker.setWrapSelectorWheel(false);
        new AlertDialog.Builder(this).setTitle("选择年份").setView(picker).setNegativeButton("取消",null).setPositiveButton("查看",(d,w) -> { picker.clearFocus(); changeYear(picker.getValue()); }).show();
    }
    private void changeYear(int value) { if(value<1900 || value>2200) return; year=value; month=0; day=null; categoryGroup=null; categoryLeaf=null; loadYear(); }
    private void loadYear() {
        if(load!=null) load.dispose();
        final int requested=year; loading=true; error=null; data=null; render();
        load=Single.fromCallable(() -> {
            synchronized(LitePalSupport.class) {
                Map<Long,AccountCategory> roots=new HashMap<>();
                for(AccountCategory root:LitePal.where("pid = ?","0").find(AccountCategory.class)) roots.put(root.getId(),root);
                List<Account> accounts=LitePal.where("date like ?",String.format(Locale.ROOT,"%04d-%%",requested)).find(Account.class,true);
                return new Data(new AnnualSummary(requested,accounts),roots,LitePal.where("date like ?",String.format(Locale.ROOT,"%04d-%%",requested)).order("date desc").find(CheckInRecord.class));
            }
        }).subscribeOn(Schedulers.io()).observeOn(AndroidSchedulers.mainThread()).subscribe(result -> {
            if(requested!=year) return; data=result; loading=false; render();
        }, failure -> { if(requested==year) { loading=false; error="加载失败，点击此处重试"; render(); } });
    }
    private void selectMode(boolean category) {
        if(byCategory==category) return;
        byCategory=category; month=0; day=null; categoryGroup=null; categoryLeaf=null;
        render(); list.scrollToPosition(0);
    }
    private void selectType(boolean income) {
        if(categoryIncome==income) return;
        categoryIncome=income; categoryGroup=null; categoryLeaf=null;
        render(); list.scrollToPosition(0);
    }
    private AnnualSummary.Bucket bucket() {
        if(data!=null && byCategory && categoryGroup!=null)
            return AnnualSummary.summarize(new ReportTotals(data.summary.total.accounts,data.roots).records(categoryIncome,categoryGroup,categoryLeaf));
        return data==null ? new AnnualSummary.Bucket() : day!=null ? data.summary.day(day) : month>0 ? data.summary.month(month) : data.summary.total;
    }
    private void render() {
        yearLabel.setText(year+"年 ▾");
        findViewById(R.id.annual_by_month).setSelected(!byCategory);
        findViewById(R.id.annual_by_category).setSelected(byCategory);
        findViewById(R.id.annual_category_types).setVisibility(byCategory ? View.VISIBLE : View.GONE);
        findViewById(R.id.annual_category_expense).setSelected(!categoryIncome);
        findViewById(R.id.annual_category_income).setSelected(categoryIncome);
        path.setText(byCategory ? year+"年 · "+(categoryIncome ? "收入" : "支出")+(categoryGroup==null ? "分类" : " / "+categoryGroup)+(categoryLeaf==null ? "" : " / "+categoryLeaf) : day!=null ? day+" · 账单明细" : month>0 ? year+"年"+month+"月 · 每日收支" : year+"年 · 全年收支");
        findViewById(R.id.annual_previous).setEnabled(year>1900); findViewById(R.id.annual_next).setEnabled(year<2200);
        TextView back=findViewById(R.id.annual_back); back.setVisibility((byCategory ? categoryGroup!=null : month>0) ? View.VISIBLE : View.GONE); back.setText(byCategory ? categoryLeaf!=null ? "‹ 子类" : "‹ 分类" : day!=null ? "‹ 本月" : "‹ 全年");
        renderCheckIns();
        AnnualSummary.Bucket bucket=bucket();
        ((TextView)findViewById(R.id.annual_income)).setText(money(bucket.income));
        ((TextView)findViewById(R.id.annual_expense)).setText(money(bucket.expense));
        ((TextView)findViewById(R.id.annual_balance)).setText(money(bucket.balance()));
        String message;
        if(loading) message="正在汇总…";
        else if(error!=null) message=error;
        else if(byCategory) {
            List<Account> records=new ReportTotals(data.summary.total.accounts,data.roots).records(categoryIncome,categoryGroup,categoryLeaf);
            message=records.isEmpty() ? "所选年份暂无"+(categoryIncome ? "收入" : "支出")+"记录" : "全年共 "+records.size()+" 笔 · "+(categoryLeaf!=null ? "按日期从新到旧排列，点击查看完整记录" : categoryGroup!=null ? "点击子分类查看日期明细" : "点击分类查看子分类");
        }
        else if(day!=null) message="当日共 "+bucket.accounts.size()+" 笔账单 · 点击账单查看完整记录";
        else if(month>0) message=(bucket.accounts.isEmpty() ? "这个月暂无账单" : "本月共 "+bucket.accounts.size()+" 笔账单")+" · 点击日期查看明细";
        else if(bucket.accounts.isEmpty()) message="这一年暂无账单 · 可点击月份查看";
        else {
            message="全年 "+bucket.accounts.size()+" 笔账单 · "+data.summary.activeMonths()+" 个月、"+data.summary.activeDays()+" 天有记录";
            int max=data.summary.highestExpenseMonth();
            if(max>0) message+="\n支出最多："+max+"月 · "+money(data.summary.month(max).expense);
        }
        status.setText(message); status.setOnClickListener(error==null ? null : v -> loadYear());
        categories.setVisibility(byCategory ? View.GONE : View.VISIBLE);
        categories.setText((day!=null ? "当日" : month>0 ? "本月" : "年度")+"分类汇总 ›");
        categories.setEnabled(!loading && data!=null && !bucket.accounts.isEmpty()); categories.setAlpha(categories.isEnabled() ? 1f : .45f);
        List<Line> lines=new ArrayList<>();
        if(data!=null) {
            if(byCategory) {
                ReportTotals totals=new ReportTotals(data.summary.total.accounts,data.roots);
                if(categoryLeaf!=null) for(Account account:totals.records(categoryIncome,categoryGroup,categoryLeaf)) lines.add(new Line(account));
                else for(ReportTotals.Part part:totals.breakdown(categoryIncome,categoryGroup)) lines.add(new Line(part));
            }
            else if(day!=null) for(Account account:bucket.accounts) lines.add(new Line(account));
            else if(month>0) for(int i=1;i<=AnnualSummary.daysInMonth(year,month);i++) {
                String date=String.format(Locale.ROOT,"%04d-%02d-%02d",year,month,i);
                lines.add(new Line(month+"月"+i+"日",0,date,data.summary.day(date)));
            }
            else for(int i=1;i<=12;i++) lines.add(new Line(i+"月",i,null,data.summary.month(i)));
        }
        list.setAdapter(new Lines(lines));
    }
    private List<CheckInRecord> scopedCheckIns() {
        List<CheckInRecord> records=new ArrayList<>();
        if(data==null) return records;
        String prefix=!byCategory && day!=null ? day : !byCategory && month>0 ? String.format(Locale.ROOT,"%04d-%02d-",year,month) : "";
        for(CheckInRecord record:data.checkIns) if(record.getDate().startsWith(prefix)) records.add(record);
        return records;
    }
    private int checkInCount(String prefix) {
        int count=0; for(CheckInRecord record:data.checkIns) if(record.getDate().startsWith(prefix)) count++; return count;
    }
    private String checkInScope() { return !byCategory && day!=null ? day : !byCategory && month>0 ? year+"年"+month+"月" : year+"年全年"; }
    private void renderCheckIns() {
        List<CheckInRecord> records=scopedCheckIns();
        ((TextView)findViewById(R.id.annual_checkin_summary)).setText("打了记录 · "+(loading ? "正在加载…" : error!=null ? "暂时无法读取" : checkInScope()+" "+records.size()+"天  ›"));
        ((TextView)findViewById(R.id.annual_checkin_detail)).setText(loading ? "正在读取记录…" : error!=null ? "请点击下方错误提示重试" : records.isEmpty() ? "暂无记录" : "最近："+records.get(0).getDate()+" "+records.get(0).getTime()+" · 点击查看日期");
        findViewById(R.id.annual_checkin_card).setEnabled(!loading && data!=null);
    }
    private void showCheckIns() {
        List<CheckInRecord> records=scopedCheckIns();
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(checkInScope()+" · 打了记录（"+records.size()+"天）").setPositiveButton("关闭",null);
        if(records.isEmpty()) dialog.setMessage("暂无记录");
        else {
            String[] labels=new String[records.size()];
            for(int i=0;i<labels.length;i++) labels[i]=records.get(i).getDate()+"  "+records.get(i).getTime();
            dialog.setItems(labels,null);
        }
        dialog.show();
    }

    private void showCategories() {
        if(data==null) return;
        ReportTotals totals=new ReportTotals(bucket().accounts,data.roots);
        StringBuilder text=new StringBuilder();
        for(boolean income:new boolean[]{true,false}) {
            text.append(income ? "收入分类\n" : "\n支出分类\n");
            List<ReportTotals.Part> parts=totals.breakdown(income);
            if(parts.isEmpty()) text.append("暂无记录\n");
            for(ReportTotals.Part part:parts) text.append(part.name).append("  ").append(money(part.cents)).append("  ·  ").append(part.count).append("笔\n");
        }
        new AlertDialog.Builder(this).setTitle(path.getText()).setMessage(text.toString().trim()).setPositiveButton("关闭",null).show();
    }
    private void open(Line line) {
        if(line.part!=null) {
            if(categoryGroup==null) categoryGroup=line.part.name; else categoryLeaf=line.part.name;
            render(); list.scrollToPosition(0); return;
        }
        if(line.account!=null) {
            Account account=line.account;
            new AlertDialog.Builder(this).setTitle((account.getType()==0 ? "收入 · " : "支出 · ")+AccountDetails.category(account))
                    .setMessage(AccountDetails.dateTime(account)+"\n"+AccountDetails.group(account,data.roots)+" / "+AccountDetails.category(account)+"\n"+money(account.getAmount())+
                            (account.getRemark()==null || account.getRemark().isEmpty() ? "" : "\n\n"+account.getRemark()))
                    .setPositiveButton("关闭",null).show(); return;
        }
        if(month==0) month=line.month; else day=line.day;
        render(); list.scrollToPosition(0);
    }
    private void back() {
        if(byCategory) {
            if(categoryLeaf!=null) categoryLeaf=null;
            else if(categoryGroup!=null) categoryGroup=null;
            else { finish(); return; }
            render(); return;
        }
        if(day!=null) { day=null; render(); } else if(month>0) { month=0; render(); } else finish(); }
    private static String money(long cents) { return "¥"+BookkeepingInput.format(cents); }
    private static final class Line {
        String label,day; int month; AnnualSummary.Bucket bucket; Account account; ReportTotals.Part part;
        Line(String label,int month,String day,AnnualSummary.Bucket bucket) { this.label=label; this.month=month; this.day=day; this.bucket=bucket; }
        Line(Account account) { this.account=account; }
        Line(ReportTotals.Part part) { this.part=part; }
    }
    private final class Lines extends RecyclerView.Adapter<Holder> {
        final List<Line> lines;
        Lines(List<Line> lines) { this.lines=lines; }
        @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent,int type) { return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_annual_period,parent,false)); }
        @Override public void onBindViewHolder(@NonNull Holder holder,int position) {
            Line line=lines.get(position);
            if(line.part!=null) {
                holder.title.setText(line.part.name+"  ›");
                holder.income.setVisibility(categoryIncome ? View.VISIBLE : View.GONE); holder.expense.setVisibility(categoryIncome ? View.GONE : View.VISIBLE);
                holder.income.setText("收入 "+money(line.part.cents)); holder.expense.setText("支出 "+money(line.part.cents));
                holder.detail.setText(line.part.count+" 笔 · "+(categoryGroup==null ? "查看子分类" : "查看日期明细"));
            } else if(line.account==null) {
                holder.title.setText(line.label+"  ›"); holder.income.setVisibility(View.VISIBLE); holder.expense.setVisibility(View.VISIBLE);
                holder.income.setText("收入 "+money(line.bucket.income)); holder.expense.setText("支出 "+money(line.bucket.expense));
                int checkIns=checkInCount(line.day!=null ? line.day : String.format(Locale.ROOT,"%04d-%02d-",year,line.month));
                holder.detail.setText("结余 "+money(line.bucket.balance())+"  ·  "+line.bucket.accounts.size()+" 笔"+(checkIns>0 ? line.day!=null ? " · 打了" : " · 打了 "+checkIns+"天" : ""));
            } else {
                Account account=line.account; boolean income=account.getType()==0;
                holder.title.setText(AccountDetails.dateTime(account)); holder.income.setVisibility(income ? View.VISIBLE : View.GONE); holder.expense.setVisibility(income ? View.GONE : View.VISIBLE);
                holder.income.setText("收入 +"+money(account.getAmount())); holder.expense.setText("支出 −"+money(account.getAmount()));
                holder.detail.setText(AccountDetails.group(account,data.roots)+" / "+AccountDetails.category(account)+(account.getRemark()==null || account.getRemark().isEmpty() ? "" : "\n"+account.getRemark()));
            }
            holder.itemView.setOnClickListener(v -> open(line));
        }
        @Override public int getItemCount() { return lines.size(); }
    }
    private static final class Holder extends RecyclerView.ViewHolder {
        final TextView title,income,expense,detail;
        Holder(View view) { super(view); title=view.findViewById(R.id.annual_row_title); income=view.findViewById(R.id.annual_row_income); expense=view.findViewById(R.id.annual_row_expense); detail=view.findViewById(R.id.annual_row_detail); }
    }
    @Override public void onBackPressed() { back(); }
    @Override public boolean onOptionsItemSelected(MenuItem item) { if(item.getItemId()==android.R.id.home) { back(); return true; } return super.onOptionsItemSelected(item); }
    @Override protected void onSaveInstanceState(@NonNull Bundle state) { state.putInt("year",year); state.putInt("month",month); state.putString("day",day); state.putBoolean("by_category",byCategory); state.putBoolean("category_income",categoryIncome); state.putString("category_group",categoryGroup); state.putString("category_leaf",categoryLeaf); super.onSaveInstanceState(state); }
    @Override protected void onDestroy() { if(load!=null) load.dispose(); super.onDestroy(); }
}
