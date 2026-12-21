package dev.arkaputatunda.bms;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.DialogFragment;

import com.google.zxing.ResultPoint;
import com.journeyapps.barcodescanner.BarcodeCallback;
import com.journeyapps.barcodescanner.BarcodeResult;
import com.journeyapps.barcodescanner.DecoratedBarcodeView;

import java.util.List;

import dev.arkaputatunda.bms.R;

public class BarcodeScannerDialog extends DialogFragment {

    public interface OnBarcodeScannedListener {
        void onBarcodeScanned(List<String> barcodes);
    }

    private OnBarcodeScannedListener listener;
    private DecoratedBarcodeView barcodeView;
    private ImageView ivSuccessTick;
    private com.google.android.material.checkbox.MaterialCheckBox cbContinuousScanning;
    private ImageButton btnDone;
    private boolean isScanned = false;
    private boolean isContinuousModeAllowed = false;
    private boolean allowMultipleScanning = false;
    private long bufferDurationMs = 2000;
    private long lastScannedTime = 0;
    private String lastScannedBarcode = "";
    private List<String> scannedBarcodes = new java.util.ArrayList<>();
    private android.media.MediaPlayer mediaPlayer;

    public void setOnBarcodeScannedListener(OnBarcodeScannedListener listener) {
        this.listener = listener;
    }

    public void setContinuousScanningAllowed(boolean allowed) {
        this.isContinuousModeAllowed = allowed;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.dialog_barcode_scanner, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        
        barcodeView = view.findViewById(R.id.barcodeScannerView);
        ivSuccessTick = view.findViewById(R.id.ivSuccessTick);
        ImageButton btnBack = view.findViewById(R.id.btnBack);
        btnDone = view.findViewById(R.id.btnDone);
        cbContinuousScanning = view.findViewById(R.id.cbContinuousScanning);

        btnBack.setOnClickListener(v -> dismiss());
        
        android.content.SharedPreferences prefs = requireContext().getSharedPreferences("app_settings", android.content.Context.MODE_PRIVATE);
        allowMultipleScanning = prefs.getBoolean("allow_multiple_scan", false);
        bufferDurationMs = (long) (prefs.getFloat("buffer_duration_seconds", 2.0f) * 1000);
        
        mediaPlayer = android.media.MediaPlayer.create(requireContext(), R.raw.success_beep);
        
        btnDone.setOnClickListener(v -> {
            if (listener != null) {
                listener.onBarcodeScanned(scannedBarcodes);
            }
            dismiss();
        });

        if (isContinuousModeAllowed) {
            cbContinuousScanning.setVisibility(View.VISIBLE);
            cbContinuousScanning.setOnCheckedChangeListener((buttonView, isChecked) -> {
                btnDone.setVisibility(isChecked ? View.VISIBLE : View.GONE);
            });
        } else {
            cbContinuousScanning.setVisibility(View.GONE);
            btnDone.setVisibility(View.GONE);
        }

        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, 100);
        } else {
            startScanning();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 100) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startScanning();
            } else {
                dismiss();
            }
        }
    }

    private void startScanning() {
        barcodeView.decodeSingle(new BarcodeCallback() {
            @Override
            public void barcodeResult(BarcodeResult result) {
                if (isScanned || result.getText() == null) return;
                
                boolean isContinuous = cbContinuousScanning.isChecked();
                String scannedText = result.getText();

                if (isContinuous) {
                    if (!allowMultipleScanning && scannedBarcodes.contains(scannedText)) {
                        barcodeView.postDelayed(() -> startScanning(), 500);
                        return; // Ignore if multiple quantity is not allowed
                    }
                    if (allowMultipleScanning && scannedText.equals(lastScannedBarcode)) {
                        if (System.currentTimeMillis() - lastScannedTime < bufferDurationMs) {
                            barcodeView.postDelayed(() -> startScanning(), 500);
                            return; // Buffer time for consecutive identical scans
                        }
                    }
                    lastScannedBarcode = scannedText;
                    lastScannedTime = System.currentTimeMillis();
                } else {
                    isScanned = true;
                    barcodeView.pause();
                }

                scannedBarcodes.add(scannedText);
                
                if (mediaPlayer != null) {
                    mediaPlayer.seekTo(0);
                    mediaPlayer.start();
                }
                
                // Show success tick
                ivSuccessTick.setVisibility(View.VISIBLE);
                ivSuccessTick.setScaleX(0.5f);
                ivSuccessTick.setScaleY(0.5f);
                ivSuccessTick.setAlpha(0f);
                
                ivSuccessTick.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .alpha(1f)
                        .setDuration(300)
                        .withEndAction(() -> {
                            ivSuccessTick.postDelayed(() -> {
                                ivSuccessTick.setVisibility(View.GONE);
                                if (!isContinuous) {
                                    if (listener != null) {
                                        listener.onBarcodeScanned(scannedBarcodes);
                                    }
                                    dismiss();
                                } else {
                                    // For continuous scanning, keep going.
                                    // Let's decode again.
                                    startScanning();
                                }
                            }, isContinuous ? 200 : 500); 
                        })
                        .start();
            }

            @Override
            public void possibleResultPoints(List<ResultPoint> resultPoints) {
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            barcodeView.resume();
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        barcodeView.pause();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (mediaPlayer != null) {
            mediaPlayer.release();
            mediaPlayer = null;
        }
    }
}
