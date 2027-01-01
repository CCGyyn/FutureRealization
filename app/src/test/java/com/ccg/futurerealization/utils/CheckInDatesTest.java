package com.ccg.futurerealization.utils;

import org.junit.Test;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.TimeZone;
import static org.junit.Assert.*;

public class CheckInDatesTest {
    private long time(String text,String zone) throws Exception {
        SimpleDateFormat format=new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.ROOT); format.setTimeZone(TimeZone.getTimeZone(zone)); return format.parse(text).getTime();
    }
    @Test public void dayCounterUsesCalendarDatesAcrossYearsAndLeapDays() {
        assertEquals(0,CheckInDates.daysBetween("2026-12-30","2026-12-30"));
        assertEquals(1,CheckInDates.daysBetween("2026-12-30","2026-12-31"));
        assertEquals(2,CheckInDates.daysBetween("2026-12-30","2027-01-01"));
        assertEquals(2,CheckInDates.daysBetween("2024-02-28","2024-03-01"));
        assertEquals(1,CheckInDates.daysBetween("2025-02-28","2025-03-01"));
        assertEquals(0,CheckInDates.daysBetween("2027-01-01","2026-12-31"));
        assertFalse(CheckInDates.validDate("2025-02-29")); assertFalse(CheckInDates.validDate("2027-13-01"));
    }
    @Test public void daylightSavingAndTimezoneDoNotTurnADayInto24Hours() throws Exception {
        TimeZone zone=TimeZone.getTimeZone("America/Los_Angeles");
        long start=time("2026-03-08 00:00:00",zone.getID()),end=CheckInDates.nextMidnight(start,zone);
        assertEquals(23*3600000L,end-start);
        assertEquals(1,CheckInDates.daysBetween(CheckInDates.dateAt(start,zone),CheckInDates.dateAt(end,zone)));
        long china=time("2027-01-01 00:01:00","Asia/Shanghai");
        assertEquals("2027-01-01",CheckInDates.dateAt(china,TimeZone.getTimeZone("Asia/Shanghai")));
        assertEquals("2026-12-31",CheckInDates.dateAt(china,TimeZone.getTimeZone("UTC")));
    }
}
