package dev.arkaputatunda.bms.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.gson.JsonObject;

import dev.arkaputatunda.bms.ApiClient;
import dev.arkaputatunda.bms.AppApi;
import dev.arkaputatunda.bms.R;
import dev.arkaputatunda.bms.SessionManager;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MainActivity extends AppCompatActivity {

    Button btnCatalogue, btnEBill;
    TextView tvGreeting;
    SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        sessionManager = new SessionManager(this);
        tvGreeting = findViewById(R.id.tvGreeting);
        
        btnCatalogue = findViewById(R.id.btnCatalogue);
        btnEBill = findViewById(R.id.btnEBill);
        Button btnSettings = findViewById(R.id.btnSettings);
        Button btnAttendance = findViewById(R.id.btnAttendance);

        btnCatalogue.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, CatalogueActivity.class);
            startActivity(intent);
        });

        btnEBill.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, BillingActivity.class);
            startActivity(intent);
        });
        
        if (btnSettings != null) {
            btnSettings.setOnClickListener(v -> {
                Intent intent = new Intent(MainActivity.this, SettingsActivity.class);
                startActivity(intent);
            });
        }

        if (btnAttendance != null) {
            btnAttendance.setOnClickListener(v -> {
                Intent intent = new Intent(MainActivity.this, AttendanceEmployeesActivity.class);
                startActivity(intent);
            });
        }

        Button btnCustomers = findViewById(R.id.btnCustomers);
        if (btnCustomers != null) {
            btnCustomers.setOnClickListener(v -> {
                Intent intent = new Intent(MainActivity.this, CustomersActivity.class);
                startActivity(intent);
            });
        }

        // Background update for profile information
        fetchUserProfile();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sessionManager != null) {
            if (tvGreeting != null) {
                String name = sessionManager.getFullName();
                setGreetingMessage(name == null || name.isEmpty() ? "User" : name);
            }
            Button btnAttendance = findViewById(R.id.btnAttendance);
            if (btnAttendance != null) {
                btnAttendance.setVisibility(sessionManager.isAdmin() ? View.VISIBLE : View.GONE);
            }
        }
    }

    private void fetchUserProfile() {
        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.getProfile(null).enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (response.isSuccessful() && response.body() != null) {
                    JsonObject body = response.body();
                    if (body.has("profile") && !body.get("profile").isJsonNull()) {
                        JsonObject profile = body.getAsJsonObject("profile");
                        String fullName = profile.has("full_name") ? profile.get("full_name").getAsString() : "";
                        String email = profile.has("email") ? profile.get("email").getAsString() : "";
                        String password = profile.has("password") ? profile.get("password").getAsString() : "";
                        
                        sessionManager.setFullName(fullName);
                        sessionManager.setEmail(email);
                        sessionManager.setPassword(password);
                        
                        setGreetingMessage(fullName.isEmpty() ? "User" : fullName);
                    }
                }
            }

            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) {
                // Silent failure on dashboard refresh
            }
        });
    }

    private void setGreetingMessage(String name) {
        String[] greetings = {"Hi", "Hello"};
        java.util.Calendar cal = java.util.Calendar.getInstance();
        int hour = cal.get(java.util.Calendar.HOUR_OF_DAY);
        String timeGreeting;
        if (hour >= 5 && hour < 12) {
            timeGreeting = "Good morning";
        } else if (hour >= 12 && hour < 17) {
            timeGreeting = "Good afternoon";
        } else {
            timeGreeting = "Good evening";
        }
        
        String[] choices = {greetings[0], greetings[1], timeGreeting};
        String greeting = choices[new java.util.Random().nextInt(choices.length)];
        
        tvGreeting.setText(greeting + ", " + name + "!");
    }
}
