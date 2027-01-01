package com.ccg.futurerealization.utils;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Counts calendar-date boundaries, independently of DST or hours elapsed. */
public final class CheckInDates {
    private CheckInDates() { }
    public static String dateAt(long now, TimeZone zone) { return format("yyyy-MM-dd",now,zone); }
    public static String timeAt(long now, TimeZone zone) { return format("HH:mm:ss",now,zone); }
    private static String format(String pattern,long now,TimeZone zone) {
        SimpleDateFormat format=new SimpleDateFormat(pattern,Locale.ROOT); format.setTimeZone(zone); return format.format(new Date(now));
    }
    public static boolean validDate(String date) { return parsedDate(date)!=null; }
    private static Date parsedDate(String date) {
        if(date==null || !date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) return null;
        SimpleDateFormat format=new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT); format.setLenient(false); format.setTimeZone(TimeZone.getTimeZone("UTC"));
        ParsePosition position=new ParsePosition(0); Date result=format.parse(date,position); return result!=null && position.getIndex()==10 ? result : null;
    }
    public static long daysBetween(String earlier,String later) {
        Date first=parsedDate(earlier),last=parsedDate(later);
        if(first==null || last==null) throw new IllegalArgumentException("记录日期无效");
        return Math.max(0,(last.getTime()-first.getTime())/86400000L);
    }
    public static long nextMidnight(long now,TimeZone zone) {
        Calendar calendar=Calendar.getInstance(zone); calendar.setTimeInMillis(now); calendar.add(Calendar.DAY_OF_MONTH,1);
        calendar.set(Calendar.HOUR_OF_DAY,0); calendar.set(Calendar.MINUTE,0); calendar.set(Calendar.SECOND,0); calendar.set(Calendar.MILLISECOND,0);
        return calendar.getTimeInMillis();
    }
}
