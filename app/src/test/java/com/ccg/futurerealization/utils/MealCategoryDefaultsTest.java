package com.ccg.futurerealization.utils;

import com.ccg.futurerealization.bean.AccountCategory;
import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.*;

public class MealCategoryDefaultsTest {
    @Test public void includesAllRequestedHoursAndLeavesOtherHoursUnchanged() {
        String[] expected={null,null,null,null,null,null,null,"早餐","早餐","早餐","早餐","午餐","午餐","午餐",null,null,null,"晚餐","晚餐","晚餐","晚餐",null,null,null};
        for(int hour=0;hour<expected.length;hour++) assertEquals("hour="+hour,expected[hour],MealCategoryDefaults.nameForHour(hour));
    }
    private AccountCategory category(long id,long parent,int type,String name) {
        AccountCategory category=new AccountCategory(); category.setId(id); category.setPid(parent); category.setType(type); category.setCategory(name); return category;
    }
    @Test public void selectsExpenseMealInFoodGroupAndSupportsLegacyLunchAlias() {
        AccountCategory food=category(1,0,1,"食"),other=category(2,0,1,"其他");
        AccountCategory income=category(3,1,0,"午餐"),duplicate=category(4,2,1,"午餐"),lunch=category(5,1,1,"中餐");
        assertSame(lunch,MealCategoryDefaults.find(Arrays.asList(income,duplicate,lunch),Arrays.asList(food,other),12));
        assertNull(MealCategoryDefaults.find(Collections.singletonList(income),Collections.singletonList(food),12));
    }
    @Test public void missingMealAndOutsideMealTimesDoNotInventCategories() {
        AccountCategory root=category(1,0,1,"餐饮"),dinner=category(2,1,1,"晚餐");
        assertSame(dinner,MealCategoryDefaults.find(Collections.singletonList(dinner),Collections.singletonList(root),20));
        assertNull(MealCategoryDefaults.find(Collections.singletonList(dinner),Collections.singletonList(root),8));
        assertNull(MealCategoryDefaults.find(Collections.singletonList(dinner),Collections.singletonList(root),21));
    }
}
