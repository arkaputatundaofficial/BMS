package dev.arkaputatunda.bms.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.textfield.TextInputEditText;

import dev.arkaputatunda.bms.ApiClient;
import dev.arkaputatunda.bms.AppApi;
import dev.arkaputatunda.bms.activities.AuthActivity;
import dev.arkaputatunda.bms.R;
import dev.arkaputatunda.bms.models.MessageResponse;
import dev.arkaputatunda.bms.models.SignupRequest;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SignupFragment extends Fragment {

    private TextInputEditText etFullName, etEmail, etPassword, etConfirmPassword;
    private RadioGroup rgRole;
    private Button btnSignup;
    private TextView tvGoToLogin;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_signup, container, false);
        
        etFullName = view.findViewById(R.id.etFullName);
        etEmail = view.findViewById(R.id.etEmail);
        etPassword = view.findViewById(R.id.etPassword);
        etConfirmPassword = view.findViewById(R.id.etConfirmPassword);
        rgRole = view.findViewById(R.id.rgRole);
        btnSignup = view.findViewById(R.id.btnSignup);
        tvGoToLogin = view.findViewById(R.id.tvGoToLogin);

        tvGoToLogin.setPaintFlags(tvGoToLogin.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);

        btnSignup.setOnClickListener(v -> signup());
        tvGoToLogin.setOnClickListener(v -> getParentFragmentManager().popBackStack());

        return view;
    }

    private void signup() {
        String fullName = etFullName.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();
        String confirmPassword = etConfirmPassword.getText().toString().trim();

        if (fullName.isEmpty() || email.isEmpty() || password.isEmpty() || confirmPassword.isEmpty()) {
            Toast.makeText(getContext(), "Please fill all fields", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!password.equals(confirmPassword)) {
            etConfirmPassword.setError("Passwords do not match");
            return;
        }

        int selectedId = rgRole.getCheckedRadioButtonId();
        String role = "employee";
        if (selectedId == R.id.rbAdmin) {
            role = "admin";
        }
        
        btnSignup.setEnabled(false);

        AppApi AppApi = ApiClient.getClient(getContext()).create(AppApi.class);
        AppApi.signup(new SignupRequest(email, password, fullName, role)).enqueue(new Callback<MessageResponse>() {
            @Override
            public void onResponse(Call<MessageResponse> call, Response<MessageResponse> response) {
                btnSignup.setEnabled(true);
                if (response.isSuccessful() && response.body() != null) {
                    Toast.makeText(getContext(), "Signup successful! Please login.", Toast.LENGTH_LONG).show();
                    getParentFragmentManager().popBackStack();
                } else {
                    String errorMsg = "";
                    if (response.errorBody() != null) {
                        try {
                            String errorStr = response.errorBody().string();
                            org.json.JSONObject jObjError = new org.json.JSONObject(errorStr);
                            if (jObjError.has("error")) {
                                errorMsg = jObjError.getString("error");
                            } else {
                                errorMsg = response.message();
                            }
                        } catch (Exception e) {
                            errorMsg = response.message();
                        }
                    }
                    AuthActivity.showDialog(getContext(), "Signup failed", errorMsg);
                }
            }

            @Override
            public void onFailure(Call<MessageResponse> call, Throwable t) {
                btnSignup.setEnabled(true);
                AuthActivity.showDialog(getContext(), "Network error", t.getMessage());
            }
        });
    }
}
