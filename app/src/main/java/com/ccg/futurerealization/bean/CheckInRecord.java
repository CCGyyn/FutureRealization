package com.ccg.futurerealization.bean;

import org.litepal.annotation.Column;
import org.litepal.crud.LitePalSupport;

/** One locally recorded day. Duplicate taps on the same date keep the first record. */
public class CheckInRecord extends LitePalSupport {
    private long id;
    @Column(unique = true, nullable = false)
    private String date;
    private String time;
    private long recordedAt;
    public long getId() { return id; }
    public String getDate() { return date; }
    public void setDate(String value) { date=value; }
    public String getTime() { return time; }
    public void setTime(String value) { time=value; }
    public long getRecordedAt() { return recordedAt; }
    public void setRecordedAt(long value) { recordedAt=value; }
}
