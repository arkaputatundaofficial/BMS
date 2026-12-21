package dev.arkaputatunda.bms.activities;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Context;
import android.content.pm.PackageManager;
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
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import android.telephony.SmsManager;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import dev.arkaputatunda.bms.ApiClient;
import dev.arkaputatunda.bms.AppApi;
import dev.arkaputatunda.bms.BarcodeScannerDialog;
import dev.arkaputatunda.bms.R;
import dev.arkaputatunda.bms.adapters.CartAdapter;
import dev.arkaputatunda.bms.adapters.SearchAutoCompleteAdapter;
import dev.arkaputatunda.bms.adapters.CustomerAutoCompleteAdapter;
import dev.arkaputatunda.bms.models.CartItem;
import dev.arkaputatunda.bms.models.Customer;
import dev.arkaputatunda.bms.models.PaginatedResult;
import dev.arkaputatunda.bms.models.Product;
import dev.arkaputatunda.bms.models.Service;
import dev.arkaputatunda.bms.models.InvoiceRequest;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class BillingActivity extends AppCompatActivity {

    private AutoCompleteTextView actvSearchItem;
    private MaterialButton btnScan, btnGenerateBill;
    private android.widget.ImageButton btnAddItem;
    private RecyclerView rvCart;
    private LinearLayout llEmptyCart;
    private MaterialButtonToggleGroup tgPaymentMode;
    private TextView tvTotalAmount, tvSummarySubtotal;
    private MaterialButton btnCash, btnCard, btnUpi;
    private LinearLayout llCustomerContainer, llOrderSummaryContainer;
    private TextInputLayout tilSearchItem;
    private ProgressBar pbSearchLoading;

    // Customer & Calculation Views
    private AutoCompleteTextView actvCustomerSearch;
    private ImageButton btnSearchCustomer;
    private TextView tvCustomerNotFoundWarning;
    private com.google.android.material.card.MaterialCardView cvSelectedCustomer;
    private TextView tvSelectedCustomerName, tvSelectedCustomerPhone, tvSelectedCustomerGender, tvSelectedCustomerCoins;
    private MaterialButton btnClearCustomer;

    // New Customer Inline Form
    private com.google.android.material.card.MaterialCardView cvNewCustomerForm;
    private TextInputEditText etNewCustomerName, etNewCustomerPhone;
    private AutoCompleteTextView actvNewCustomerGender;
    private MaterialButton btnCancelNewCustomer;

    private LinearLayout llCoinRedemptionContainer;
    private RadioGroup rgCoinRedemption;
    private RadioButton rbCoinZero, rbCoinDiv12, rbCoinDiv24, rbCoinCustom;
    private LinearLayout llCustomCoinsContainer;
    private TextInputLayout tilCustomCoins;
    private TextInputEditText etCustomCoins;
    private MaterialButton btnMaxCoins;

    private TextInputEditText etManualDiscount;

    private LinearLayout llGlobalDiscountRow, llCoinDiscountRow, llManualDiscountRow, llCoinsEarnedRow;
    private TextView tvGlobalDiscountLabel, tvSummaryGlobalDiscount, tvCoinDiscountLabel, tvSummaryCoinDiscount, tvSummaryManualDiscount, tvSummaryCoinsEarned;

    // Adapters & States
    private CartAdapter cartAdapter;
    private SearchAutoCompleteAdapter searchAdapter;
    private CustomerAutoCompleteAdapter customerSearchAdapter;
    private ExecutorService executorService;
    private final Handler searchHandler = new Handler(Looper.getMainLooper());

    private Object currentlySelectedItem = null;
    private Runnable searchRunnable;
    private Customer selectedCustomer = null;
    private String pendingPhoneNumber = null;

    // Server-fetched config (with safe defaults)
    private double coinEarningRatio = 50.0;
    private double coinRedemptionRatio = 1.0;
    private double globalDiscountPercent = 10.0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_billing);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        executorService = Executors.newSingleThreadExecutor();

        initViews();
        setupCart();
        setupPaymentToggle();
        setupAutoComplete();
        setupCustomerAutoComplete();
        setupCoinRedemptionListeners();

        btnScan.setOnClickListener(v -> openScanner());

        btnAddItem.setOnClickListener(v -> {
            if (currentlySelectedItem != null) {
                cartAdapter.addItem(currentlySelectedItem);
                actvSearchItem.setText("");
                currentlySelectedItem = null;
            } else {
                Toast.makeText(this, "Please select an item first", Toast.LENGTH_SHORT).show();
            }
        });

        btnGenerateBill.setOnClickListener(v -> handleSendInvoice());

        // Fetch Global Config on Launch
        fetchBillingConfig();
    }

    private void initViews() {
        actvSearchItem = findViewById(R.id.actvSearchItem);
        tilSearchItem = findViewById(R.id.tilSearchItem);
        pbSearchLoading = findViewById(R.id.pbSearchLoading);
        btnScan = findViewById(R.id.btnScan);
        btnAddItem = findViewById(R.id.btnAddItem);
        rvCart = findViewById(R.id.rvCart);
        llEmptyCart = findViewById(R.id.llEmptyCart);
        tgPaymentMode = findViewById(R.id.tgPaymentMode);
        tvTotalAmount = findViewById(R.id.tvTotalAmount);
        btnGenerateBill = findViewById(R.id.btnGenerateBill);
        btnCash = findViewById(R.id.btnCash);
        btnCard = findViewById(R.id.btnCard);
        btnUpi = findViewById(R.id.btnUpi);

        actvCustomerSearch = findViewById(R.id.actvCustomerSearch);
        btnSearchCustomer = findViewById(R.id.btnSearchCustomer);
        tvCustomerNotFoundWarning = findViewById(R.id.tvCustomerNotFoundWarning);
        cvSelectedCustomer = findViewById(R.id.cvSelectedCustomer);
        tvSelectedCustomerName = findViewById(R.id.tvSelectedCustomerName);
        tvSelectedCustomerPhone = findViewById(R.id.tvSelectedCustomerPhone);
        tvSelectedCustomerGender = findViewById(R.id.tvSelectedCustomerGender);
        tvSelectedCustomerCoins = findViewById(R.id.tvSelectedCustomerCoins);
        btnClearCustomer = findViewById(R.id.btnClearCustomer);

        cvNewCustomerForm = findViewById(R.id.cvNewCustomerForm);
        etNewCustomerName = findViewById(R.id.etNewCustomerName);
        etNewCustomerPhone = findViewById(R.id.etNewCustomerPhone);
        actvNewCustomerGender = findViewById(R.id.actvNewCustomerGender);
        btnCancelNewCustomer = findViewById(R.id.btnCancelNewCustomer);

        llCoinRedemptionContainer = findViewById(R.id.llCoinRedemptionContainer);
        rgCoinRedemption = findViewById(R.id.rgCoinRedemption);
        rbCoinZero = findViewById(R.id.rbCoinZero);
        rbCoinDiv12 = findViewById(R.id.rbCoinDiv12);
        rbCoinDiv24 = findViewById(R.id.rbCoinDiv24);
        rbCoinCustom = findViewById(R.id.rbCoinCustom);
        llCustomCoinsContainer = findViewById(R.id.llCustomCoinsContainer);
        tilCustomCoins = findViewById(R.id.tilCustomCoins);
        etCustomCoins = findViewById(R.id.etCustomCoins);
        btnMaxCoins = findViewById(R.id.btnMaxCoins);

        etManualDiscount = findViewById(R.id.etManualDiscount);

        llGlobalDiscountRow = findViewById(R.id.llGlobalDiscountRow);
        tvGlobalDiscountLabel = findViewById(R.id.tvGlobalDiscountLabel);
        tvSummaryGlobalDiscount = findViewById(R.id.tvSummaryGlobalDiscount);

        llCoinDiscountRow = findViewById(R.id.llCoinDiscountRow);
        tvCoinDiscountLabel = findViewById(R.id.tvCoinDiscountLabel);
        tvSummaryCoinDiscount = findViewById(R.id.tvSummaryCoinDiscount);

        llManualDiscountRow = findViewById(R.id.llManualDiscountRow);
        tvSummaryManualDiscount = findViewById(R.id.tvSummaryManualDiscount);

        llCoinsEarnedRow = findViewById(R.id.llCoinsEarnedRow);
        tvSummaryCoinsEarned = findViewById(R.id.tvSummaryCoinsEarned);

        tvSummarySubtotal = findViewById(R.id.tvSummarySubtotal);
        llCustomerContainer = findViewById(R.id.llCustomerContainer);
        llOrderSummaryContainer = findViewById(R.id.llOrderSummaryContainer);
    }

    private void setupCart() {
        rvCart.setLayoutManager(new LinearLayoutManager(this));
        cartAdapter = new CartAdapter(this::updateOrderSummary);

        cartAdapter.registerAdapterDataObserver(new RecyclerView.AdapterDataObserver() {
            @Override
            public void onChanged() { updateEmptyCartView(); }
            @Override
            public void onItemRangeInserted(int positionStart, int itemCount) { updateEmptyCartView(); }
            @Override
            public void onItemRangeRemoved(int positionStart, int itemCount) { updateEmptyCartView(); }
        });

        rvCart.setAdapter(cartAdapter);
        updateEmptyCartView();
    }

    private void updateEmptyCartView() {
        if (cartAdapter.getItemCount() == 0) {
            rvCart.setVisibility(View.GONE);
            llEmptyCart.setVisibility(View.VISIBLE);
            llCustomerContainer.setVisibility(View.GONE);
            llOrderSummaryContainer.setVisibility(View.GONE);
        } else {
            rvCart.setVisibility(View.VISIBLE);
            llEmptyCart.setVisibility(View.GONE);
            llCustomerContainer.setVisibility(View.VISIBLE);
            llOrderSummaryContainer.setVisibility(View.VISIBLE);
        }
    }

    private void setupPaymentToggle() {
        tgPaymentMode.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                animateTick(btnCash, checkedId == R.id.btnCash);
                animateTick(btnCard, checkedId == R.id.btnCard);
                animateTick(btnUpi, checkedId == R.id.btnUpi);
            }
        });
        animateTick(btnCash, true);
        animateTick(btnCard, false);
        animateTick(btnUpi, false);
    }

    private void animateTick(MaterialButton button, boolean show) {
        if (show) {
            button.setIcon(ContextCompat.getDrawable(this, R.drawable.ic_check));
        } else {
            button.setIcon(null);
        }
    }

    private void setupAutoComplete() {
        searchAdapter = new SearchAutoCompleteAdapter(this);
        actvSearchItem.setAdapter(searchAdapter);

        actvSearchItem.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus && actvSearchItem.getText().toString().trim().isEmpty()) {
                actvSearchItem.showDropDown();
            }
        });

        actvSearchItem.setOnClickListener(v -> {
            if (actvSearchItem.getText().toString().trim().isEmpty()) {
                actvSearchItem.showDropDown();
            }
        });

        actvSearchItem.setOnItemClickListener((parent, view, position, id) -> {
            Object item = searchAdapter.getItem(position);
            if (item instanceof String) {
                String str = (String) item;
                if (!str.startsWith("HEADER:")) {
                    actvSearchItem.setText(str);
                    actvSearchItem.setSelection(str.length());
                }
            } else {
                if (item instanceof Product) {
                    Product product = (Product) item;
                    if (product.getStockCount() <= 0) {
                        Toast.makeText(BillingActivity.this, "This product is out of stock", Toast.LENGTH_SHORT).show();
                        actvSearchItem.setText("");
                        return;
                    }
                }
                cartAdapter.addItem(item);
                actvSearchItem.setText("");
                currentlySelectedItem = null;
            }
        });

        actvSearchItem.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                currentlySelectedItem = null;
            }

            @Override
            public void afterTextChanged(Editable s) {
                String query = s.toString().trim();
                if (searchRunnable != null) {
                    searchHandler.removeCallbacks(searchRunnable);
                }

                if (query.isEmpty()) {
                    return;
                }

                searchRunnable = () -> performSearch(query);
                searchHandler.postDelayed(searchRunnable, 500); // 500ms debounce
            }
        });
    }

    private void setSearchLoading(boolean isLoading) {
        if (isLoading) {
            tilSearchItem.setEndIconMode(TextInputLayout.END_ICON_NONE);
            pbSearchLoading.setVisibility(View.VISIBLE);
        } else {
            pbSearchLoading.setVisibility(View.GONE);
            tilSearchItem.setEndIconMode(TextInputLayout.END_ICON_CLEAR_TEXT);
        }
    }

    private void performSearch(String query) {
        setSearchLoading(true);
        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        List<Object> combined = new ArrayList<>();

        api.getProducts(1, query, true).enqueue(new Callback<PaginatedResult<Product>>() {
            @Override
            public void onResponse(@NonNull Call<PaginatedResult<Product>> call, @NonNull Response<PaginatedResult<Product>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().getData().isEmpty()) {
                    combined.add("HEADER:Products");
                    combined.addAll(response.body().getData());
                }

                api.getServices(1, query).enqueue(new Callback<PaginatedResult<Service>>() {
                    @Override
                    public void onResponse(@NonNull Call<PaginatedResult<Service>> call, @NonNull Response<PaginatedResult<Service>> response) {
                        setSearchLoading(false);
                        if (response.isSuccessful() && response.body() != null && !response.body().getData().isEmpty()) {
                            combined.add("HEADER:Services");
                            combined.addAll(response.body().getData());
                        }

                        searchAdapter.setItems(combined);
                        if (!combined.isEmpty()) {
                            actvSearchItem.showDropDown();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<PaginatedResult<Service>> call, @NonNull Throwable t) {
                        setSearchLoading(false);
                        searchAdapter.setItems(combined);
                        if (!combined.isEmpty()) {
                            actvSearchItem.showDropDown();
                        }
                    }
                });
            }

            @Override
            public void onFailure(@NonNull Call<PaginatedResult<Product>> call, @NonNull Throwable t) {
                setSearchLoading(false);
                showDialog(BillingActivity.this, "Search failed", t.getMessage());
            }
        });
    }

    private void openScanner() {
        BarcodeScannerDialog dialog = new BarcodeScannerDialog();
        dialog.setContinuousScanningAllowed(true);
        dialog.setOnBarcodeScannedListener(barcodes -> {
            for (String barcode : barcodes) {
                AppApi api = ApiClient.getClient(this).create(AppApi.class);
                api.getProducts(1, barcode, true).enqueue(new Callback<PaginatedResult<Product>>() {
                    @Override
                    public void onResponse(@NonNull Call<PaginatedResult<Product>> call, @NonNull Response<PaginatedResult<Product>> response) {
                        if (response.isSuccessful() && response.body() != null && !response.body().getData().isEmpty()) {
                            Product p = response.body().getData().get(0);
                            if (p.getStockCount() <= 0) {
                                Toast.makeText(BillingActivity.this, "Scanned product is out of stock", Toast.LENGTH_SHORT).show();
                            } else {
                                cartAdapter.addItem(p);
                                Toast.makeText(BillingActivity.this, "Scanned: " + p.getDisplayName(), Toast.LENGTH_SHORT).show();
                            }
                        } else {
                            Toast.makeText(BillingActivity.this, "Product not found: " + barcode, Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<PaginatedResult<Product>> call, @NonNull Throwable t) {
                        Toast.makeText(BillingActivity.this, "Search failed for " + barcode, Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
        dialog.show(getSupportFragmentManager(), "barcode_scanner");
    }

    static void showDialog(Context context, String title, String message){
        new AlertDialog.Builder(context)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }

    // --- Customer Selection and Configurations ---
    private void setupCustomerAutoComplete() {
        customerSearchAdapter = new CustomerAutoCompleteAdapter(this);
        actvCustomerSearch.setAdapter(customerSearchAdapter);

        actvCustomerSearch.setOnItemClickListener((parent, view, position, id) -> {
            Customer customer = customerSearchAdapter.getItem(position);
            if (customer != null) {
                selectCustomer(customer);
            }
        });

        actvCustomerSearch.addTextChangedListener(new TextWatcher() {
            private Runnable searchCustomerRunnable;
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                tvCustomerNotFoundWarning.setVisibility(View.GONE);
                String query = s.toString().trim();
                if (searchCustomerRunnable != null) {
                    searchHandler.removeCallbacks(searchCustomerRunnable);
                }
                if (query.isEmpty() || (selectedCustomer != null && query.equals(selectedCustomer.getPhone()))) {
                    return;
                }
                searchCustomerRunnable = () -> performCustomerSearch(query);
                searchHandler.postDelayed(searchCustomerRunnable, 500);
            }
        });

        btnSearchCustomer.setOnClickListener(v -> {
            String query = actvCustomerSearch.getText().toString().trim();
            if (TextUtils.isEmpty(query)) {
                Toast.makeText(this, "Please enter customer details to search", Toast.LENGTH_SHORT).show();
                return;
            }
            performExplicitCustomerSearch(query);
        });

        btnClearCustomer.setOnClickListener(v -> clearSelectedCustomer());
        btnCancelNewCustomer.setOnClickListener(v -> cancelNewCustomerForm());
    }

    private void performCustomerSearch(String query) {
        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.searchCustomers(query).enqueue(new Callback<List<Customer>>() {
            @Override
            public void onResponse(@NonNull Call<List<Customer>> call, @NonNull Response<List<Customer>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    customerSearchAdapter.setCustomers(response.body());
                }
            }
            @Override
            public void onFailure(@NonNull Call<List<Customer>> call, @NonNull Throwable t) {}
        });
    }

    private void performExplicitCustomerSearch(String query) {
        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.searchCustomers(query).enqueue(new Callback<List<Customer>>() {
            @Override
            public void onResponse(@NonNull Call<List<Customer>> call, @NonNull Response<List<Customer>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    List<Customer> results = response.body();
                    Customer matched = null;
                    for (Customer c : results) {
                        if ((c.getPhone() != null && c.getPhone().equalsIgnoreCase(query)) ||
                            (c.getName() != null && c.getName().equalsIgnoreCase(query))) {
                            matched = c;
                            break;
                        }
                    }

                    if (matched != null) {
                        selectCustomer(matched);
                        tvCustomerNotFoundWarning.setVisibility(View.GONE);
                    } else {
                        parseSearchQueryAndShowForm(query);
                    }
                } else {
                    parseSearchQueryAndShowForm(query);
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<Customer>> call, @NonNull Throwable t) {
                parseSearchQueryAndShowForm(query);
            }
        });
    }

    private void parseSearchQueryAndShowForm(String query) {
        etNewCustomerName.setText("");
        etNewCustomerPhone.setText("");
        actvNewCustomerGender.setText("");

        // Setup dropdown
        String[] genders = {"Male", "Female", "Prefer not to say"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, genders);
        actvNewCustomerGender.setAdapter(adapter);

        // Detect numeric vs alphabets
        if (query.matches("^[a-zA-Z\\s]+$")) {
            etNewCustomerName.setText(query);
            etNewCustomerPhone.setText("+91 ");
        } else {
            String digitsOnly = query.replaceAll("[^0-9]", "");
            if (digitsOnly.length() > 0) {
                if (query.startsWith("+")) {
                    etNewCustomerPhone.setText(query);
                } else if (query.startsWith("91") && query.length() > 10) {
                    etNewCustomerPhone.setText("+" + query);
                } else {
                    etNewCustomerPhone.setText("+91 " + query);
                }
            } else {
                etNewCustomerName.setText(query);
                etNewCustomerPhone.setText("+91 ");
            }
        }

        // Display inline form card and hide search
        findViewById(R.id.llCustomerSearchContainer).setVisibility(View.GONE);
        cvNewCustomerForm.setVisibility(View.VISIBLE);
        tvCustomerNotFoundWarning.setVisibility(View.GONE);
    }

    private void cancelNewCustomerForm() {
        cvNewCustomerForm.setVisibility(View.GONE);
        findViewById(R.id.llCustomerSearchContainer).setVisibility(View.VISIBLE);
        actvCustomerSearch.setText("");
        tvCustomerNotFoundWarning.setVisibility(View.GONE);
        etNewCustomerName.setText("");
        etNewCustomerPhone.setText("");
        actvNewCustomerGender.setText("");
    }

    private void selectCustomer(Customer customer) {
        selectedCustomer = customer;
        tvCustomerNotFoundWarning.setVisibility(View.GONE);
        cvNewCustomerForm.setVisibility(View.GONE);

        tvSelectedCustomerName.setText(customer.getName() == null || customer.getName().trim().isEmpty() ? "No Name" : customer.getName());
        tvSelectedCustomerPhone.setText("Phone: " + customer.getPhone());
        tvSelectedCustomerGender.setText("Gender: " + (customer.getGender() == null || customer.getGender().trim().isEmpty() ? "Not specified" : customer.getGender()));
        tvSelectedCustomerCoins.setText("Coins Balance: " + (int)customer.getCoinsBalance());

        cvSelectedCustomer.setVisibility(View.VISIBLE);
        findViewById(R.id.llCustomerSearchContainer).setVisibility(View.GONE);
        actvCustomerSearch.setText("");

        llCoinRedemptionContainer.setVisibility(View.VISIBLE);

        fetchCustomerConfig(customer.getId());
    }

    private void clearSelectedCustomer() {
        selectedCustomer = null;
        tvCustomerNotFoundWarning.setVisibility(View.GONE);
        cvSelectedCustomer.setVisibility(View.GONE);
        findViewById(R.id.llCustomerSearchContainer).setVisibility(View.VISIBLE);
        actvCustomerSearch.setText("");

        llCoinRedemptionContainer.setVisibility(View.GONE);
        rgCoinRedemption.check(R.id.rbCoinZero);
        etCustomCoins.setText("");
        tilCustomCoins.setError(null);
        btnGenerateBill.setEnabled(cartAdapter.getItemCount() > 0);

        updateOrderSummary();
    }

    private void fetchBillingConfig() {
        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.getBillingConfig().enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(@NonNull Call<JsonObject> call, @NonNull Response<JsonObject> response) {
                if (response.isSuccessful() && response.body() != null) {
                    JsonObject config = response.body();
                    coinEarningRatio = config.has("coin_earning_ratio") ? config.get("coin_earning_ratio").getAsDouble() : 50.0;
                    coinRedemptionRatio = config.has("coin_redemption_ratio") ? config.get("coin_redemption_ratio").getAsDouble() : 1.0;
                    globalDiscountPercent = config.has("global_discount_percent") ? config.get("global_discount_percent").getAsDouble() : 10.0;
                    updateOrderSummary();
                }
            }
            @Override
            public void onFailure(@NonNull Call<JsonObject> call, @NonNull Throwable t) {}
        });
    }

    private void fetchCustomerConfig(String customerId) {
        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.getCustomer(customerId).enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(@NonNull Call<JsonObject> call, @NonNull Response<JsonObject> response) {
                if (response.isSuccessful() && response.body() != null) {
                    JsonObject data = response.body();

                    if (selectedCustomer != null && data.has("coins_balance")) {
                        double coins = data.get("coins_balance").getAsDouble();
                        selectedCustomer.setCoinsBalance(coins);
                        tvSelectedCustomerCoins.setText("Coins Balance: " + (int)coins);
                    }

                    if (data.has("config")) {
                        JsonObject config = data.getAsJsonObject("config");
                        coinEarningRatio = config.has("coin_earning_ratio") ? config.get("coin_earning_ratio").getAsDouble() : 50.0;
                        coinRedemptionRatio = config.has("coin_redemption_ratio") ? config.get("coin_redemption_ratio").getAsDouble() : 1.0;
                        globalDiscountPercent = config.has("global_discount_percent") ? config.get("global_discount_percent").getAsDouble() : 10.0;
                    }

                    updateOrderSummary();
                }
            }
            @Override
            public void onFailure(@NonNull Call<JsonObject> call, @NonNull Throwable t) {}
        });
    }

    private void setupCoinRedemptionListeners() {
        rgCoinRedemption.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.rbCoinCustom) {
                llCustomCoinsContainer.setVisibility(View.VISIBLE);
                validateCustomCoins();
            } else {
                llCustomCoinsContainer.setVisibility(View.GONE);
                etCustomCoins.setText("");
                tilCustomCoins.setError(null);
                btnGenerateBill.setEnabled(cartAdapter.getItemCount() > 0);
            }
            updateOrderSummary();
        });

        etCustomCoins.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                validateCustomCoins();
                updateOrderSummary();
            }
        });

        btnMaxCoins.setOnClickListener(v -> {
            if (selectedCustomer != null) {
                double subtotal = cartAdapter.getTotalAmount();
                double maxCoinDiscount = 0.5 * subtotal;
                int maxCoinsRedeemable = (int) Math.min(
                        Math.floor(maxCoinDiscount / coinRedemptionRatio),
                        selectedCustomer.getCoinsBalance()
                );
                etCustomCoins.setText(String.valueOf(maxCoinsRedeemable));
            }
        });

        etManualDiscount.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                updateOrderSummary();
            }
        });
    }

    private boolean validateCustomCoins() {
        if (rgCoinRedemption.getCheckedRadioButtonId() != R.id.rbCoinCustom) {
            tilCustomCoins.setError(null);
            btnGenerateBill.setEnabled(cartAdapter.getItemCount() > 0);
            return true;
        }

        String customStr = etCustomCoins.getText().toString().trim();
        if (customStr.isEmpty()) {
            tilCustomCoins.setError("Please input coins in the valid range");
            btnGenerateBill.setEnabled(false);
            return false;
        }

        try {
            int val = Integer.parseInt(customStr);
            if (selectedCustomer != null) {
                double subtotal = cartAdapter.getTotalAmount();
                double maxCoinDiscount = 0.5 * subtotal;
                int maxCoinsRedeemable = (int) Math.min(
                        Math.floor(maxCoinDiscount / coinRedemptionRatio),
                        selectedCustomer.getCoinsBalance()
                );

                if (val < 0 || val > maxCoinsRedeemable) {
                    tilCustomCoins.setError("Input coins in the valid range from 0 to " + maxCoinsRedeemable);
                    btnGenerateBill.setEnabled(false);
                    return false;
                }
            }
        } catch (NumberFormatException e) {
            tilCustomCoins.setError("Please input a valid integer");
            btnGenerateBill.setEnabled(false);
            return false;
        }

        tilCustomCoins.setError(null);
        btnGenerateBill.setEnabled(cartAdapter.getItemCount() > 0);
        return true;
    }

    // --- Sequential Billing Breakdown ---
    private void updateOrderSummary() {
        double subtotal = cartAdapter.getTotalAmount();
        tvSummarySubtotal.setText(String.format("₹%.2f", subtotal));

        double globalDiscountAmount = 0.0;
        double coinDiscountAmount = 0.0;
        double manualDiscountAmount = 0.0;
        int coinsToRedeem = 0;
        int coinsEarned = 0;

        // Apply Global Percentage Discount store-wide dynamically (always, regardless of customer)
        globalDiscountAmount = (subtotal * globalDiscountPercent) / 100.0;
        if (globalDiscountAmount > 0.0) {
            llGlobalDiscountRow.setVisibility(View.VISIBLE);
            tvGlobalDiscountLabel.setText(String.format("Global Discount (%.1f%%)", globalDiscountPercent));
            tvSummaryGlobalDiscount.setText(String.format("-₹%.2f", globalDiscountAmount));
        } else {
            llGlobalDiscountRow.setVisibility(View.GONE);
        }

        if (selectedCustomer != null) {
            double maxCoinDiscount = 0.5 * subtotal;

            int checkedId = rgCoinRedemption.getCheckedRadioButtonId();
            if (checkedId == R.id.rbCoinDiv12) {
                double calculatedDiscount = (subtotal - 0.5 * subtotal) / 12.0;
                double coinsNeeded = calculatedDiscount / coinRedemptionRatio;
                double MathCoins = Math.min(coinsNeeded, selectedCustomer.getCoinsBalance());
                MathCoins = Math.min(MathCoins, maxCoinDiscount / coinRedemptionRatio);
                coinsToRedeem = (int) Math.ceil(MathCoins);
                coinDiscountAmount = coinsToRedeem * coinRedemptionRatio;
            } else if (checkedId == R.id.rbCoinDiv24) {
                double calculatedDiscount = (subtotal - 0.5 * subtotal) / 24.0;
                double coinsNeeded = calculatedDiscount / coinRedemptionRatio;
                double MathCoins = Math.min(coinsNeeded, selectedCustomer.getCoinsBalance());
                MathCoins = Math.min(MathCoins, maxCoinDiscount / coinRedemptionRatio);
                coinsToRedeem = (int) Math.ceil(MathCoins);
                coinDiscountAmount = coinsToRedeem * coinRedemptionRatio;
            } else if (checkedId == R.id.rbCoinCustom) {
                String customStr = etCustomCoins.getText().toString().trim();
                if (!customStr.isEmpty()) {
                    try {
                        int customCoinsInput = Integer.parseInt(customStr);
                        int maxCoinsRedeemable = (int) Math.min(
                                Math.floor(maxCoinDiscount / coinRedemptionRatio),
                                selectedCustomer.getCoinsBalance()
                        );
                        if (customCoinsInput >= 0 && customCoinsInput <= maxCoinsRedeemable) {
                            coinsToRedeem = customCoinsInput;
                            coinDiscountAmount = coinsToRedeem * coinRedemptionRatio;
                        }
                    } catch (NumberFormatException e) {
                        coinsToRedeem = 0;
                        coinDiscountAmount = 0.0;
                    }
                }
            }

            if (coinDiscountAmount > 0.0) {
                llCoinDiscountRow.setVisibility(View.VISIBLE);
                tvCoinDiscountLabel.setText(String.format("Coins Redeemed (%d)", coinsToRedeem));
                tvSummaryCoinDiscount.setText(String.format("-₹%.2f", coinDiscountAmount));
            } else {
                llCoinDiscountRow.setVisibility(View.GONE);
            }
        } else {
            llCoinDiscountRow.setVisibility(View.GONE);
        }

        String manualStr = etManualDiscount.getText().toString().trim();
        if (!manualStr.isEmpty()) {
            try {
                manualDiscountAmount = Double.parseDouble(manualStr);
                if (manualDiscountAmount < 0) {
                    manualDiscountAmount = 0.0;
                }
            } catch (NumberFormatException e) {
                manualDiscountAmount = 0.0;
            }
        }
        if (manualDiscountAmount > 0.0) {
            llManualDiscountRow.setVisibility(View.VISIBLE);
            tvSummaryManualDiscount.setText(String.format("-₹%.2f", manualDiscountAmount));
        } else {
            llManualDiscountRow.setVisibility(View.GONE);
        }

        double finalTotal = subtotal - globalDiscountAmount - coinDiscountAmount - manualDiscountAmount;
        if (finalTotal < 0) {
            finalTotal = 0;
        }

        tvTotalAmount.setText(String.format("₹%.2f", finalTotal));

        if (selectedCustomer != null) {
            coinsEarned = (int) Math.floor(finalTotal / coinEarningRatio);
            if (coinsEarned > 0) {
                llCoinsEarnedRow.setVisibility(View.VISIBLE);
                tvSummaryCoinsEarned.setText(String.format("+%d", coinsEarned));
            } else {
                llCoinsEarnedRow.setVisibility(View.GONE);
            }
        } else {
            llCoinsEarnedRow.setVisibility(View.GONE);
        }
    }

    private void handleSendInvoice() {
        if (cartAdapter.getItemCount() == 0) {
            Toast.makeText(this, "Cart is empty", Toast.LENGTH_SHORT).show();
            return;
        }

        if (selectedCustomer != null) {
            confirmAndSendInvoice(selectedCustomer.getPhone(), selectedCustomer.getName(), selectedCustomer.getGender());
        } else if (cvNewCustomerForm.getVisibility() == View.VISIBLE) {
            String name = etNewCustomerName.getText().toString().trim();
            String phoneInput = etNewCustomerPhone.getText().toString().trim();
            String gender = actvNewCustomerGender.getText().toString().trim();

            if (TextUtils.isEmpty(phoneInput) || phoneInput.equals("+91")) {
                Toast.makeText(this, "Phone number is mandatory", Toast.LENGTH_SHORT).show();
                return;
            }

            String phone = phoneInput.replaceAll("\\s+", "");
            if (!phone.startsWith("+")) {
                phone = "+91" + phone;
            }
            if (phone.length() < 10) {
                Toast.makeText(this, "Please enter a valid phone number", Toast.LENGTH_SHORT).show();
                return;
            }

            confirmAndSendInvoice(phone, name, gender);
        } else {
            Toast.makeText(this, "Please select or search a customer", Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmAndSendInvoice(String phone, String name, String gender) {
        pendingPhoneNumber = phone;
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
            executeInvoiceCreation(phone, name, gender);
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.SEND_SMS, Manifest.permission.READ_PHONE_STATE}, 101);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 101) {
            boolean allGranted = true;
            for (int res : grantResults) {
                if (res != PackageManager.PERMISSION_GRANTED) allGranted = false;
            }
            if (pendingPhoneNumber != null) {
                if (!allGranted) {
                    Toast.makeText(this, "SMS permissions denied. Creating invoice without SMS.", Toast.LENGTH_LONG).show();
                }
                String name = selectedCustomer != null ? selectedCustomer.getName() : etNewCustomerName.getText().toString().trim();
                String gender = selectedCustomer != null ? selectedCustomer.getGender() : actvNewCustomerGender.getText().toString().trim();
                executeInvoiceCreation(pendingPhoneNumber, name, gender);
            }
        }
    }

    private void executeInvoiceCreation(String phoneNumber, String name, String gender) {
        String paymentMode = "Cash";
        int checkedId = tgPaymentMode.getCheckedButtonId();
        if (checkedId == R.id.btnCard) paymentMode = "Card";
        else if (checkedId == R.id.btnUpi) paymentMode = "UPI";

        List<InvoiceRequest.Item> items = new ArrayList<>();
        for (CartItem item : cartAdapter.getItems()) {
            if (item.getItem() instanceof Product) {
                items.add(new InvoiceRequest.Item("product", ((Product) item.getItem()).getId(), item.getQuantity()));
            } else if (item.getItem() instanceof Service) {
                items.add(new InvoiceRequest.Item("service", ((Service) item.getItem()).getId(), item.getQuantity()));
            }
        }

        int coinsRedeemed = 0;
        if (selectedCustomer != null) {
            double subtotal = cartAdapter.getTotalAmount();
            double maxCoinDiscount = 0.5 * subtotal;
            int selectId = rgCoinRedemption.getCheckedRadioButtonId();
            if (selectId == R.id.rbCoinDiv12) {
                double calculatedDiscount = (subtotal - 0.5 * subtotal) / 12.0;
                double coinsNeeded = calculatedDiscount / coinRedemptionRatio;
                double MathCoins = Math.min(coinsNeeded, selectedCustomer.getCoinsBalance());
                MathCoins = Math.min(MathCoins, maxCoinDiscount / coinRedemptionRatio);
                coinsRedeemed = (int) Math.ceil(MathCoins);
            } else if (selectId == R.id.rbCoinDiv24) {
                double calculatedDiscount = (subtotal - 0.5 * subtotal) / 24.0;
                double coinsNeeded = calculatedDiscount / coinRedemptionRatio;
                double MathCoins = Math.min(coinsNeeded, selectedCustomer.getCoinsBalance());
                MathCoins = Math.min(MathCoins, maxCoinDiscount / coinRedemptionRatio);
                coinsRedeemed = (int) Math.ceil(MathCoins);
            } else if (selectId == R.id.rbCoinCustom) {
                String customStr = etCustomCoins.getText().toString().trim();
                if (!customStr.isEmpty()) {
                    try {
                        coinsRedeemed = Integer.parseInt(customStr);
                        if (coinsRedeemed > selectedCustomer.getCoinsBalance()) {
                            coinsRedeemed = (int) selectedCustomer.getCoinsBalance();
                        }
                        if (coinsRedeemed * coinRedemptionRatio > maxCoinDiscount) {
                            coinsRedeemed = (int) Math.floor(maxCoinDiscount / coinRedemptionRatio);
                        }
                    } catch (NumberFormatException e) {
                        coinsRedeemed = 0;
                    }
                }
            }
        }

        double additionalDiscount = 0.0;
        String manualStr = etManualDiscount.getText().toString().trim();
        if (!manualStr.isEmpty()) {
            try {
                additionalDiscount = Double.parseDouble(manualStr);
            } catch (NumberFormatException e) {}
        }

        String customerId = selectedCustomer != null ? selectedCustomer.getId() : null;
        InvoiceRequest request = new InvoiceRequest(customerId, phoneNumber, paymentMode, items, coinsRedeemed, additionalDiscount, name, gender);
        AppApi api = ApiClient.getClient(this).create(AppApi.class);

        btnGenerateBill.setEnabled(false);
        api.createInvoice(request).enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(@NonNull Call<JsonObject> call, @NonNull Response<JsonObject> response) {
                btnGenerateBill.setEnabled(true);
                if (response.isSuccessful() && response.body() != null) {
                    JsonObject resBody = response.body();
                    String billId = resBody.has("bill_id") && !resBody.get("bill_id").isJsonNull()
                            ? resBody.get("bill_id").getAsString()
                            : (resBody.has("id") && !resBody.get("id").isJsonNull() ? String.valueOf(resBody.get("id").getAsLong()) : "");
                    double total = resBody.has("total") && !resBody.get("total").isJsonNull()
                            ? resBody.get("total").getAsDouble()
                            : 0.0;

                    sendSms(phoneNumber, billId, total);

                    Toast.makeText(BillingActivity.this, "Invoice created successfully!", Toast.LENGTH_SHORT).show();
                    cartAdapter.getItems().clear();
                    cartAdapter.notifyDataSetChanged();

                    clearSelectedCustomer();
                    etManualDiscount.setText("");

                } else {
                    String errorMsg = "Failed to create invoice";
                    try {
                        if (response.errorBody() != null) {
                            errorMsg = response.errorBody().string();
                        }
                    } catch (Exception e) {}
                    Toast.makeText(BillingActivity.this, errorMsg, Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<JsonObject> call, @NonNull Throwable t) {
                btnGenerateBill.setEnabled(true);
                Toast.makeText(BillingActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void sendSms(String phoneNumber, String billId, double totalAmount) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
            try {
                SmsManager smsManager = SmsManager.getDefault();
                String baseUrl = ApiClient.BASE_URL;
                if (!baseUrl.endsWith("/")) {
                    baseUrl += "/";
                }
                String message = "Thank you for your visit! Your bill amount is ₹" + String.format("%.2f", totalAmount) +
                        ". View and download your bill here: " + baseUrl + billId;

                ArrayList<String> parts = smsManager.divideMessage(message);
                smsManager.sendMultipartTextMessage(phoneNumber, null, parts, null, null);
            } catch (Exception e) {
                e.printStackTrace();
                Toast.makeText(this, "Failed to send SMS.", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
