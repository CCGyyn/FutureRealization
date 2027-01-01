package com.ccg.futurerealization.db;

import com.ccg.futurerealization.bean.CheckInRecord;
import com.ccg.futurerealization.utils.CheckInDates;
import org.litepal.LitePal;
import org.litepal.crud.LitePalSupport;
import java.util.TimeZone;

public final class CheckInStore {
    private CheckInStore() { }
    public static boolean recordAt(long now) {
        synchronized(LitePalSupport.class) {
            TimeZone zone=TimeZone.getDefault(); String date=CheckInDates.dateAt(now,zone);
            if(LitePal.where("date = ?",date).findFirst(CheckInRecord.class)!=null) return false;
            CheckInRecord record=new CheckInRecord(); record.setDate(date); record.setTime(CheckInDates.timeAt(now,zone)); record.setRecordedAt(now);
            if(!record.save()) throw new IllegalStateException("记录保存失败");
            return true;
        }
    }
    public static Status statusAt(long now) {
        synchronized(LitePalSupport.class) {
            String today=CheckInDates.dateAt(now,TimeZone.getDefault());
            CheckInRecord last=LitePal.order("date desc").findFirst(CheckInRecord.class);
            boolean recorded=LitePal.where("date = ?",today).findFirst(CheckInRecord.class)!=null;
            return new Status(last,last==null ? 0 : CheckInDates.daysBetween(last.getDate(),today),recorded);
        }
    }
    public static final class Status {
        public final CheckInRecord last;
        public final long days;
        public final boolean todayRecorded;
        Status(CheckInRecord last,long days,boolean todayRecorded) { this.last=last; this.days=days; this.todayRecorded=todayRecorded; }
    }
}
