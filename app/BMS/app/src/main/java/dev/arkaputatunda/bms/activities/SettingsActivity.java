package dev.arkaputatunda.bms.activities;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.util.Pair;
import androidx.documentfile.provider.DocumentFile;

import com.google.android.material.appbar.MaterialToolbar;

import dev.arkaputatunda.bms.ApiClient;
import dev.arkaputatunda.bms.AppApi;
import dev.arkaputatunda.bms.BiometricHelper;
import dev.arkaputatunda.bms.R;
import dev.arkaputatunda.bms.SessionManager;
import dev.arkaputatunda.bms.models.MessageResponse;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import android.net.Uri;
import android.widget.CheckBox;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Date;
import java.text.SimpleDateFormat;
import java.util.Locale;

public class SettingsActivity extends AppCompatActivity {

    private android.widget.LinearLayout llLogout, llDeleteAccount, llProfile;
    private SessionManager sessionManager;
    private com.google.android.material.materialswitch.MaterialSwitch swAllowMultipleScanning;
    private android.widget.LinearLayout llBufferDuration, llAllowMultipleScanning;
    private android.widget.EditText etBufferDuration;
    
    private androidx.activity.result.ActivityResultLauncher<Uri> folderPickerLauncher;
    private byte[] pendingExportBytes;
    private String pendingExportFileName;
    
    private BiometricHelper biometricHelper;
    private androidx.activity.result.ActivityResultLauncher<Intent> credentialLauncher;
    
    private long customStartMs = 0;
    private long customEndMs = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        MaterialToolbar toolbar = findViewById(R.id.topAppBar);
        setSupportActionBar(toolbar);

        sessionManager = new SessionManager(this);
        llLogout = findViewById(R.id.llLogout);
        llDeleteAccount = findViewById(R.id.llDeleteAccount);
        llProfile = findViewById(R.id.llProfile);

