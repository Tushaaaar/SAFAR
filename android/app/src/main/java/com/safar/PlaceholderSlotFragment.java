package com.safar;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

public class PlaceholderSlotFragment extends Fragment {
    private static final String ARG_TITLE = "title";
    private static final String ARG_BODY = "body";

    public static PlaceholderSlotFragment newInstance(String title, String body) {
        PlaceholderSlotFragment fragment = new PlaceholderSlotFragment();
        Bundle args = new Bundle();
        args.putString(ARG_TITLE, title);
        args.putString(ARG_BODY, body);
        fragment.setArguments(args);
        return fragment;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        android.widget.LinearLayout layout = new android.widget.LinearLayout(requireContext());
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad, pad, pad);

        TextView titleView = new TextView(requireContext());
        titleView.setTextSize(22f);
        titleView.setTypeface(null, android.graphics.Typeface.BOLD);
        titleView.setText(getArguments() != null ? getArguments().getString(ARG_TITLE, "") : "");

        TextView bodyView = new TextView(requireContext());
        bodyView.setPadding(0, pad / 2, 0, 0);
        bodyView.setText(getArguments() != null ? getArguments().getString(ARG_BODY, "") : "");

        layout.addView(titleView);
        layout.addView(bodyView);
        return layout;
    }
}
