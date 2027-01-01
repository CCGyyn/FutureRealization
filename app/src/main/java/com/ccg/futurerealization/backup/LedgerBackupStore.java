package com.ccg.futurerealization.backup;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import com.ccg.futurerealization.bean.Account;
import com.ccg.futurerealization.bean.AccountCategory;
import com.ccg.futurerealization.bean.DoSth;
import com.ccg.futurerealization.bean.Note;
import com.ccg.futurerealization.bean.CheckInRecord;

import org.litepal.LitePal;
import org.litepal.crud.LitePalSupport;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** All DB work runs off the UI thread. Restoration never clears existing accounts. */
public final class LedgerBackupStore {
    private LedgerBackupStore() { }

    public static byte[] exportLedger(Context context) {
        return LedgerBackup.encode(snapshot(), new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date()));
    }

    public static LedgerBackup.Data snapshot() {
        LedgerBackup.Data data = new LedgerBackup.Data();
        data.goals = new java.util.ArrayList<>();
        data.notes = new java.util.ArrayList<>();
        data.checkIns = new java.util.ArrayList<>();
        // Match LitePal's lock order for multi-operation transactions.
        synchronized (LitePalSupport.class) {
            SQLiteDatabase db = LitePal.getDatabase();
            db.beginTransaction();
            try {
                for (AccountCategory category : LitePal.findAll(AccountCategory.class)) {
                    LedgerBackup.Category row = new LedgerBackup.Category();
                    row.id = category.getId();
                    row.parentId = category.getPid();
                    row.name = category.getCategory();
                    row.type = category.getType();
                    data.categories.add(row);
                }
                for (Account account : LitePal.findAll(Account.class, true)) {
                    if (account.getAccountCategory() == null) throw new IllegalArgumentException("存在未关联分类的账单，请先修复后备份");
                    LedgerBackup.Entry row = new LedgerBackup.Entry();
                    row.date = account.getDate();
                    row.time = com.ccg.futurerealization.utils.AccountDetails.timeOf(account);
                    row.type = account.getType();
                    row.amountCents = account.getAmount();
                    row.remark = account.getRemark();
                    row.categoryId = account.getAccountCategory().getId();
                    data.accounts.add(row);
                }
                for (DoSth goal : LitePal.findAll(DoSth.class)) {
                    LedgerBackup.Goal row = new LedgerBackup.Goal();
                    row.content = goal.getFuture_content() == null ? "" : goal.getFuture_content();
                    row.completed = !goal.isAbandoned() && Boolean.TRUE.equals(goal.getState());
                    row.abandoned = goal.isAbandoned();
                    row.type = goal.getType() == null ? 0 : goal.getType();
                    data.goals.add(row);
                }
                for (Note note : LitePal.findAll(Note.class)) {
                    LedgerBackup.Memo row = new LedgerBackup.Memo(); row.title = note.getTitle(); row.content = note.getContent(); row.updatedAt = note.getUpdatedAt(); data.notes.add(row);
                }
                for (CheckInRecord record : LitePal.order("date asc").find(CheckInRecord.class)) {
                    LedgerBackup.CheckIn row = new LedgerBackup.CheckIn(); row.date = record.getDate(); row.time = record.getTime(); row.recordedAt = record.getRecordedAt(); data.checkIns.add(row);
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        }
        return data;
    }

    public static int restoreLedger(Context context, LedgerBackup backup) {
        LedgerBackup.validate(backup.data);
        // Match LitePal's lock order for multi-operation transactions.
        synchronized (LitePalSupport.class) {
            SQLiteDatabase db = LitePal.getDatabase();
            db.beginTransaction();
            try {
                if (LitePal.count(Account.class) != 0) throw new IllegalArgumentException("当前已有账单。为防止覆盖或重复导入，请在新手机的空记账本恢复。");
                if (backup.data.goals != null && !backup.data.goals.isEmpty() && LitePal.count(DoSth.class) != 0)
                    throw new IllegalArgumentException("备份包含目标，当前目标列表已有数据。请在新手机的空目标列表恢复，避免重复或覆盖。");
                if (backup.data.notes != null && !backup.data.notes.isEmpty() && LitePal.count(Note.class) != 0)
                    throw new IllegalArgumentException("备份包含笔记，当前笔记列表已有数据。请在空笔记列表恢复，避免重复或覆盖。");
                if (backup.data.checkIns != null && !backup.data.checkIns.isEmpty() && LitePal.count(CheckInRecord.class) != 0)
                    throw new IllegalArgumentException("备份包含打了记录，当前已有记录。请在空记录列表恢复，避免重复或覆盖。");
                com.ccg.futurerealization.utils.CategoryNames.mergeLunchAliases();
                Map<Long, AccountCategory> restored = new HashMap<>();
                List<AccountCategory> existing = LitePal.findAll(AccountCategory.class);
                for (int level = 0; level < 2; level++) {
                    for (LedgerBackup.Category row : backup.data.categories) {
                        if ((row.parentId == 0) != (level == 0)) continue;
                        long parentId = row.parentId == 0 ? 0 : restored.get(row.parentId).getId();
                        String name = row.parentId == 0 ? row.name : com.ccg.futurerealization.utils.CategoryNames.canonical(row.name);
                        AccountCategory category = null;
                        for (AccountCategory candidate : existing) {
                            if (candidate.getPid() == parentId && candidate.getType() == row.type && name.equals(candidate.getCategory())) {
                                category = candidate;
                                break;
                            }
                        }
                        if (category == null) {
                            category = new AccountCategory();
                            category.setCategory(name);
                            category.setPid(parentId);
                            category.setType(row.type);
                            if (!category.save()) throw new IllegalStateException("分类恢复失败，已回滚");
                            existing.add(category);
                        }
                        restored.put(row.id, category);
                    }
                }
                for (LedgerBackup.Entry row : backup.data.accounts) {
                    Account account = new Account();
                    account.setDate(row.date);
                    account.setTime(row.time);
                    account.setType(row.type);
                    account.setAmount(row.amountCents);
                    account.setRemark(row.remark == null ? "" : row.remark);
                    account.setAccountCategory(restored.get(row.categoryId));
                    if (!account.save()) throw new IllegalStateException("账单恢复失败，已回滚");
                }
                if (backup.data.goals != null) for (LedgerBackup.Goal row : backup.data.goals) {
                    DoSth goal = new DoSth();
                    goal.setFuture_content(row.content);
                    goal.setState(row.completed);
                    goal.setAbandoned(Boolean.TRUE.equals(row.abandoned));
                    goal.setType(row.type);
                    if (!goal.save()) throw new IllegalStateException("目标恢复失败，已回滚");
                }
                if (backup.data.notes != null) for (LedgerBackup.Memo row : backup.data.notes) {
                    Note note = new Note(); note.setTitle(row.title); note.setContent(row.content); note.setUpdatedAt(row.updatedAt);
                    if (!note.save()) throw new IllegalStateException("笔记恢复失败，已回滚");
                }
                if (backup.data.checkIns != null) for (LedgerBackup.CheckIn row : backup.data.checkIns) {
                    CheckInRecord record = new CheckInRecord(); record.setDate(row.date); record.setTime(row.time); record.setRecordedAt(row.recordedAt);
                    if (!record.save()) throw new IllegalStateException("打了记录恢复失败，已回滚");
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        }
        return backup.data.accounts.size();
    }
}
