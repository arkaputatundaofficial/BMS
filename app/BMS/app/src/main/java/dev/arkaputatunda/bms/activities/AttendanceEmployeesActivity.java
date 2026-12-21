package dev.arkaputatunda.bms.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;

import java.util.List;

import dev.arkaputatunda.bms.ApiClient;
import dev.arkaputatunda.bms.AppApi;
import dev.arkaputatunda.bms.R;
import dev.arkaputatunda.bms.adapters.EmployeeAdapter;
import dev.arkaputatunda.bms.models.EmployeeProfile;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AttendanceEmployeesActivity extends AppCompatActivity {

    private RecyclerView rvEmployees;
    private EmployeeAdapter adapter;
    private ProgressBar pbEmployees;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_attendance_employees);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.employeeDirectory), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        MaterialToolbar toolbar = findViewById(R.id.toolbarEmployees);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        rvEmployees = findViewById(R.id.rvEmployees);
        pbEmployees = findViewById(R.id.pbEmployees);
        rvEmployees.setLayoutManager(new LinearLayoutManager(this));
        
        adapter = new EmployeeAdapter(employee -> {
            Intent intent = new Intent(AttendanceEmployeesActivity.this, ProfileActivity.class);
            intent.putExtra("EXTRA_USER_ID", employee.getId());
            startActivity(intent);
        });
        rvEmployees.setAdapter(adapter);

        loadEmployees();
    }

    private void loadEmployees() {
        if (pbEmployees != null) {
            pbEmployees.setVisibility(View.VISIBLE);
        }
        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.getEmployees().enqueue(new Callback<List<EmployeeProfile>>() {
            @Override
            public void onResponse(Call<List<EmployeeProfile>> call, Response<List<EmployeeProfile>> response) {
                if (pbEmployees != null) {
                    pbEmployees.setVisibility(View.GONE);
                }
                if (response.isSuccessful() && response.body() != null) {
                    adapter.setEmployees(response.body());
                } else {
                    Toast.makeText(AttendanceEmployeesActivity.this, "Failed to load employees", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<List<EmployeeProfile>> call, Throwable t) {
                if (pbEmployees != null) {
                    pbEmployees.setVisibility(View.GONE);
                }
                Toast.makeText(AttendanceEmployeesActivity.this, "Error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }
}
