package com.ccg.futurerealization.utils;

import com.ccg.futurerealization.bean.AccountCategory;
import java.util.List;

/** Local-hour meal defaults. The end hour is included, e.g. breakfast lasts through 10:59. */
public final class MealCategoryDefaults {
    private MealCategoryDefaults() { }
    public static String nameForHour(int hour) {
        if (hour >= 7 && hour <= 10) return "早餐";
        if (hour >= 11 && hour <= 13) return "午餐";
        if (hour >= 17 && hour <= 20) return "晚餐";
        return null;
    }
    public static AccountCategory find(List<AccountCategory> categories, List<AccountCategory> roots, int hour) {
        String name = nameForHour(hour);
        if (name == null) return null;
        AccountCategory fallback = null;
        for (AccountCategory category : categories) {
            if (!Integer.valueOf(1).equals(category.getType()) || !name.equals(CategoryNames.canonical(category.getCategory()))) continue;
            if (fallback == null) fallback = category;
            for (AccountCategory root : roots) {
                if (root.getId().equals(category.getPid()) && "食".equals(root.getCategory())) return category;
            }
        }
        return fallback;
    }
}
