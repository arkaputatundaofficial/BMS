package dev.arkaputatunda.bms.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.textfield.TextInputEditText;

import dev.arkaputatunda.bms.ApiClient;
import dev.arkaputatunda.bms.AppApi;
import dev.arkaputatunda.bms.activities.AuthActivity;
import dev.arkaputatunda.bms.R;
import dev.arkaputatunda.bms.models.ForgotPasswordRequest;
import dev.arkaputatunda.bms.models.MessageResponse;
import dev.arkaputatunda.bms.models.ResetPasswordRequest;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ResetPasswordFragment extends Fragment {

    private LinearLayout layoutStep1, layoutStep2;
    private TextInputEditText etResetEmail, etOtp, etNewPassword, etConfirmNewPassword;
    private Button btnSendOtp, btnVerifyAndReset;
    private String savedEmail = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_reset_password, container, false);

        layoutStep1 = view.findViewById(R.id.layoutStep1);
        layoutStep2 = view.findViewById(R.id.layoutStep2);
        
        etResetEmail = view.findViewById(R.id.etResetEmail);
        etOtp = view.findViewById(R.id.etOtp);
        etNewPassword = view.findViewById(R.id.etNewPassword);
        etConfirmNewPassword = view.findViewById(R.id.etConfirmNewPassword);
        
        btnSendOtp = view.findViewById(R.id.btnSendOtp);
        btnVerifyAndReset = view.findViewById(R.id.btnVerifyAndReset);

        btnSendOtp.setOnClickListener(v -> sendOtp());
        btnVerifyAndReset.setOnClickListener(v -> verifyAndReset());

        return view;
    }

    private void sendOtp() {
        String email = etResetEmail.getText().toString().trim();
        if (email.isEmpty()) {
            Toast.makeText(getContext(), "Please enter your email", Toast.LENGTH_SHORT).show();
            return;
        }

        btnSendOtp.setEnabled(false);
        AppApi appApi = ApiClient.getClient(getContext()).create(AppApi.class);
        appApi.forgotPassword(new ForgotPasswordRequest(email)).enqueue(new Callback<MessageResponse>() {
            @Override
            public void onResponse(Call<MessageResponse> call, Response<MessageResponse> response) {
                btnSendOtp.setEnabled(true);
                if (response.isSuccessful() && response.body() != null) {
                    savedEmail = email;
                    Toast.makeText(getContext(), "OTP sent to email", Toast.LENGTH_SHORT).show();
                    layoutStep1.setVisibility(View.GONE);
                    layoutStep2.setVisibility(View.VISIBLE);
                } else {
                    String errorMsg = "";
                    if (response.errorBody() != null) {
                        try {
                            String errorStr = response.errorBody().string();
                            org.json.JSONObject jObjError = new org.json.JSONObject(errorStr);
                            if (jObjError.has("error")) {
                                errorMsg = jObjError.getString("error");
                            }
                        } catch (Exception e) {
                            errorMsg = response.message();
                        }
                    }
                    AuthActivity.showDialog(getContext(), "Failed to send OTP", errorMsg);
                }
            }

            @Override
            public void onFailure(Call<MessageResponse> call, Throwable t) {
                btnSendOtp.setEnabled(true);
                AuthActivity.showDialog(getContext(), "Network error", t.getMessage());
            }
        });
    }

    private void verifyAndReset() {
        String otp = etOtp.getText().toString().trim();
        String newPassword = etNewPassword.getText().toString().trim();
        String confirmPassword = etConfirmNewPassword.getText().toString().trim();

        if (otp.isEmpty() || newPassword.isEmpty() || confirmPassword.isEmpty()) {
            Toast.makeText(getContext(), "Please fill all fields", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!newPassword.equals(confirmPassword)) {
            etConfirmNewPassword.setError("Passwords do not match");
            return;
        }

        btnVerifyAndReset.setEnabled(false);
        AppApi appApi = ApiClient.getClient(getContext()).create(AppApi.class);
        appApi.resetPassword(new ResetPasswordRequest(savedEmail, otp, newPassword)).enqueue(new Callback<MessageResponse>() {
            @Override
            public void onResponse(Call<MessageResponse> call, Response<MessageResponse> response) {
                btnVerifyAndReset.setEnabled(true);
                if (response.isSuccessful() && response.body() != null) {
                    Toast.makeText(getContext(), "Password reset successfully. Please login.", Toast.LENGTH_LONG).show();
                    getParentFragmentManager().popBackStack();
                } else {
                    String errorMsg = "";
                    if (response.errorBody() != null) {
                        try {
                            String errorStr = response.errorBody().string();
                            org.json.JSONObject jObjError = new org.json.JSONObject(errorStr);
                            if (jObjError.has("error")) {
                                errorMsg = jObjError.getString("error");
                            }
                        } catch (Exception e) {
                            errorMsg = response.message();
                        }
                    }
                    AuthActivity.showDialog(getContext(), "Reset failed", errorMsg);
                }
            }

            @Override
            public void onFailure(Call<MessageResponse> call, Throwable t) {
                btnVerifyAndReset.setEnabled(true);
                AuthActivity.showDialog(getContext(), "Network error", t.getMessage());
            }
        });
    }
}
