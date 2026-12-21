package dev.arkaputatunda.bms.activities;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.arkaputatunda.bms.ApiClient;
import dev.arkaputatunda.bms.AppApi;
import dev.arkaputatunda.bms.BiometricHelper;
import dev.arkaputatunda.bms.R;
import dev.arkaputatunda.bms.SessionManager;
import dev.arkaputatunda.bms.adapters.FingerprintAdapter;
import dev.arkaputatunda.bms.models.Fingerprint;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.widget.ProgressBar;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;

public class ProfileActivity extends AppCompatActivity {

    // Read Only Views
    private LinearLayout llReadOnlyProfile, llProfileNameContainer, llProfileRoleContainer, llProfileEmailContainer, llProfilePasswordContainer, llProfileUidContainer;
    private TextView tvProfileName, tvProfileRole, tvProfileEmail, tvProfilePassword, tvProfileUid, tvEmailReadme;

    // Schedule Views
    private MaterialCardView cvWeeklySchedule, cvProposedSchedule;
    private Button btnEditSchedule, btnApproveSchedule, btnRejectSchedule;
    private TextView tvNoActiveSchedule, tvProposedScheduleHint;
    private LinearLayout llActiveScheduleList, llProposedScheduleList, llProposedActions;
    private JsonElement currentScheduleJson = null;
    private JsonElement newScheduleJson = null;

    // Fingerprint Views
    private MaterialCardView cvFingerprints;
    private RecyclerView rvFingerprints;
    private ProgressBar pbFingerprints;
    private TextView tvNoFingerprints;
    private FingerprintAdapter fingerprintAdapter;

    // Edit Mode Views
    private LinearLayout llEditProfile;
    private TextInputLayout tilName, tilEmail, tilPassword, tilRole, tilUid;
    private TextInputEditText etName, etEmail, etPassword, etRole, etUid;
    private Button btnCancel, btnSave;
    private NestedScrollView nsvProfileContent;
    private ProgressBar pbProfileLoading;

    // Session and Local Cache
    private SessionManager sessionManager;
    private String serverName = "";
    private String serverEmail = "";
    private String serverRole = "";
    private String serverPassword = "";
    private String serverUid = "";
    private String targetUserId = null;

