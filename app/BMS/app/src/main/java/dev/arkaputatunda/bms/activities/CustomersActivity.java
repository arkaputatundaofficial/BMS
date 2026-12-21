package dev.arkaputatunda.bms.activities;

import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

import dev.arkaputatunda.bms.ApiClient;
import dev.arkaputatunda.bms.AppApi;
import dev.arkaputatunda.bms.R;
import dev.arkaputatunda.bms.adapters.CustomerAdapter;
import dev.arkaputatunda.bms.models.Customer;
import dev.arkaputatunda.bms.models.MessageResponse;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CustomersActivity extends AppCompatActivity {

    private MaterialToolbar toolbar;
    private TextInputEditText etSearchCustomer;
    private RecyclerView rvCustomers;
    private TextView tvEmptyState;
    private ProgressBar pbLoading;
    private FloatingActionButton fabAddCustomer;

    private CustomerAdapter customerAdapter;
    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable searchRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_customers);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        initViews();
        setupToolbar();
        setupRecyclerView();
        setupSearch();

        fabAddCustomer.setOnClickListener(v -> showAddCustomerDialog());

        // Initial Load
        fetchCustomers();
    }

    private void initViews() {
        toolbar = findViewById(R.id.toolbar);
        etSearchCustomer = findViewById(R.id.etSearchCustomer);
        rvCustomers = findViewById(R.id.rvCustomers);
        tvEmptyState = findViewById(R.id.tvEmptyState);
        pbLoading = findViewById(R.id.pbLoading);
        fabAddCustomer = findViewById(R.id.fabAddCustomer);
    }

    private void setupToolbar() {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowHomeEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void setupRecyclerView() {
        rvCustomers.setLayoutManager(new LinearLayoutManager(this));
        customerAdapter = new CustomerAdapter(new CustomerAdapter.OnCustomerActionListener() {
            @Override
            public void onEdit(Customer customer) {
                showEditCustomerDialog(customer);
            }

            @Override
            public void onDelete(Customer customer) {
                showDeleteConfirmationDialog(customer);
            }
        });
        rvCustomers.setAdapter(customerAdapter);
    }

    private void setupSearch() {
        etSearchCustomer.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                String query = s.toString().trim();
                if (searchRunnable != null) {
                    searchHandler.removeCallbacks(searchRunnable);
                }

                searchRunnable = () -> {
                    if (query.isEmpty()) {
                        fetchCustomers();
                    } else {
                        searchCustomers(query);
                    }
                };
                searchHandler.postDelayed(searchRunnable, 500); // 500ms debounce
            }
        });
    }

    private void fetchCustomers() {
        pbLoading.setVisibility(View.VISIBLE);
        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.getCustomers().enqueue(new Callback<List<Customer>>() {
            @Override
            public void onResponse(@NonNull Call<List<Customer>> call, @NonNull Response<List<Customer>> response) {
                pbLoading.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null) {
                    List<Customer> list = response.body();
                    customerAdapter.setCustomers(list);
                    updateEmptyState(list.isEmpty());
                } else {
                    Toast.makeText(CustomersActivity.this, "Failed to load customers", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<Customer>> call, @NonNull Throwable t) {
                pbLoading.setVisibility(View.GONE);
                Toast.makeText(CustomersActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void searchCustomers(String query) {
        pbLoading.setVisibility(View.VISIBLE);
        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.searchCustomers(query).enqueue(new Callback<List<Customer>>() {
            @Override
            public void onResponse(@NonNull Call<List<Customer>> call, @NonNull Response<List<Customer>> response) {
                pbLoading.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null) {
                    List<Customer> list = response.body();
                    customerAdapter.setCustomers(list);
                    updateEmptyState(list.isEmpty());
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<Customer>> call, @NonNull Throwable t) {
                pbLoading.setVisibility(View.GONE);
            }
        });
    }

    private void updateEmptyState(boolean isEmpty) {
        if (isEmpty) {
            rvCustomers.setVisibility(View.GONE);
            tvEmptyState.setVisibility(View.VISIBLE);
        } else {
            rvCustomers.setVisibility(View.VISIBLE);
            tvEmptyState.setVisibility(View.GONE);
        }
    }

    private void showAddCustomerDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_customer, null);
        TextInputEditText etName = view.findViewById(R.id.etCustomerName);
        TextInputEditText etPhone = view.findViewById(R.id.etCustomerPhone);
        AutoCompleteTextView actvGender = view.findViewById(R.id.actvCustomerGender);
        TextInputEditText etCoins = view.findViewById(R.id.etCustomerCoins);

        // Setup gender dropdown choices
        String[] genders = {"Male", "Female", "Prefer not to say"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, genders);
        actvGender.setAdapter(adapter);

        new AlertDialog.Builder(this)
                .setTitle("Add New Customer")
                .setView(view)
                .setPositiveButton("Add", (dialog, which) -> {
                    String name = etName.getText().toString().trim();
                    String phone = etPhone.getText().toString().trim();
                    String gender = actvGender.getText().toString().trim();
                    String coinsStr = etCoins.getText().toString().trim();

                    if (TextUtils.isEmpty(phone)) {
                        Toast.makeText(CustomersActivity.this, "Phone number is mandatory", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    double coins = 0;
                    if (!TextUtils.isEmpty(coinsStr)) {
                        try {
                            coins = Double.parseDouble(coinsStr);
                        } catch (NumberFormatException e) {
                            coins = 0;
                        }
                    }

                    Customer newCustomer = new Customer(name, phone, gender, coins);
                    saveCustomerToServer(newCustomer);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showEditCustomerDialog(Customer customer) {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_customer, null);
        TextInputEditText etName = view.findViewById(R.id.etCustomerName);
        TextInputEditText etPhone = view.findViewById(R.id.etCustomerPhone);
        AutoCompleteTextView actvGender = view.findViewById(R.id.actvCustomerGender);
        TextInputEditText etCoins = view.findViewById(R.id.etCustomerCoins);

        // Pre-fill values
        etName.setText(customer.getName());
        etPhone.setText(customer.getPhone());
        actvGender.setText(customer.getGender());
        etCoins.setText(String.valueOf((int)customer.getCoinsBalance()));

        // Setup gender dropdown choices
        String[] genders = {"Male", "Female", "Prefer not to say"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, genders);
        actvGender.setAdapter(adapter);

        new AlertDialog.Builder(this)
                .setTitle("Edit Customer")
                .setView(view)
                .setPositiveButton("Save", (dialog, which) -> {
                    String name = etName.getText().toString().trim();
                    String phone = etPhone.getText().toString().trim();
                    String gender = actvGender.getText().toString().trim();
                    String coinsStr = etCoins.getText().toString().trim();

                    if (TextUtils.isEmpty(phone)) {
                        Toast.makeText(CustomersActivity.this, "Phone number is mandatory", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    double coins = 0;
                    if (!TextUtils.isEmpty(coinsStr)) {
                        try {
                            coins = Double.parseDouble(coinsStr);
                        } catch (NumberFormatException e) {
                            coins = 0;
                        }
                    }

                    customer.setName(name);
                    customer.setPhone(phone);
                    customer.setGender(gender);
                    customer.setCoinsBalance(coins);

                    updateCustomerOnServer(customer);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void saveCustomerToServer(Customer customer) {
        pbLoading.setVisibility(View.VISIBLE);
        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.createCustomer(customer).enqueue(new Callback<Customer>() {
            @Override
            public void onResponse(@NonNull Call<Customer> call, @NonNull Response<Customer> response) {
                pbLoading.setVisibility(View.GONE);
                if (response.isSuccessful()) {
                    Toast.makeText(CustomersActivity.this, "Customer added successfully", Toast.LENGTH_SHORT).show();
                    fetchCustomers();
                } else {
                    String errorMsg = "Failed to add customer";
                    try {
                        if (response.errorBody() != null) {
                            errorMsg = response.errorBody().string();
                        }
                    } catch (Exception e) {}
                    if (errorMsg.contains("already exists")) {
                        Toast.makeText(CustomersActivity.this, "A customer with this phone number already exists", Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(CustomersActivity.this, errorMsg, Toast.LENGTH_SHORT).show();
                    }
                }
            }

            @Override
            public void onFailure(@NonNull Call<Customer> call, @NonNull Throwable t) {
                pbLoading.setVisibility(View.GONE);
                Toast.makeText(CustomersActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateCustomerOnServer(Customer customer) {
        pbLoading.setVisibility(View.VISIBLE);
        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.updateCustomer(customer.getId(), customer).enqueue(new Callback<Customer>() {
            @Override
            public void onResponse(@NonNull Call<Customer> call, @NonNull Response<Customer> response) {
                pbLoading.setVisibility(View.GONE);
                if (response.isSuccessful()) {
                    Toast.makeText(CustomersActivity.this, "Customer updated successfully", Toast.LENGTH_SHORT).show();
                    fetchCustomers();
                } else {
                    String errorMsg = "Failed to update customer";
                    try {
                        if (response.errorBody() != null) {
                            errorMsg = response.errorBody().string();
                        }
                    } catch (Exception e) {}
                    Toast.makeText(CustomersActivity.this, errorMsg, Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<Customer> call, @NonNull Throwable t) {
                pbLoading.setVisibility(View.GONE);
                Toast.makeText(CustomersActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showDeleteConfirmationDialog(Customer customer) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Customer")
                .setMessage("Are you sure you want to delete customer " + customer.getDisplayName() + "?")
                .setPositiveButton("Delete", (dialog, which) -> deleteCustomerFromServer(customer.getId()))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteCustomerFromServer(String id) {
        pbLoading.setVisibility(View.VISIBLE);
        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.deleteCustomer(id).enqueue(new Callback<MessageResponse>() {
            @Override
            public void onResponse(@NonNull Call<MessageResponse> call, @NonNull Response<MessageResponse> response) {
                pbLoading.setVisibility(View.GONE);
                if (response.isSuccessful()) {
                    Toast.makeText(CustomersActivity.this, "Customer deleted successfully", Toast.LENGTH_SHORT).show();
                    fetchCustomers();
                } else {
                    Toast.makeText(CustomersActivity.this, "Failed to delete customer", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<MessageResponse> call, @NonNull Throwable t) {
                pbLoading.setVisibility(View.GONE);
                Toast.makeText(CustomersActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }
}
