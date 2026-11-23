package com.ccg.futurerealization.utils;

import com.ccg.futurerealization.bean.Account;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Year -> month -> day totals, computed in integer cents from one ledger snapshot. */
public final class AnnualSummary {
    public final int year;
    public final Bucket total = new Bucket();
    private final Bucket[] months = new Bucket[12];
    private final Map<String, Bucket> days = new TreeMap<>();
    public AnnualSummary(int year, List<Account> accounts) {
        if (year < 1900 || year > 2200) throw new IllegalArgumentException("年份超出范围");
        this.year=year;
        int[] monthDays=new int[12];
        for(int i=0;i<12;i++) { months[i]=new Bucket(); monthDays[i]=daysInMonth(year,i+1); }
        String prefix = String.format(Locale.ROOT,"%04d-",year);
        for(Account account:accounts) {
            String date=account.getDate();
            if(date==null || !date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}") || !date.startsWith(prefix)) continue;
            int month=Integer.parseInt(date.substring(5,7)), day=Integer.parseInt(date.substring(8,10));
            if(month<1 || month>12 || day<1 || day>monthDays[month-1]) continue;
            if(!Integer.valueOf(0).equals(account.getType()) && !Integer.valueOf(1).equals(account.getType())) continue;
            total.add(account); months[month-1].add(account);
            Bucket bucket=days.get(date); if(bucket==null) { bucket=new Bucket(); days.put(date,bucket); } bucket.add(account);
        }
        total.accounts.sort(AccountDetails.NEWEST_FIRST);
        for(Bucket bucket:days.values()) bucket.accounts.sort(AccountDetails.NEWEST_FIRST);
    }
    public Bucket month(int month) { return months[month-1]; }
    public Bucket day(String date) { Bucket result=days.get(date); return result==null ? new Bucket() : result; }
    public int activeDays() { return days.size(); }
    public int activeMonths() { int result=0; for(Bucket month:months) if(!month.accounts.isEmpty()) result++; return result; }
    public int highestExpenseMonth() { long max=0; int result=0; for(int i=0;i<12;i++) if(months[i].expense>max) { max=months[i].expense; result=i+1; } return result; }
    public static int daysInMonth(int year,int month) { return new GregorianCalendar(year,month-1,1).getActualMaximum(Calendar.DAY_OF_MONTH); }
    public static Bucket summarize(List<Account> accounts) {
        Bucket result = new Bucket();
        for (Account account : accounts) result.add(account);
        return result;
    }
    public static final class Bucket {
        public long income,expense;
        public final List<Account> accounts=new ArrayList<>();
        public long balance() { return income-expense; }
        void add(Account account) { long amount=account.getAmount()==null ? 0L : account.getAmount(); if(Integer.valueOf(0).equals(account.getType())) income+=amount; else expense+=amount; accounts.add(account); }
    }
}
