package com.safar;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

public class SosBottomSheet extends BottomSheetDialogFragment {
    public static final String TAG = "SosBottomSheet";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_sos_bottom_sheet, container, false);
        TextView statusText = view.findViewById(R.id.sosStatusText);
        Button triggerButton = view.findViewById(R.id.triggerSosButton);
        Button dismissButton = view.findViewById(R.id.dismissSosButton);

        triggerButton.setOnClickListener(v -> {
            statusText.setText("SOS trigger queued (pending Member 4 emergency endpoint integration).");
            Toast.makeText(requireContext(), "SOS trigger recorded locally.", Toast.LENGTH_SHORT).show();
        });
        dismissButton.setOnClickListener(v -> dismiss());
        return view;
    }
}
