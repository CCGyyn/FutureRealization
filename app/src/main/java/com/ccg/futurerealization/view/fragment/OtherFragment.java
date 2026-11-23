package com.ccg.futurerealization.view.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ccg.futurerealization.R;
import com.ccg.futurerealization.base.BaseFragment;

/**
 * @Description: 其他界面
 * @Author: cgaopeng
 * @CreateDate: 21-12-8 上午10:14
 * @Version: 1.0
 */
public class OtherFragment extends BaseFragment {
    @Override
    protected void onCreateViewBefore(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {

    }

    @Override
    protected int getContentViewId() {
        return R.layout.other_fragment;
    }

    @Override
    protected void onCreateViewInit(View rootView) {
        rootView.findViewById(R.id.open_annual_report).setOnClickListener(v -> startActivity(new android.content.Intent(requireContext(),
                com.ccg.futurerealization.view.activity.AnnualReportActivity.class)));
        rootView.findViewById(R.id.open_xls_export).setOnClickListener(v -> startActivity(new android.content.Intent(requireContext(),
                com.ccg.futurerealization.view.activity.XlsExportActivity.class)));
        rootView.findViewById(R.id.open_xls_import).setOnClickListener(v -> startActivity(new android.content.Intent(requireContext(),
                com.ccg.futurerealization.view.activity.XlsImportActivity.class)));
        rootView.findViewById(R.id.open_backup).setOnClickListener(v -> startActivity(new android.content.Intent(requireContext(),
                com.ccg.futurerealization.view.activity.BackupActivity.class)));
    }
}
