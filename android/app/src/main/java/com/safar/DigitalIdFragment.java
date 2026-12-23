package com.safar;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.google.zxing.BarcodeFormat;
import com.journeyapps.barcodescanner.BarcodeEncoder;

public class DigitalIdFragment extends Fragment {
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_digital_id, container, false);
        TextView status = view.findViewById(R.id.digitalIdStatus);
        ImageView qrPreview = view.findViewById(R.id.digitalIdQrPreview);
        Button previewBtn = view.findViewById(R.id.generateSampleQr);

        previewBtn.setOnClickListener(v -> renderQr(qrPreview, status, "SAFAR:TOURIST:DEMO-ID"));
        renderQr(qrPreview, status, "SAFAR:TOURIST:DEMO-ID");
        return view;
    }

    private void renderQr(ImageView target, TextView status, String payload) {
        try {
            BarcodeEncoder encoder = new BarcodeEncoder();
            Bitmap bitmap = encoder.encodeBitmap(payload, BarcodeFormat.QR_CODE, 440, 440);
            target.setImageBitmap(bitmap);
        } catch (Exception ex) {
            status.setText("Unable to render QR code preview: " + ex.getMessage());
        }
    }
}