    // Biometric Authentication
    private BiometricHelper biometricHelper;
    private ActivityResultLauncher<Intent> credentialLauncher;
    private boolean passwordVerifiedInSession = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.profileLayout), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        MaterialToolbar toolbar = findViewById(R.id.topAppBar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        sessionManager = new SessionManager(this);
        targetUserId = getIntent().getStringExtra("EXTRA_USER_ID");
        boolean isOwnProfile = (targetUserId == null || targetUserId.equals(sessionManager.getUserId()));

        // Bind Read Only Views
        llReadOnlyProfile = findViewById(R.id.llReadOnlyProfile);
        llProfileNameContainer = findViewById(R.id.llProfileNameContainer);
        llProfileRoleContainer = findViewById(R.id.llProfileRoleContainer);
        llProfileEmailContainer = findViewById(R.id.llProfileEmailContainer);
        llProfilePasswordContainer = findViewById(R.id.llProfilePasswordContainer);
        llProfileUidContainer = findViewById(R.id.llProfileUidContainer);
        
        tvProfileName = findViewById(R.id.tvProfileName);
        tvProfileRole = findViewById(R.id.tvProfileRole);
        tvProfileEmail = findViewById(R.id.tvProfileEmail);
        tvProfilePassword = findViewById(R.id.tvProfilePassword);
        tvProfileUid = findViewById(R.id.tvProfileUid);
        tvEmailReadme = findViewById(R.id.tvEmailReadme);
        if (tvEmailReadme != null) {
            tvEmailReadme.setPaintFlags(tvEmailReadme.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
            tvEmailReadme.setOnClickListener(v -> showEmailInstructionDialog());
        }

        // Bind Edit Mode Views
        llEditProfile = findViewById(R.id.llEditProfile);
        tilName = findViewById(R.id.tilName);
        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);
        tilRole = findViewById(R.id.tilRole);
        tilUid = findViewById(R.id.tilUid);
        
        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etRole = findViewById(R.id.etRole);
        etUid = findViewById(R.id.etUid);
        
        btnCancel = findViewById(R.id.btnCancel);
        btnSave = findViewById(R.id.btnSave);
        nsvProfileContent = findViewById(R.id.nsvProfileContent);
        pbProfileLoading = findViewById(R.id.pbProfileLoading);

        // Initialize Biometric Auth
        credentialLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (biometricHelper != null) {
                        biometricHelper.handleActivityResult(result.getResultCode());
                    }
                }
        );
        biometricHelper = new BiometricHelper(this, credentialLauncher);

        // Setup pre-populating inputs from SharedPreferences
        String cachedName = sessionManager.getFullName();
        String cachedEmail = sessionManager.getEmail();
        String cachedRole = sessionManager.getRole();
        String cachedPassword = sessionManager.getPassword();

        serverName = cachedName != null ? cachedName : "";
        serverEmail = cachedEmail != null ? cachedEmail : "";
        serverRole = cachedRole != null ? cachedRole : "";
        serverPassword = cachedPassword != null ? cachedPassword : "";

        updateUiFields();

        // Listeners for Mode Actions
        if (isOwnProfile) {
            llProfileNameContainer.setOnClickListener(v -> setEditMode(true));
        } else {
            View editIcon = findViewById(R.id.ivEditIcon);
            if (editIcon != null) {
                editIcon.setVisibility(View.GONE);
            }
            llProfileNameContainer.setClickable(false);
            llProfilePasswordContainer.setVisibility(View.GONE);
        }

        // Attendance card setup
        MaterialCardView cvAttendance = findViewById(R.id.cvAttendance);
        if (cvAttendance != null) {
            if (sessionManager.isAdmin() || isOwnProfile) {
                cvAttendance.setVisibility(View.VISIBLE);
                fetchWeeklyAttendance(targetUserId != null ? targetUserId : sessionManager.getUserId());
                cvAttendance.setOnClickListener(v -> {
                    Intent intent = new Intent(ProfileActivity.this, AttendanceCalendarActivity.class);
                    intent.putExtra("EXTRA_USER_ID", targetUserId != null ? targetUserId : sessionManager.getUserId());
                    startActivity(intent);
                });
            } else {
                cvAttendance.setVisibility(View.GONE);
            }
        }

        // Bind Schedule Views
        cvWeeklySchedule = findViewById(R.id.cvWeeklySchedule);
        cvProposedSchedule = findViewById(R.id.cvProposedSchedule);
        btnEditSchedule = findViewById(R.id.btnEditSchedule);
        btnApproveSchedule = findViewById(R.id.btnApproveSchedule);
        btnRejectSchedule = findViewById(R.id.btnRejectSchedule);
        tvNoActiveSchedule = findViewById(R.id.tvNoActiveSchedule);
        tvProposedScheduleHint = findViewById(R.id.tvProposedScheduleHint);
        llActiveScheduleList = findViewById(R.id.llActiveScheduleList);
        llProposedScheduleList = findViewById(R.id.llProposedScheduleList);
        llProposedActions = findViewById(R.id.llProposedActions);

        btnEditSchedule.setOnClickListener(v -> showScheduleEditorDialog());
        btnApproveSchedule.setOnClickListener(v -> approveSchedule());
        btnRejectSchedule.setOnClickListener(v -> rejectSchedule());

        // Bind Fingerprint Views
        cvFingerprints = findViewById(R.id.cvFingerprints);
        rvFingerprints = findViewById(R.id.rvFingerprints);
        pbFingerprints = findViewById(R.id.pbFingerprints);
        tvNoFingerprints = findViewById(R.id.tvNoFingerprints);

        if (isOwnProfile) {
            cvFingerprints.setVisibility(View.VISIBLE);
            fingerprintAdapter = new FingerprintAdapter(new FingerprintAdapter.OnFingerprintClickListener() {
                @Override
                public void onFingerprintClick(Fingerprint fingerprint) {
                    showFingerprintOptionsDialog(fingerprint);
                }

                @Override
                public void onDeleteClick(Fingerprint fingerprint) {
                    confirmDeleteFingerprint(fingerprint);
                }
            });
            rvFingerprints.setLayoutManager(new LinearLayoutManager(this));
            rvFingerprints.setAdapter(fingerprintAdapter);
            fetchFingerprints();
        } else {
            cvFingerprints.setVisibility(View.GONE);
        }
        
        btnCancel.setOnClickListener(v -> {
            setEditMode(false);
            etName.setText(serverName);
            etEmail.setText(serverEmail);
            etPassword.setText(serverPassword);
            etUid.setText(serverUid);
            passwordVerifiedInSession = false;
        });

        btnSave.setOnClickListener(v -> saveProfileDetails());

        // Change Monitoring text watchers
        TextWatcher changeWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                checkIfFieldsChanged();
            }
        };

        etName.addTextChangedListener(changeWatcher);
        etEmail.addTextChangedListener(changeWatcher);
        etPassword.addTextChangedListener(changeWatcher);
        etUid.addTextChangedListener(changeWatcher);

        // Password verification logic intercepts
        etPassword.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus && !passwordVerifiedInSession) {
                etPassword.clearFocus();
                biometricHelper.authenticate(false, "", success -> {
                    if (success) {
                        passwordVerifiedInSession = true;
                        etPassword.requestFocus();
                        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                        if (imm != null) {
                            imm.showSoftInput(etPassword, InputMethodManager.SHOW_IMPLICIT);
                        }
                    } else {
                        Toast.makeText(ProfileActivity.this, "Authentication failed. Password locked.", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });

        tilPassword.setEndIconOnClickListener(v -> {
            if (!passwordVerifiedInSession) {
                biometricHelper.authenticate(false, "", success -> {
                    if (success) {
                        passwordVerifiedInSession = true;
                        togglePasswordVisibility();
                    } else {
                        Toast.makeText(ProfileActivity.this, "Authentication failed. Access denied.", Toast.LENGTH_SHORT).show();
                    }
                });
            } else {
                togglePasswordVisibility();
            }
        });

        loadProfileFromServer();
    }

    private void updateUiFields() {
        tvProfileName.setText(serverName.isEmpty() ? "—" : serverName);
        tvProfileRole.setText(serverRole.isEmpty() ? "—" : serverRole.toUpperCase());
        tvProfileEmail.setText(serverEmail.isEmpty() ? "—" : serverEmail);
        tvProfilePassword.setText(serverPassword.isEmpty() ? "—" : "•".repeat(serverPassword.length()));
        tvProfileUid.setText(serverUid.isEmpty() ? "—" : serverUid);


        etName.setText(serverName);
        etEmail.setText(serverEmail);
        etPassword.setText(serverPassword);
        etRole.setText(serverRole.toUpperCase());
        etUid.setText(serverUid);
    }

    private void togglePasswordVisibility() {
        int selectionStart = etPassword.getSelectionStart();
        int selectionEnd = etPassword.getSelectionEnd();
        if (etPassword.getTransformationMethod() instanceof PasswordTransformationMethod) {
            etPassword.setTransformationMethod(HideReturnsTransformationMethod.getInstance());
        } else {
            etPassword.setTransformationMethod(PasswordTransformationMethod.getInstance());
        }
        etPassword.setSelection(selectionStart, selectionEnd);
    }

    private void checkIfFieldsChanged() {
        String currentName = etName.getText().toString().trim();
        String currentEmail = etEmail.getText().toString().trim();
        String currentPassword = etPassword.getText().toString().trim();
        String currentUid = etUid.getText().toString().trim();

        boolean changed = !currentName.equals(serverName) 
            || !currentEmail.equals(serverEmail)
            || !currentPassword.equals(serverPassword)
            || !currentUid.equals(serverUid);
        
        btnSave.setEnabled(changed);
    }

    private void setEditMode(boolean editing) {
        if (editing) {
            llReadOnlyProfile.setVisibility(View.GONE);
            llEditProfile.setVisibility(View.VISIBLE);
            passwordVerifiedInSession = false;
            checkIfFieldsChanged();
        } else {
            llReadOnlyProfile.setVisibility(View.VISIBLE);
            llEditProfile.setVisibility(View.GONE);
        }
    }

    private void loadProfileFromServer() {
        if (pbProfileLoading != null) pbProfileLoading.setVisibility(View.VISIBLE);
        if (nsvProfileContent != null) nsvProfileContent.setVisibility(View.GONE);

        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.getProfile(targetUserId).enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (pbProfileLoading != null) pbProfileLoading.setVisibility(View.GONE);
                if (nsvProfileContent != null) nsvProfileContent.setVisibility(View.VISIBLE);

                if (response.isSuccessful() && response.body() != null) {
                    JsonObject body = response.body();
                    if (body.has("profile") && !body.get("profile").isJsonNull()) {
                        JsonObject profile = body.getAsJsonObject("profile");
                        serverName = profile.has("full_name") ? profile.get("full_name").getAsString() : "";
                        serverEmail = profile.has("email") ? profile.get("email").getAsString() : "";
                        serverRole = profile.has("role") ? profile.get("role").getAsString() : "";
                        serverPassword = profile.has("password") ? profile.get("password").getAsString() : "";
                        serverUid = profile.has("uid") && !profile.get("uid").isJsonNull() ? profile.get("uid").getAsString() : "";

                        currentScheduleJson = profile.has("current_schedule") && !profile.get("current_schedule").isJsonNull() ? profile.get("current_schedule") : null;
                        newScheduleJson = profile.has("new_schedule") && !profile.get("new_schedule").isJsonNull() ? profile.get("new_schedule") : null;

                        updateUiFields();
                        updateScheduleUi();

                        boolean isOwnProfile = (targetUserId == null || targetUserId.equals(sessionManager.getUserId()));
                        if (isOwnProfile) {
                            sessionManager.setFullName(serverName);
                            sessionManager.setEmail(serverEmail);
                            sessionManager.setPassword(serverPassword);
                        }
                    }
                } else {
                    Toast.makeText(ProfileActivity.this, "Failed to sync profile from server", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) {
                if (pbProfileLoading != null) pbProfileLoading.setVisibility(View.GONE);
                if (nsvProfileContent != null) nsvProfileContent.setVisibility(View.VISIBLE);
                Toast.makeText(ProfileActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void fetchWeeklyAttendance(String userId) {
        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.getWeeklyAttendance(userId).enqueue(new Callback<java.util.List<String>>() {
            @Override
            public void onResponse(Call<java.util.List<String>> call, Response<java.util.List<String>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    updateWeeklyUi(response.body());
                }
            }

            @Override
            public void onFailure(Call<java.util.List<String>> call, Throwable t) {
                // Silently ignore or log
            }
        });
    }

    private void updateWeeklyUi(java.util.List<String> presentDates) {
        java.time.LocalDate today = java.time.LocalDate.now();
        java.time.LocalDate monday = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));

        int[] textViewsDay = { R.id.tvDay1Name, R.id.tvDay2Name, R.id.tvDay3Name, R.id.tvDay4Name, R.id.tvDay5Name, R.id.tvDay6Name, R.id.tvDay7Name };
        int[] textViewsDate = { R.id.tvDay1Date, R.id.tvDay2Date, R.id.tvDay3Date, R.id.tvDay4Date, R.id.tvDay5Date, R.id.tvDay6Date, R.id.tvDay7Date };
        int[] imageViewsStatus = { R.id.ivDay1Status, R.id.ivDay2Status, R.id.ivDay3Status, R.id.ivDay4Status, R.id.ivDay5Status, R.id.ivDay6Status, R.id.ivDay7Status };

        java.time.format.DateTimeFormatter formatter = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd");

        for (int i = 0; i < 7; i++) {
            java.time.LocalDate date = monday.plusDays(i);
            String dateStr = date.format(formatter);

            TextView tvDate = findViewById(textViewsDate[i]);
            ImageView ivStatus = findViewById(imageViewsStatus[i]);

            if (tvDate != null) {
                tvDate.setText(String.valueOf(date.getDayOfMonth()));
            }

            if (ivStatus != null) {
                if (date.isAfter(today)) {
                    ivStatus.setImageResource(R.drawable.ic_close);
                    ivStatus.setImageTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.GRAY));
                    ivStatus.setAlpha(0.3f);
                } else if (presentDates.contains(dateStr)) {
                    ivStatus.setImageResource(R.drawable.ic_check_circle_filled_green);
                    ivStatus.setImageTintList(null); // use pre-colored asset
                    ivStatus.setAlpha(1.0f);
                } else {
                    // Absent
                    ivStatus.setImageResource(R.drawable.ic_close);
                    ivStatus.setImageTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#F44336"))); // Material Red
                    ivStatus.setAlpha(0.6f);
                }
            }
        }
    }

    private void showEmailInstructionDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Email Change Note")
                .setMessage("Confirming the new email address is a mandatory step towards changing the email address, without which the change in the email address won't take into effect. So the user is advised to keep the email ready for a confirmation email to confirm the action.")
                .setPositiveButton("OK", null)
                .show();
    }

    private void saveProfileDetails() {
        String newName = etName.getText().toString().trim();
        String newEmail = etEmail.getText().toString().trim();
        String newPassword = etPassword.getText().toString().trim();
        String newUid = etUid.getText().toString().trim();

        if (newName.isEmpty()) {
            tilName.setError("Name cannot be empty");
            return;
        } else {
            tilName.setError(null);
        }

        if (newEmail.isEmpty()) {
            tilEmail.setError("Email cannot be empty");
            return;
        } else {
            tilEmail.setError(null);
        }

        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(newEmail).matches()) {
            tilEmail.setError("Please enter a valid email address");
            return;
        } else {
            tilEmail.setError(null);
        }

        if (newPassword.isEmpty()) {
            tilPassword.setError("Password cannot be empty");
            return;
        } else {
            tilPassword.setError(null);
        }

        if (newUid.isEmpty()) {
            tilUid.setError("User ID cannot be empty");
            return;
        } else {
            tilUid.setError(null);
        }

        if (!newEmail.equals(serverEmail)) {
            new AlertDialog.Builder(this)
                .setTitle("Confirm Email Change")
                .setMessage("Confirming the new email address is a mandatory step towards changing the email address, without which the change in the email address won't take into effect. So the user is advised to keep the email ready for a confirmation email to confirm the action.\n\nDo you want to proceed with changing the email address?")
                .setPositiveButton("Confirm", (dialog, which) -> {
                    performProfileSave(newName, newEmail, newPassword, newUid);
                })
                .setNegativeButton("Skip Email", (dialog, which) -> {
                    // Reset email edit text back to server email
                    etEmail.setText(serverEmail);
                    performProfileSave(newName, serverEmail, newPassword, newUid);
                })
                .setNeutralButton("Cancel", null)
                .show();
        } else {
            performProfileSave(newName, serverEmail, newPassword, newUid);
        }
    }

    private void performProfileSave(final String newName, final String emailToSave, final String newPassword, final String newUid) {
        btnSave.setEnabled(false);
        btnCancel.setEnabled(false);

        JsonObject body = new JsonObject();
        body.addProperty("id", targetUserId != null ? targetUserId : sessionManager.getUserId());
        body.addProperty("full_name", newName);
        body.addProperty("email", emailToSave);
        body.addProperty("uid", newUid);
        
        // Only submit the password to the server if it has been updated
        if (!newPassword.equals(serverPassword)) {
            body.addProperty("password", newPassword);
        }

        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.updateProfile(body).enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                btnSave.setEnabled(true);
                btnCancel.setEnabled(true);
                
                if (response.isSuccessful() && response.body() != null) {
                    Toast.makeText(ProfileActivity.this, "Profile updated successfully!", Toast.LENGTH_SHORT).show();
                    
                    serverName = newName;
                    serverEmail = emailToSave;
                    serverPassword = newPassword;
                    serverUid = newUid;
                    
                    updateUiFields();

                    sessionManager.setFullName(serverName);
                    sessionManager.setEmail(serverEmail);
                    sessionManager.setPassword(serverPassword);

                    setEditMode(false);
                } else {
                    String errorMsg = "";
                    try {
                        if (response.errorBody() != null) {
                            String errorStr = response.errorBody().string();
                            JsonObject errObj = com.google.gson.JsonParser.parseString(errorStr).getAsJsonObject();
                            if (errObj.has("error")) {
                                errorMsg = errObj.get("error").getAsString();
                            }
                        }
                    } catch (Exception e) {}
                    
                    if (errorMsg.toLowerCase().contains("email already exists")) {
                        tilEmail.setError("Email already exists");
                    } else {
                        showDialog(ProfileActivity.this, "Update failed", errorMsg);
                    }
                }
            }

            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) {
                btnSave.setEnabled(true);
                btnCancel.setEnabled(true);
                showDialog(ProfileActivity.this, "Network error", t.getMessage());
            }
        });
    }

    public static void showDialog(Context context, String title, String message){
        new AlertDialog.Builder(context)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }

    // =========================================================================
    // Schedule Management Methods
    // =========================================================================

    private void updateScheduleUi() {
        boolean isAdmin = sessionManager.isAdmin();
        boolean isOwnProfile = (targetUserId == null || targetUserId.equals(sessionManager.getUserId()));
        boolean isTargetAdmin = "admin".equalsIgnoreCase(serverRole);

        // Edit schedule button visibility rules:
        // - Admin editing self: Allowed
        // - Admin editing employee: Allowed
        // - Admin viewing another admin: Read-only (forbidden to edit)
        // - Employee: Read-only (cannot edit)
        if (isAdmin) {
            if (isOwnProfile) {
                btnEditSchedule.setVisibility(View.VISIBLE);
            } else if (isTargetAdmin) {
                btnEditSchedule.setVisibility(View.GONE);
            } else {
                btnEditSchedule.setVisibility(View.VISIBLE);
            }
        } else {
            btnEditSchedule.setVisibility(View.GONE);
        }

        // 1. Active Schedule
        if (currentScheduleJson != null && currentScheduleJson.isJsonArray() && currentScheduleJson.getAsJsonArray().size() > 0) {
            tvNoActiveSchedule.setVisibility(View.GONE);
            llActiveScheduleList.setVisibility(View.VISIBLE);
            renderShiftList(llActiveScheduleList, currentScheduleJson);
        } else {
            tvNoActiveSchedule.setVisibility(View.VISIBLE);
            llActiveScheduleList.setVisibility(View.GONE);
            llActiveScheduleList.removeAllViews();
        }

        // 2. Proposed Schedule
        if (newScheduleJson != null && newScheduleJson.isJsonArray() && newScheduleJson.getAsJsonArray().size() > 0) {
            cvProposedSchedule.setVisibility(View.VISIBLE);
            renderShiftList(llProposedScheduleList, newScheduleJson);

            if (isOwnProfile) {
                llProposedActions.setVisibility(View.VISIBLE);
                tvProposedScheduleHint.setText("A new schedule has been proposed for you:");
            } else {
                llProposedActions.setVisibility(View.GONE);
                tvProposedScheduleHint.setText("Proposed schedule pending employee approval:");
            }
        } else {
            cvProposedSchedule.setVisibility(View.GONE);
            llProposedScheduleList.removeAllViews();
        }
    }

    private void renderShiftList(LinearLayout container, JsonElement scheduleJson) {
        container.removeAllViews();
        if (scheduleJson == null || !scheduleJson.isJsonArray() || scheduleJson.getAsJsonArray().size() == 0) {
            return;
        }

        JsonArray array = scheduleJson.getAsJsonArray();
        for (int i = 0; i < array.size(); i++) {
            if (!array.get(i).isJsonObject()) continue;
            JsonObject shift = array.get(i).getAsJsonObject();
            String day = shift.has("day") && !shift.get("day").isJsonNull() ? shift.get("day").getAsString() : "";
            String startTime = shift.has("start_time") && !shift.get("start_time").isJsonNull() ? shift.get("start_time").getAsString() : "";
            String endTime = shift.has("end_time") && !shift.get("end_time").isJsonNull() ? shift.get("end_time").getAsString() : "";
            String label = shift.has("label") && !shift.get("label").isJsonNull() ? shift.get("label").getAsString() : "";

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, 10, 0, 10);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);

            TextView tvDay = new TextView(this);
            tvDay.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f));
            String title = day;
            if (!label.isEmpty()) {
                title += " (" + label + ")";
            }
            tvDay.setText(title);
            tvDay.setTextSize(14f);
            tvDay.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView tvTime = new TextView(this);
            tvTime.setText(startTime + " – " + endTime);
            tvTime.setTextSize(13f);
            tvTime.setTypeface(android.graphics.Typeface.MONOSPACE);

            row.addView(tvDay);
            row.addView(tvTime);
            container.addView(row);
        }
    }

    private void showScheduleEditorDialog() {
        android.widget.ScrollView scrollView = new android.widget.ScrollView(this);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 24);

        TextView tvLabelPrompt = new TextView(this);
        tvLabelPrompt.setText("Shift Label / Description:");
        tvLabelPrompt.setTextSize(12f);
        layout.addView(tvLabelPrompt);

        final android.widget.EditText etShiftLabel = new android.widget.EditText(this);
        etShiftLabel.setHint("e.g. Regular Shift");
        etShiftLabel.setText("Regular Shift");
        layout.addView(etShiftLabel);

        LinearLayout timesLayout = new LinearLayout(this);
        timesLayout.setOrientation(LinearLayout.HORIZONTAL);
        timesLayout.setPadding(0, 20, 0, 16);

        final String[] startTimeHolder = {"09:00"};
        final String[] endTimeHolder = {"17:00"};

        final com.google.android.material.button.MaterialButton btnStartTime = new com.google.android.material.button.MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        btnStartTime.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f));
        btnStartTime.setText("Start: " + startTimeHolder[0]);
        btnStartTime.setOnClickListener(v -> {
            new android.app.TimePickerDialog(ProfileActivity.this, (view, hourOfDay, minute) -> {
                startTimeHolder[0] = String.format(java.util.Locale.US, "%02d:%02d", hourOfDay, minute);
                btnStartTime.setText("Start: " + startTimeHolder[0]);
            }, 9, 0, true).show();
        });

        final com.google.android.material.button.MaterialButton btnEndTime = new com.google.android.material.button.MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        LinearLayout.LayoutParams endParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        endParams.leftMargin = 16;
        btnEndTime.setLayoutParams(endParams);
        btnEndTime.setText("End: " + endTimeHolder[0]);
        btnEndTime.setOnClickListener(v -> {
            new android.app.TimePickerDialog(ProfileActivity.this, (view, hourOfDay, minute) -> {
                endTimeHolder[0] = String.format(java.util.Locale.US, "%02d:%02d", hourOfDay, minute);
                btnEndTime.setText("End: " + endTimeHolder[0]);
            }, 17, 0, true).show();
        });

        timesLayout.addView(btnStartTime);
        timesLayout.addView(btnEndTime);
        layout.addView(timesLayout);

        TextView tvDaysPrompt = new TextView(this);
        tvDaysPrompt.setText("Working Days in Week:");
        tvDaysPrompt.setTextSize(12f);
        tvDaysPrompt.setPadding(0, 8, 0, 8);
        layout.addView(tvDaysPrompt);

        final String[] daysOfWeek = {"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"};
        final android.widget.CheckBox[] checkBoxes = new android.widget.CheckBox[daysOfWeek.length];

        for (int i = 0; i < daysOfWeek.length; i++) {
            checkBoxes[i] = new android.widget.CheckBox(this);
            checkBoxes[i].setText(daysOfWeek[i]);
            if (i < 5) checkBoxes[i].setChecked(true); // default Mon-Fri
            layout.addView(checkBoxes[i]);
        }

        scrollView.addView(layout);

        new AlertDialog.Builder(this)
            .setTitle("Set Weekly Schedule")
            .setView(scrollView)
            .setPositiveButton("Propose Schedule", (dialog, which) -> {
                JsonArray scheduleArray = new JsonArray();
                for (int i = 0; i < daysOfWeek.length; i++) {
                    if (checkBoxes[i].isChecked()) {
                        JsonObject shiftObj = new JsonObject();
                        shiftObj.addProperty("day", daysOfWeek[i]);
                        shiftObj.addProperty("start_time", startTimeHolder[0]);
                        shiftObj.addProperty("end_time", endTimeHolder[0]);
                        shiftObj.addProperty("label", etShiftLabel.getText().toString().trim());
                        scheduleArray.add(shiftObj);
                    }
                }
                submitScheduleProposal(scheduleArray);
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void submitScheduleProposal(JsonArray scheduleArray) {
        String uid = targetUserId != null ? targetUserId : sessionManager.getUserId();
        JsonObject body = new JsonObject();
        body.add("schedule", scheduleArray);

        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.updateSchedule(uid, body).enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(ProfileActivity.this, "Schedule proposal saved successfully!", Toast.LENGTH_SHORT).show();
                    loadProfileFromServer();
                } else {
                    String err = "Failed to update schedule";
                    try {
                        if (response.errorBody() != null) {
                            JsonObject errObj = JsonParser.parseString(response.errorBody().string()).getAsJsonObject();
                            if (errObj.has("error")) err = errObj.get("error").getAsString();
                        }
                    } catch (Exception e) {}
                    Toast.makeText(ProfileActivity.this, err, Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) {
                Toast.makeText(ProfileActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void approveSchedule() {
        btnApproveSchedule.setEnabled(false);
        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.approveSchedule().enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                btnApproveSchedule.setEnabled(true);
                if (response.isSuccessful()) {
                    Toast.makeText(ProfileActivity.this, "Schedule approved successfully!", Toast.LENGTH_SHORT).show();
                    loadProfileFromServer();
                } else {
                    String err = "Failed to approve schedule";
                    try {
                        if (response.errorBody() != null) {
                            JsonObject errObj = JsonParser.parseString(response.errorBody().string()).getAsJsonObject();
                            if (errObj.has("error")) err = errObj.get("error").getAsString();
                        }
                    } catch (Exception e) {}
                    Toast.makeText(ProfileActivity.this, err, Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) {
                btnApproveSchedule.setEnabled(true);
                Toast.makeText(ProfileActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void rejectSchedule() {
        btnRejectSchedule.setEnabled(false);
        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.rejectSchedule().enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                btnRejectSchedule.setEnabled(true);
                if (response.isSuccessful()) {
                    Toast.makeText(ProfileActivity.this, "Schedule proposal rejected", Toast.LENGTH_SHORT).show();
                    loadProfileFromServer();
                } else {
                    Toast.makeText(ProfileActivity.this, "Failed to reject schedule", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) {
                btnRejectSchedule.setEnabled(true);
                Toast.makeText(ProfileActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    // =========================================================================
    // Saved Fingerprint Management Methods
    // =========================================================================

    private void fetchFingerprints() {
        if (pbFingerprints != null) pbFingerprints.setVisibility(View.VISIBLE);
        if (tvNoFingerprints != null) tvNoFingerprints.setVisibility(View.GONE);

        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.getFingerprints().enqueue(new Callback<List<Fingerprint>>() {
            @Override
            public void onResponse(Call<List<Fingerprint>> call, Response<List<Fingerprint>> response) {
                if (pbFingerprints != null) pbFingerprints.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null) {
                    List<Fingerprint> list = response.body();
                    if (fingerprintAdapter != null) {
                        fingerprintAdapter.setFingerprints(list);
                    }
                    if (tvNoFingerprints != null) {
                        tvNoFingerprints.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                    }
                } else {
                    if (tvNoFingerprints != null) tvNoFingerprints.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onFailure(Call<List<Fingerprint>> call, Throwable t) {
                if (pbFingerprints != null) pbFingerprints.setVisibility(View.GONE);
                if (tvNoFingerprints != null) tvNoFingerprints.setVisibility(View.VISIBLE);
            }
        });
    }

    private void showFingerprintOptionsDialog(Fingerprint fp) {
        String[] options = {"Rename fingerprint", "Copy fingerprint id"};
        new AlertDialog.Builder(this)
                .setTitle(fp.getName() != null && !fp.getName().isEmpty() ? fp.getName() : "Fingerprint")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        showRenameFingerprintDialog(fp);
                    } else if (which == 1) {
                        copyFingerprintId(fp);
                    }
                })
                .show();
    }

    private void showRenameFingerprintDialog(Fingerprint fp) {
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setText(fp.getName());
        input.setSelection(input.getText().length());
        input.setHint("Fingerprint Name");

        android.widget.FrameLayout container = new android.widget.FrameLayout(this);
        android.widget.FrameLayout.LayoutParams params = new android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        params.leftMargin = 50;
        params.rightMargin = 50;
        input.setLayoutParams(params);
        container.addView(input);

        new AlertDialog.Builder(this)
                .setTitle("Rename Fingerprint")
                .setView(container)
                .setPositiveButton("Save", (dialog, which) -> {
                    String newName = input.getText().toString().trim();
                    if (!newName.isEmpty()) {
                        renameFingerprint(fp.getId(), newName);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void copyFingerprintId(Fingerprint fp) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null && fp.getId() != null) {
            ClipData clip = ClipData.newPlainText("Fingerprint ID", fp.getId());
            clipboard.setPrimaryClip(clip);
            Toast.makeText(this, "Fingerprint ID copied: " + fp.getId(), Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmDeleteFingerprint(Fingerprint fp) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Fingerprint")
                .setMessage("Are you sure you want to delete '" + fp.getName() + "' (ID: " + fp.getId() + ")? This action cannot be undone.")
                .setPositiveButton("Delete", (dialog, which) -> deleteFingerprint(fp.getId()))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void renameFingerprint(String id, String newName) {
        JsonObject body = new JsonObject();
        body.addProperty("name", newName);

        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.renameFingerprint(id, body).enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(ProfileActivity.this, "Fingerprint renamed successfully", Toast.LENGTH_SHORT).show();
                    fetchFingerprints();
                } else {
                    Toast.makeText(ProfileActivity.this, "Failed to rename fingerprint", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) {
                Toast.makeText(ProfileActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void deleteFingerprint(String id) {
        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.deleteFingerprint(id).enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (response.isSuccessful()) {
                    Toast.makeText(ProfileActivity.this, "Fingerprint deleted", Toast.LENGTH_SHORT).show();
                    fetchFingerprints();
                } else {
                    Toast.makeText(ProfileActivity.this, "Failed to delete fingerprint", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) {
                Toast.makeText(ProfileActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }
}