        credentialLauncher = registerForActivityResult(
                new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (biometricHelper != null) {
                        biometricHelper.handleActivityResult(result.getResultCode());
                    }
                }
        );
        biometricHelper = new BiometricHelper(this, credentialLauncher);
        swAllowMultipleScanning = findViewById(R.id.swAllowMultipleScanning);
        llAllowMultipleScanning = findViewById(R.id.llAllowMultipleScanning);
        llBufferDuration = findViewById(R.id.llBufferDuration);
        etBufferDuration = findViewById(R.id.etBufferDuration);

        android.content.SharedPreferences prefs = getSharedPreferences("app_settings", android.content.Context.MODE_PRIVATE);
        boolean isMultipleAllowed = prefs.getBoolean("allow_multiple_scan", false);
        swAllowMultipleScanning.setChecked(isMultipleAllowed);
        llBufferDuration.setVisibility(isMultipleAllowed ? android.view.View.VISIBLE : android.view.View.GONE);
        
        float bufferSeconds = prefs.getFloat("buffer_duration_seconds", 2.0f);
        etBufferDuration.setText(String.valueOf(bufferSeconds));

        swAllowMultipleScanning.setOnCheckedChangeListener((buttonView, isChecked) -> {
            prefs.edit().putBoolean("allow_multiple_scan", isChecked).apply();
            llBufferDuration.setVisibility(isChecked ? android.view.View.VISIBLE : android.view.View.GONE);
        });

        etBufferDuration.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(android.text.Editable s) {
                try {
                    float val = Float.parseFloat(s.toString());
                    prefs.edit().putFloat("buffer_duration_seconds", val).apply();
                } catch (NumberFormatException e) {
                    // Ignore empty or invalid
                }
            }
        });

        llLogout.setOnClickListener(v -> logout());
        llDeleteAccount.setOnClickListener(v -> confirmDeleteAccount());
        llProfile.setOnClickListener(v -> {
            Intent intent = new Intent(SettingsActivity.this, ProfileActivity.class);
            startActivity(intent);
        });

        llAllowMultipleScanning.setOnClickListener(v -> {
            swAllowMultipleScanning.setChecked(!swAllowMultipleScanning.isChecked());
        });

        llBufferDuration.setOnClickListener(v -> {
            etBufferDuration.requestFocus();
            android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
            imm.showSoftInput(etBufferDuration, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        });

        folderPickerLauncher = registerForActivityResult(
                new androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree(),
                uri -> {
                    if (uri != null && pendingExportBytes != null) {
                        saveExportedFile(uri);
                    }
                }
        );

        android.widget.LinearLayout llPageSizeSetting = findViewById(R.id.llPageSizeSetting);
        android.widget.TextView tvPageSizeSummary = findViewById(R.id.tvPageSizeSummary);
        
        int pageSize = sessionManager.getPageSize();
        tvPageSizeSummary.setText("Number of items to display at once in the list: " + pageSize);
        
        llPageSizeSetting.setOnClickListener(v -> showPageSizeDialog(tvPageSizeSummary));

        if (getIntent().getBooleanExtra("show_page_size_dialog", false)) {
            showPageSizeDialog(tvPageSizeSummary);
        }
    }

    @Override
    public boolean onCreateOptionsMenu(android.view.Menu menu) {
        if (sessionManager.isAdmin()) {
            getMenuInflater().inflate(R.menu.menu_settings, menu);
            return true;
        }
        return super.onCreateOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(android.view.MenuItem item) {
        if (item.getItemId() == R.id.action_export) {
            showExportDialog();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void logout() {
        sessionManager.logout();
        Intent intent = new Intent(SettingsActivity.this, AuthActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void confirmDeleteAccount() {
        new AlertDialog.Builder(this)
                .setTitle("Delete Account")
                .setMessage("Are you sure you want to permanently delete your account?")
                .setPositiveButton("Yes", (dialog, which) -> deleteAccount())
                .setNegativeButton("No", null)
                .show();
    }

    private void deleteAccount() {
        AppApi AppApi = ApiClient.getClient(this).create(AppApi.class);
        AppApi.deleteAccount().enqueue(new Callback<MessageResponse>() {
            @Override
            public void onResponse(Call<MessageResponse> call, Response<MessageResponse> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(SettingsActivity.this, "Account deleted", Toast.LENGTH_SHORT).show();
                    logout();
                } else {
                    Toast.makeText(SettingsActivity.this, "Failed to delete account", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<MessageResponse> call, Throwable t) {
                showDialog(SettingsActivity.this, "Network error", t.getMessage());
            }
        });
    }

    private void showExportDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_export_data, null);
        CheckBox cbUsers = dialogView.findViewById(R.id.cbUsers);
        CheckBox cbCustomers = dialogView.findViewById(R.id.cbCustomers);
        CheckBox cbInvoices = dialogView.findViewById(R.id.cbInvoices);
        CheckBox cbProducts = dialogView.findViewById(R.id.cbProducts);
        CheckBox cbServices = dialogView.findViewById(R.id.cbServices);
        CheckBox cbLoyaltyRules = dialogView.findViewById(R.id.cbLoyaltyRules);

        LinearLayout llDateRangeContainer = dialogView.findViewById(R.id.llDateRangeContainer);
        Spinner spDateRange = dialogView.findViewById(R.id.spDateRange);
        TextView tvCustomDateRange = dialogView.findViewById(R.id.tvCustomDateRange);

        String[] dateOptions = {"All Time", "Last Month", "Last 3 Months", "Last 6 Months", "Last Year", "Custom"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, dateOptions);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spDateRange.setAdapter(adapter);

        spDateRange.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position == 5) { // Custom
                    tvCustomDateRange.setVisibility(View.VISIBLE);
                } else {
                    tvCustomDateRange.setVisibility(View.GONE);
                }
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        tvCustomDateRange.setOnClickListener(v -> {
            MaterialDatePicker<Pair<Long, Long>> picker = MaterialDatePicker.Builder.dateRangePicker()
                            .setTitleText("Select Date Range")
                            .build();
            picker.addOnPositiveButtonClickListener(selection -> {
                if (selection != null && selection.first != null && selection.second != null) {
                    customStartMs = selection.first;
                    customEndMs = selection.second;
                    SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
                    String startStr = sdf.format(new Date(customStartMs));
                    String endStr = sdf.format(new Date(customEndMs));
                    tvCustomDateRange.setText("Custom: " + startStr + " to " + endStr);
                }
            });
            picker.show(getSupportFragmentManager(), "date_range_picker");
        });

        // Date range container is always visible now as requested.
        // No conditional visibility checking required.

        AlertDialog exportDialog = new AlertDialog.Builder(this)
                .setTitle("Export Database Records")
                .setView(dialogView)
                .setPositiveButton("Export", null)
                .setNegativeButton("Cancel", null)
                .create();

        exportDialog.show();

        exportDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            List<String> selectedTables = new ArrayList<>();
            if (cbUsers.isChecked()) selectedTables.add("users");
            if (cbCustomers.isChecked()) selectedTables.add("customers");
            if (cbInvoices.isChecked()) selectedTables.add("invoices");
            if (cbProducts.isChecked()) selectedTables.add("products");
            if (cbServices.isChecked()) selectedTables.add("services");
            if (cbLoyaltyRules.isChecked()) selectedTables.add("loyalty_rules");

            if (selectedTables.isEmpty()) {
                Toast.makeText(SettingsActivity.this, "Please select at least one table to export.", Toast.LENGTH_SHORT).show();
                return;
            }

            String dateRangeText = "all";
            JsonObject customRangeObj = null;

            if (llDateRangeContainer.getVisibility() == android.view.View.VISIBLE) {
                int pos = spDateRange.getSelectedItemPosition();
                switch (pos) {
                    case 1: dateRangeText = "last_month"; break;
                    case 2: dateRangeText = "last_3_months"; break;
                    case 3: dateRangeText = "last_6_months"; break;
                    case 4: dateRangeText = "last_year"; break;
                    case 5: 
                        dateRangeText = "custom";
                        if (customStartMs == 0 || customEndMs == 0) {
                            Toast.makeText(SettingsActivity.this, "Please select a custom date range first.", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        customRangeObj = new JsonObject();
                        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US);
                        customRangeObj.addProperty("start", sdf.format(new Date(customStartMs)));
                        customRangeObj.addProperty("end", sdf.format(new Date(customEndMs)));
                        break;
                }
            }

            final List<String> finalTables = selectedTables;
            final String finalDateRange = dateRangeText;
            final JsonObject finalCustomRange = customRangeObj;

            if (cbUsers.isChecked()) {
                biometricHelper.authenticate(true, sessionManager.getPassword(), success -> {
                    if (success) {
                        exportDialog.dismiss();
                        triggerExport(finalTables, finalDateRange, finalCustomRange);
                    } else {
                        Toast.makeText(SettingsActivity.this, "Identity verification failed. Export aborted.", Toast.LENGTH_SHORT).show();
                    }
                });
            } else {
                exportDialog.dismiss();
                triggerExport(finalTables, finalDateRange, finalCustomRange);
            }
        });
    }

    private void triggerExport(List<String> tables, String dateRange, JsonObject customRange) {
        JsonObject body = new JsonObject();
        JsonArray tablesArray = new JsonArray();
        for (String t : tables) {
            tablesArray.add(t);
        }
        body.add("tables", tablesArray);
        body.addProperty("dateRange", dateRange);
        if (customRange != null) {
            body.add("customRange", customRange);
        }

        AlertDialog progressDialog = new AlertDialog.Builder(this)
                .setTitle("Exporting")
                .setMessage("Generating Excel sheet. Please wait...")
                .setCancelable(false)
                .create();
        progressDialog.show();

        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.exportData(body).enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                progressDialog.dismiss();
                if (response.isSuccessful() && response.body() != null) {
                    try {
                        pendingExportBytes = response.body().bytes();
                        
                        SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault());
                        pendingExportFileName = "BMS_Export_" + sdf.format(new Date()) + ".xlsx";

                        Toast.makeText(SettingsActivity.this, "Select export folder...", Toast.LENGTH_SHORT).show();
                        folderPickerLauncher.launch(null);

                    } catch (Exception e) {
                        e.printStackTrace();
                        showDialog(SettingsActivity.this, "Export processing error", e.getMessage());
                    }
                } else {
                    showDialog(SettingsActivity.this, "Export failed", response.message());
                }
            }

            @Override
            public void onFailure(Call<okhttp3.ResponseBody> call, Throwable t) {
                progressDialog.dismiss();
                showDialog(SettingsActivity.this, "Export network error", t.getMessage());
            }
        });
    }

    private void saveExportedFile(Uri treeUri) {
        try {
            DocumentFile pickedDir = DocumentFile.fromTreeUri(this, treeUri);
            DocumentFile file = pickedDir.createFile("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", pendingExportFileName);
            if (file != null) {
                java.io.OutputStream os = getContentResolver().openOutputStream(file.getUri());
                os.write(pendingExportBytes);
                os.close();
                Toast.makeText(this, "Data exported successfully: " + pendingExportFileName, Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, "Failed to create file in selected folder", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            e.printStackTrace();
            showDialog(this, "Failed to save file", e.getMessage());
        } finally {
            pendingExportBytes = null;
            pendingExportFileName = null;
        }
    }
    private void showPageSizeDialog(android.widget.TextView tvPageSizeSummary) {
        View view = getLayoutInflater().inflate(R.layout.dialog_page_size, null);
        android.widget.TextView tvCurrentValue = view.findViewById(R.id.tvCurrentValue);
        android.widget.SeekBar sbPageSize = view.findViewById(R.id.sbPageSize);
        
        int currentSize = sessionManager.getPageSize();
        sbPageSize.setProgress(currentSize - 5);
        tvCurrentValue.setText("Page Size: " + currentSize);
        
        sbPageSize.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(android.widget.SeekBar seekBar, int progress, boolean fromUser) {
                tvCurrentValue.setText("Page Size: " + (progress + 5));
            }
            @Override
            public void onStartTrackingTouch(android.widget.SeekBar seekBar) {}
            @Override
            public void onStopTrackingTouch(android.widget.SeekBar seekBar) {}
        });

        new AlertDialog.Builder(this)
            .setView(view)
            .setPositiveButton("Confirm", (dialog, which) -> {
                int newSize = sbPageSize.getProgress() + 5;
                sessionManager.setPageSize(newSize);
                tvPageSizeSummary.setText("Number of items to display at once in the list: " + newSize);
                Toast.makeText(this, "Page size updated to " + newSize, Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    public static void showDialog(Context context, String title, String message){
        new AlertDialog.Builder(context)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("OK", null)
            .show();
    }
}
