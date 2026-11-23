package com.ccg.futurerealization.utils;

import com.ccg.futurerealization.bean.Account;
import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.*;

public class AnnualSummaryTest {
    private Account account(String date,int type,int cents) {
        Account account=new Account(); account.setId((long)cents); account.setDate(date); account.setTime("12:30:00"); account.setType(type); account.setAmount(cents); return account;
    }
    @Test public void aggregatesYearMonthsDaysWithoutMixingYearsOrRoundingCents() {
        AnnualSummary summary=new AnnualSummary(2024,Arrays.asList(account("2024-02-29",0,10001),account("2024-02-29",1,305),account("2024-12-31",1,207),account("2023-12-31",1,900)));
        assertEquals(10001,summary.total.income); assertEquals(512,summary.total.expense); assertEquals(9489,summary.total.balance());
        assertEquals(305,summary.month(2).expense); assertEquals(9696,summary.day("2024-02-29").balance());
        assertEquals(2,summary.activeDays()); assertEquals(2,summary.activeMonths()); assertEquals(2,summary.highestExpenseMonth());
        long income=0,expense=0; for(int month=1;month<=12;month++) { income+=summary.month(month).income; expense+=summary.month(month).expense; }
        assertEquals(summary.total.income,income); assertEquals(summary.total.expense,expense);
        assertEquals(0,summary.day("2024-02-01").accounts.size()); assertEquals(29,AnnualSummary.daysInMonth(2024,2)); assertEquals(28,AnnualSummary.daysInMonth(2025,2));
    }
    @Test public void totalsUseLongsAndEmptyOrInvalidDatesDoNotCreateFalseRecords() {
        AnnualSummary summary=new AnnualSummary(2025,Arrays.asList(account("2025-01-01",1,Integer.MAX_VALUE),account("2025-01-02",1,Integer.MAX_VALUE),account("2025-02-29",1,1),account("2025-13-01",0,1)));
        assertEquals(4294967294L,summary.total.expense); assertEquals(2,summary.total.accounts.size());
        AnnualSummary empty=new AnnualSummary(2026,Collections.emptyList()); assertEquals(0,empty.total.balance()); assertEquals(0,empty.highestExpenseMonth());
    }
}
