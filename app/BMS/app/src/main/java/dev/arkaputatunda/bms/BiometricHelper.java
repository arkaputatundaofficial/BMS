package dev.arkaputatunda.bms;

import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.NonNull;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;

import java.util.concurrent.Executor;

public class BiometricHelper {

    public interface AuthListener {
        void onResult(boolean success);
    }

    private final FragmentActivity activity;
    private final ActivityResultLauncher<Intent> credentialLauncher;
    private AuthListener currentListener;
    private String cachedPassword = "";

    public BiometricHelper(FragmentActivity activity, ActivityResultLauncher<Intent> credentialLauncher) {
        this.activity = activity;
        this.credentialLauncher = credentialLauncher;
    }

    public void authenticate(boolean worstCasePasswordFlag, String cachedPassword, AuthListener listener) {
        this.currentListener = listener;
        this.cachedPassword = cachedPassword;

        BiometricManager biometricManager = BiometricManager.from(activity);
        int canAuthenticate = biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG);

        if (canAuthenticate == BiometricManager.BIOMETRIC_SUCCESS) {
            showBiometricPrompt(worstCasePasswordFlag);
        } else {
            // Check device lock credentials (PIN/pattern/password)
            KeyguardManager km = (KeyguardManager) activity.getSystemService(Context.KEYGUARD_SERVICE);
            if (km != null && km.isDeviceSecure()) {
                Intent intent = km.createConfirmDeviceCredentialIntent("Authentication Required", "Please verify your identity");
                if (intent != null) {
                    credentialLauncher.launch(intent);
                } else {
                    fallback(worstCasePasswordFlag);
                }
            } else {
                fallback(worstCasePasswordFlag);
            }
        }
    }

    private void showBiometricPrompt(boolean worstCasePasswordFlag) {
        Executor executor = ContextCompat.getMainExecutor(activity);
        BiometricPrompt biometricPrompt = new BiometricPrompt(activity, executor, new BiometricPrompt.AuthenticationCallback() {
            @Override
            public void onAuthenticationError(int errorCode, @NonNull CharSequence errString) {
                super.onAuthenticationError(errorCode, errString);
                
                // Fallback to keyguard if biometric gets canceled or errors out
                KeyguardManager km = (KeyguardManager) activity.getSystemService(Context.KEYGUARD_SERVICE);
                if (km != null && km.isDeviceSecure()) {
                    Intent intent = km.createConfirmDeviceCredentialIntent("Authentication Required", "Please verify your identity");
                    if (intent != null) {
                        credentialLauncher.launch(intent);
                        return;
                    }
                }
                
                fallback(worstCasePasswordFlag);
            }

            @Override
            public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                super.onAuthenticationSucceeded(result);
                if (currentListener != null) {
                    currentListener.onResult(true);
                }
            }

            @Override
            public void onAuthenticationFailed() {
                super.onAuthenticationFailed();
                // Failed attempt
            }
        });

        BiometricPrompt.PromptInfo promptInfo = new BiometricPrompt.PromptInfo.Builder()
                .setTitle("Verification Required")
                .setSubtitle("Please authenticate to proceed")
                .setNegativeButtonText("Cancel")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .build();

        biometricPrompt.authenticate(promptInfo);
    }

    private void fallback(boolean worstCasePasswordFlag) {
        if (worstCasePasswordFlag) {
            showPasswordVerificationDialog();
        } else {
            // If false, straight up display without verification
            if (currentListener != null) {
                currentListener.onResult(true);
            }
        }
    }

    private void showPasswordVerificationDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle("Verify Identity");
        builder.setMessage("Please enter your account password to verify your identity.");

        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(60, 24, 60, 24);

        EditText etVerifyPassword = new EditText(activity);
        etVerifyPassword.setHint("Account Password");
        etVerifyPassword.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        container.addView(etVerifyPassword);
        builder.setView(container);

        builder.setPositiveButton("Verify", (dialog, which) -> {
            String enteredPassword = etVerifyPassword.getText().toString();
            if (enteredPassword.equals(cachedPassword)) {
                if (currentListener != null) {
                    currentListener.onResult(true);
                }
            } else {
                Toast.makeText(activity, "Incorrect password. Verification failed.", Toast.LENGTH_SHORT).show();
                if (currentListener != null) {
                    currentListener.onResult(false);
                }
            }
        });

        builder.setNegativeButton("Cancel", (dialog, which) -> {
            if (currentListener != null) {
                currentListener.onResult(false);
            }
        });

        builder.setCancelable(false);
        builder.show();
    }

    public void handleActivityResult(int resultCode) {
        if (resultCode == FragmentActivity.RESULT_OK) {
            if (currentListener != null) {
                currentListener.onResult(true);
            }
        } else {
            if (currentListener != null) {
                currentListener.onResult(false);
            }
        }
    }
}
