package dev.arkaputatunda.bms.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.textfield.TextInputEditText;

import dev.arkaputatunda.bms.ApiClient;
import dev.arkaputatunda.bms.AppApi;
import dev.arkaputatunda.bms.activities.AuthActivity;
import dev.arkaputatunda.bms.activities.MainActivity;
import dev.arkaputatunda.bms.R;
import dev.arkaputatunda.bms.SessionManager;
import dev.arkaputatunda.bms.models.AuthResponse;
import dev.arkaputatunda.bms.models.LoginRequest;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LoginFragment extends Fragment {

    private TextInputEditText etEmail, etPassword;
    private Button btnLogin;
    private TextView tvGoToSignup, tvForgotPassword;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_login, container, false);
        etEmail = view.findViewById(R.id.etEmail);
        etPassword = view.findViewById(R.id.etPassword);
        btnLogin = view.findViewById(R.id.btnLogin);
        tvGoToSignup = view.findViewById(R.id.tvGoToSignup);
        tvForgotPassword = view.findViewById(R.id.tvForgotPassword);

        tvGoToSignup.setPaintFlags(tvGoToSignup.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        tvForgotPassword.setPaintFlags(tvForgotPassword.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);

        btnLogin.setOnClickListener(v -> login());
        tvGoToSignup.setOnClickListener(v -> {
            getParentFragmentManager().beginTransaction()
                    .replace(R.id.auth_fragment_container, new SignupFragment())
                    .addToBackStack(null)
                    .commit();
        });
        tvForgotPassword.setOnClickListener(v -> {
            getParentFragmentManager().beginTransaction()
                    .replace(R.id.auth_fragment_container, new ResetPasswordFragment())
                    .addToBackStack(null)
                    .commit();
        });

        return view;
    }

    private void login() {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(getContext(), "Please enter email and password", Toast.LENGTH_SHORT).show();
            return;
        }
        
        btnLogin.setEnabled(false);

        AppApi AppApi = ApiClient.getClient(getContext()).create(AppApi.class);
        AppApi.login(new LoginRequest(email, password)).enqueue(new Callback<AuthResponse>() {
            @Override
            public void onResponse(Call<AuthResponse> call, Response<AuthResponse> response) {
                btnLogin.setEnabled(true);
                if (response.isSuccessful() && response.body() != null) {
                    AuthResponse authResponse = response.body();
                    SessionManager sessionManager = new SessionManager(requireContext());
                    sessionManager.createLoginSession(
                            authResponse.getUser().getRole(),
                            authResponse.getUser().getId(),
                            authResponse.getUser().getEmail(),
                            authResponse.getUser().getFullName(),
                            authResponse.getUser().getPassword()
                    );
                    
                    Toast.makeText(getContext(), "Login successful!", Toast.LENGTH_SHORT).show();
                    startActivity(new Intent(getActivity(), MainActivity.class));
                    requireActivity().finish();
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
                    AuthActivity.showDialog(getContext(), "Login failed", errorMsg);
                }
            }

            @Override
            public void onFailure(Call<AuthResponse> call, Throwable t) {
                btnLogin.setEnabled(true);
                AuthActivity.showDialog(getContext(), "Network error", t.getMessage());
            }
        });
    }
}
