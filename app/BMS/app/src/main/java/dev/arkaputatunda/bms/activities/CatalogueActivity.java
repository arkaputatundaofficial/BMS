package dev.arkaputatunda.bms.activities;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import dev.arkaputatunda.bms.ApiClient;
import dev.arkaputatunda.bms.AppApi;
import dev.arkaputatunda.bms.ItemBottomSheet;
import dev.arkaputatunda.bms.R;
import dev.arkaputatunda.bms.SessionManager;
import dev.arkaputatunda.bms.adapters.CataloguePagerAdapter;
import dev.arkaputatunda.bms.fragments.ProductsFragment;
import dev.arkaputatunda.bms.fragments.ServicesFragment;
import dev.arkaputatunda.bms.models.LinkedProduct;
import dev.arkaputatunda.bms.models.PaginatedResult;
import dev.arkaputatunda.bms.models.Product;
import dev.arkaputatunda.bms.models.Service;
import dev.arkaputatunda.bms.models.MessageResponse;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import android.app.AlertDialog;

import com.google.android.material.color.DynamicColors;
import com.google.android.material.appbar.MaterialToolbar;
import android.net.Uri;
import android.database.Cursor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;

import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import android.widget.LinearLayout;
import android.widget.TextView;

public class CatalogueActivity extends AppCompatActivity implements ItemBottomSheet.OnItemFormListener {

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private ProgressBar progressBar;
    private ViewPager2 viewPager;
    private CataloguePagerAdapter pagerAdapter;

    private final List<Product> products = new ArrayList<>();
    private final List<Service> services = new ArrayList<>();
    
    private androidx.activity.result.ActivityResultLauncher<String> filePickerLauncher;
    private int selectedImportMode = 0; // 0: Overwrite, 1: Append, 2: Smart
    private final java.util.Map<Long, Long> oldToNewIdMap = new java.util.HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        DynamicColors.applyToActivityIfAvailable(this);
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_catalogue);

        View main = findViewById(R.id.main);
        ViewCompat.setOnApplyWindowInsetsListener(main, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.inflateMenu(R.menu.menu_catalogue);
        
        SessionManager sessionManager = new SessionManager(this);
        android.view.MenuItem importItem = toolbar.getMenu().findItem(R.id.action_import);
        if (importItem != null) {
            importItem.setVisible(sessionManager.isAdmin());
        }

        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_refresh) {
                reloadData();
                return true;
            } else if (item.getItemId() == R.id.action_import) {
                showImportModeDialog();
                return true;
            }
            return false;
        });

        progressBar = findViewById(R.id.progressBar);
        viewPager = findViewById(R.id.viewPager);
        TabLayout tabLayout = findViewById(R.id.tabLayout);

        pagerAdapter = new CataloguePagerAdapter(this);
        viewPager.setAdapter(pagerAdapter);

        new TabLayoutMediator(tabLayout, viewPager, (tab, position) -> {
            switch(position){
                case 0:
                    tab.setText(R.string.tab_products);
                    break;
                case 1:
                    tab.setText(R.string.tab_services);
                    break;
            }
        }).attach();

        View fabAdd = findViewById(R.id.fabAdd);
        if (!sessionManager.isAdmin()) {
            fabAdd.setVisibility(View.GONE);
        }
        
        filePickerLauncher = registerForActivityResult(
                new androidx.activity.result.contract.ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) {
                        processImportUri(uri);
                    }
                }
        );

        fabAdd.setOnClickListener(v -> {
            if (viewPager.getCurrentItem() == 0) {
                ItemBottomSheet.newInstanceForProduct(ItemBottomSheet.MODE_ADD, null)
                        .show(getSupportFragmentManager(), "add_product");
            } else {
                ItemBottomSheet.newInstanceForService(ItemBottomSheet.MODE_ADD, null)
                        .show(getSupportFragmentManager(), "add_service");
            }
        });
    }

    public void reloadData() {
        refreshVisibleFragments();
    }

    @Override
    public void onProductSaved(Product product, boolean isEdit, ItemBottomSheet bottomSheet) {
        progressBar.setVisibility(View.VISIBLE);
        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        if (product.getExpiryDate() == null || product.getExpiryDate().trim().isEmpty() || "null".equalsIgnoreCase(product.getExpiryDate().trim())) {
            product.setExpiryDate(null);
        }
        Call<Product> call = isEdit ? api.updateProduct(product.getId(), product) : api.createProduct(product);
        
        call.enqueue(new Callback<Product>() {
            @Override
            public void onResponse(Call<Product> call, Response<Product> response) {
                progressBar.setVisibility(View.GONE);
                if (response.isSuccessful()) {
                    if (bottomSheet != null) bottomSheet.dismiss();
                    reloadData();
                } else {
                    if (bottomSheet != null) bottomSheet.setSubmitEnabled(true);
                    showDialog(CatalogueActivity.this, "Failed to save product", extractErrorMessage(response));
                }
            }

            @Override
            public void onFailure(Call<Product> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                if (bottomSheet != null) bottomSheet.setSubmitEnabled(true);
                showDialog(CatalogueActivity.this, "Network error", t.getMessage());
            }
        });
    }

    @Override
    public void onServiceSaved(Service service, boolean isEdit, ItemBottomSheet bottomSheet) {
        progressBar.setVisibility(View.VISIBLE);
        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        Call<Service> call = isEdit ? api.updateService(service.getId(), service) : api.createService(service);
        
        call.enqueue(new Callback<Service>() {
            @Override
            public void onResponse(Call<Service> call, Response<Service> response) {
                progressBar.setVisibility(View.GONE);
                if (response.isSuccessful()) {
                    if (bottomSheet != null) bottomSheet.dismiss();
                    reloadData();
                } else {
                    if (bottomSheet != null) bottomSheet.setSubmitEnabled(true);
                    showDialog(CatalogueActivity.this, "Failed to save service", extractErrorMessage(response));
                }
            }

            @Override
            public void onFailure(Call<Service> call, Throwable t) {
                progressBar.setVisibility(View.GONE);
                if (bottomSheet != null) bottomSheet.setSubmitEnabled(true);
                showDialog(CatalogueActivity.this, "Network error", t.getMessage());
            }
        });
    }

    @Override
    public void onProductDeleted(Product product) {
        deleteProduct(product);
    }

    @Override
    public void onServiceDeleted(Service service) {
        deleteService(service);
    }

    public void deleteProduct(Product product) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Product")
                .setMessage("Are you sure you want to delete this product?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    progressBar.setVisibility(View.VISIBLE);
                    AppApi api = ApiClient.getClient(this).create(AppApi.class);
                    api.deleteProduct(product.getId()).enqueue(new Callback<MessageResponse>() {
                        @Override
                        public void onResponse(Call<MessageResponse> call, Response<MessageResponse> response) {
                            progressBar.setVisibility(View.GONE);
                            if (response.isSuccessful()) {
                                reloadData();
                            } else {
                                showDialog(CatalogueActivity.this, "Failed to delete", extractErrorMessage(response));
                            }
                        }

                        @Override
                        public void onFailure(Call<MessageResponse> call, Throwable t) {
                            progressBar.setVisibility(View.GONE);
                            showDialog(CatalogueActivity.this, "Network error", t.getMessage());
                        }
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    public void deleteService(Service service) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Service")
                .setMessage("Are you sure you want to delete this service?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    progressBar.setVisibility(View.VISIBLE);
                    AppApi api = ApiClient.getClient(this).create(AppApi.class);
                    api.deleteService(service.getId()).enqueue(new Callback<MessageResponse>() {
                        @Override
                        public void onResponse(Call<MessageResponse> call, Response<MessageResponse> response) {
                            progressBar.setVisibility(View.GONE);
                            if (response.isSuccessful()) {
                                reloadData();
                            } else {
                                showDialog(CatalogueActivity.this, "Failed to delete", extractErrorMessage(response));
                            }
                        }

                        @Override
                        public void onFailure(Call<MessageResponse> call, Throwable t) {
                            progressBar.setVisibility(View.GONE);
                            showDialog(CatalogueActivity.this, "Network error", t.getMessage());
                        }
                    });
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

    private void refreshVisibleFragments() {
        ProductsFragment productsFragment = findFragmentAt(0);
        if (productsFragment != null) {
            productsFragment.reloadCurrentPage();
        }

        ServicesFragment servicesFragment = findFragmentAt(1);
        if (servicesFragment != null) {
            servicesFragment.reloadCurrentPage();
        }
    }

    private <T> T findFragmentAt(int position) {
        String tag = "f" + pagerAdapter.getItemId(position);
        return (T) getSupportFragmentManager().findFragmentByTag(tag);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }

    @Override
    public void onPointerCaptureChanged(boolean hasCapture) {
        super.onPointerCaptureChanged(hasCapture);
    }

    private String extractErrorMessage(Response<?> response) {
        String errorMsg = response.message();
        try {
            if (response.errorBody() != null) {
                String errStr = response.errorBody().string();
                org.json.JSONObject errJson = new org.json.JSONObject(errStr);
                if (errJson.has("error")) {
                    errorMsg = errJson.getString("error");
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return errorMsg;
    }

    private void showImportModeDialog() {
        int currentTab = viewPager.getCurrentItem();
        String tabName = (currentTab == 0) ? "Products" : "Services";
        String[] modes = {
                "Overwrite (Delete all existing " + tabName.toLowerCase() + " and import)",
                "Append (Add new elements to existing list)",
                "Smart Import (Skip duplicates by SKU/Barcode or Name)"
        };

        selectedImportMode = 0;
        new AlertDialog.Builder(this)
                .setTitle("Bulk Import " + tabName)
                .setSingleChoiceItems(modes, 0, (dialog, which) -> {
                    selectedImportMode = which;
                })
                .setPositiveButton("Proceed", (dialog, which) -> {
                    if (selectedImportMode == 0) {
                        new AlertDialog.Builder(CatalogueActivity.this)
                                .setTitle("Warning: Destructive Operation")
                                .setMessage("This will permanently delete all existing " + tabName.toLowerCase() + " in your database. Are you sure you want to continue?")
                                .setPositiveButton("Yes, Overwrite", (confirmDialog, confirmWhich) -> startFilePicker())
                                .setNegativeButton("Cancel", null)
                                .show();
                    } else {
                        startFilePicker();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void startFilePicker() {
        try {
            filePickerLauncher.launch("*/*");
        } catch (Exception e) {
            showDialog(this, "Failed to open file picker", e.getMessage());
        }
    }

    private void processImportUri(Uri uri) {
        File file = getFileFromUri(uri);
        if (file == null) {
            Toast.makeText(this, "Failed to read selected file", Toast.LENGTH_SHORT).show();
            return;
        }

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 40, 50, 40);

        ProgressBar progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setIndeterminate(true);
        layout.addView(progressBar);

        TextView progressText = new TextView(this);
        progressText.setText("Parsing spreadsheet...");
        progressText.setPadding(0, 20, 0, 0);
        layout.addView(progressText);

        AlertDialog progressDialog = new AlertDialog.Builder(this)
                .setTitle("Bulk Import")
                .setView(layout)
                .setCancelable(false)
                .create();
        progressDialog.show();

        RequestBody requestFile = RequestBody.create(file, okhttp3.MediaType.parse("multipart/form-data"));
        MultipartBody.Part body = MultipartBody.Part.createFormData("file", file.getName(), requestFile);

        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.parseFile(body).enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (response.isSuccessful() && response.body() != null) {
                    JsonArray items = response.body().getAsJsonArray("items");
                    JsonArray links = response.body().has("links") ? response.body().getAsJsonArray("links") : new JsonArray();
                    JsonArray categories = response.body().has("categories") ? response.body().getAsJsonArray("categories") : new JsonArray();
                    
                    // Column Verification
                    if (items.size() > 0) {
                        JsonObject firstItem = items.get(0).getAsJsonObject();
                        boolean hasSku = firstItem.has("sku");
                        boolean hasStock = firstItem.has("stock_count") || firstItem.has("stock");
                        boolean hasBarcode = firstItem.has("barcode");
                        boolean hasName = firstItem.has("name");
                        boolean hasPrice = firstItem.has("price");
                        int currentTab = viewPager.getCurrentItem();
                        
                        if (currentTab == 0) { // Products
                            if (!hasName || !hasPrice || (!hasSku && !hasBarcode && !hasStock)) {
                                progressDialog.dismiss();
                                showDialog(CatalogueActivity.this, "Validation Error", 
                                        "The imported spreadsheet does not contain required product columns (name, price, and sku/barcode/stock_count). " +
                                        "Please verify you are importing the correct sheet.");
                                return;
                            }
                        } else { // Services
                            if (!hasName || !hasPrice || hasSku || hasStock) {
                                progressDialog.dismiss();
                                showDialog(CatalogueActivity.this, "Validation Error", 
                                        "The imported spreadsheet does not match the Services table columns. " +
                                        "It should not contain product-specific columns like sku or stock_count.");
                                return;
                            }
                        }
                    }
                    
                    runImportProcess(items, links, categories, progressDialog, progressBar, progressText);
                } else {
                    progressDialog.dismiss();
                    String err = "Unknown error";
                    try {
                        if (response.errorBody() != null) {
                            err = response.errorBody().string();
                        }
                    } catch (Exception e) {}
                    showDialog(CatalogueActivity.this, "Import Failed", "Failed to parse file: " + err);
                }
            }

            @Override
            public void onFailure(Call<JsonObject> call, Throwable t) {
                progressDialog.dismiss();
                showDialog(CatalogueActivity.this, "Import Failed", "Network error during parse: " + t.getMessage());
            }
        });
    }

    private File getFileFromUri(Uri uri) {
        try {
            String fileName = "import_temp";
            Cursor cursor = getContentResolver().query(uri, null, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (nameIndex != -1) {
                    fileName = cursor.getString(nameIndex);
                }
                cursor.close();
            }
            File tempFile = new File(getCacheDir(), fileName);
            InputStream is = getContentResolver().openInputStream(uri);
            FileOutputStream fos = new FileOutputStream(tempFile);
            byte[] buf = new byte[4096];
            int len;
            while ((len = is.read(buf)) > 0) {
                fos.write(buf, 0, len);
            }
            fos.close();
            is.close();
            return tempFile;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    private void runImportProcess(JsonArray items, JsonArray links, JsonArray categories, AlertDialog progressDialog, ProgressBar progressBar, TextView progressText) {
        int currentTab = viewPager.getCurrentItem();
        AppApi api = ApiClient.getClient(this).create(AppApi.class);

        if (selectedImportMode == 0) { // Overwrite
            progressText.setText("Clearing existing database...");
            Call<MessageResponse> clearCall = (currentTab == 0) ? api.deleteAllProducts() : api.deleteAllServices();
            clearCall.enqueue(new Callback<MessageResponse>() {
                @Override
                public void onResponse(Call<MessageResponse> call, Response<MessageResponse> response) {
                    if (response.isSuccessful()) {
                        startSequentialUpload(items, links, categories, progressDialog, progressBar, progressText);
                    } else {
                        progressDialog.dismiss();
                        showDialog(CatalogueActivity.this, "Import Failed", "Failed to clear existing items: " + response.message());
                    }
                }
                @Override
                public void onFailure(Call<MessageResponse> call, Throwable t) {
                    progressDialog.dismiss();
                    showDialog(CatalogueActivity.this, "Import Failed", "Network error while clearing database: " + t.getMessage());
                }
            });
        } else if (selectedImportMode == 2) { // Smart Import
            progressText.setText("Checking for duplicates...");
            if (currentTab == 0) {
                api.getAllProducts(true).enqueue(new Callback<PaginatedResult<Product>>() {
                    @Override
                    public void onResponse(Call<PaginatedResult<Product>> call, Response<PaginatedResult<Product>> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            List<Product> existing = response.body().getData();
                            java.util.Set<String> skus = new java.util.HashSet<>();
                            java.util.Set<String> barcodes = new java.util.HashSet<>();
                            for (Product p : existing) {
                                if (p.getSku() != null) skus.add(p.getSku().toUpperCase());
                                if (p.getBarcode() != null) barcodes.add(p.getBarcode());
                            }
                            JsonArray filtered = new JsonArray();
                            for (int i = 0; i < items.size(); i++) {
                                JsonObject obj = items.get(i).getAsJsonObject();
                                String sku = obj.has("sku") ? obj.get("sku").getAsString().trim().toUpperCase() : "";
                                String barcode = obj.has("barcode") ? obj.get("barcode").getAsString().trim() : "";
                                if (!sku.isEmpty() && skus.contains(sku)) continue;
                                if (!barcode.isEmpty() && barcodes.contains(barcode)) continue;
                                filtered.add(obj);
                            }
                            startSequentialUpload(filtered, links, categories, progressDialog, progressBar, progressText);
                        } else {
                            progressDialog.dismiss();
                            showDialog(CatalogueActivity.this, "Import Failed", "Failed to fetch existing products: " + response.message());
                        }
                    }
                    @Override
                    public void onFailure(Call<PaginatedResult<Product>> call, Throwable t) {
                        progressDialog.dismiss();
                        showDialog(CatalogueActivity.this, "Import Failed", "Network error: " + t.getMessage());
                    }
                });
            } else {
                api.getAllServices(true).enqueue(new Callback<PaginatedResult<Service>>() {
                    @Override
                    public void onResponse(Call<PaginatedResult<Service>> call, Response<PaginatedResult<Service>> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            List<Service> existing = response.body().getData();
                            java.util.Set<String> names = new java.util.HashSet<>();
                            for (Service s : existing) {
                                if (s.getName() != null) names.add(s.getName().toLowerCase().trim());
                            }
                            JsonArray filtered = new JsonArray();
                            for (int i = 0; i < items.size(); i++) {
                                JsonObject obj = items.get(i).getAsJsonObject();
                                String name = obj.has("name") ? obj.get("name").getAsString().toLowerCase().trim() : "";
                                if (!name.isEmpty() && names.contains(name)) continue;
                                filtered.add(obj);
                            }
                            startSequentialUpload(filtered, links, categories, progressDialog, progressBar, progressText);
                        } else {
                            progressDialog.dismiss();
                            showDialog(CatalogueActivity.this, "Import Failed", "Failed to fetch existing services: " + response.message());
                        }
                    }
                    @Override
                    public void onFailure(Call<PaginatedResult<Service>> call, Throwable t) {
                        progressDialog.dismiss();
                        showDialog(CatalogueActivity.this, "Import Failed", "Network error: " + t.getMessage());
                    }
                });
            }
        } else { // Append Mode
            startSequentialUpload(items, links, categories, progressDialog, progressBar, progressText);
        }
    }

    private void startSequentialUpload(JsonArray items, JsonArray links, JsonArray categories, AlertDialog progressDialog, ProgressBar progressBar, TextView progressText) {
        if (items.size() == 0) {
            progressDialog.dismiss();
            Toast.makeText(this, "No new items to import.", Toast.LENGTH_SHORT).show();
            reloadData();
            return;
        }

        oldToNewIdMap.clear();

        runOnUiThread(() -> {
            progressBar.setIndeterminate(false);
            progressBar.setMax(items.size());
            progressBar.setProgress(0);
        });

        uploadNextItem(items, links, categories, 0, 0, progressDialog, progressBar, progressText);
    }

    private void uploadNextItem(JsonArray items, JsonArray links, JsonArray categories, int index, int successCount, AlertDialog progressDialog, ProgressBar progressBar, TextView progressText) {
        if (index >= items.size()) {
            runOnUiThread(() -> {
                if (categories != null && categories.size() > 0) {
                    importCategoryLinks(categories, successCount, progressDialog, progressText);
                } else {
                    progressDialog.dismiss();
                    showDialog(CatalogueActivity.this, "Import Complete", 
                            "Successfully imported " + successCount + " of " + items.size() + " items.");
                    reloadData();
                }
            });
            return;
        }

        int currentTab = viewPager.getCurrentItem();
        final int nextIdx = index + 1;
        runOnUiThread(() -> {
            progressBar.setProgress(index);
            progressText.setText("Importing: " + nextIdx + " of " + items.size() + "...");
        });

        JsonObject obj = items.get(index).getAsJsonObject();
        AppApi api = ApiClient.getClient(this).create(AppApi.class);

        if (currentTab == 0) { // Product
            Product product = new Product();
            String name = obj.has("name") ? obj.get("name").getAsString() : "";
            Float price = 0.0f;
            try {
                price = obj.has("price") ? obj.get("price").getAsFloat() : 0.0f;
            } catch (Exception e) {}
            String sku = obj.has("sku") ? obj.get("sku").getAsString() : "";
            int stock = 0;
            try {
                stock = obj.has("stock_count") ? obj.get("stock_count").getAsInt() : 0;
                if (obj.has("stock") && stock == 0) {
                    stock = obj.get("stock").getAsInt();
                }
            } catch (Exception e) {}
            String barcode = obj.has("barcode") ? obj.get("barcode").getAsString() : "";

            product.setName(name);
            product.setPrice(price);
            product.setSku(sku.toUpperCase());
            product.setStockCount(stock);
            if (!barcode.isEmpty()) {
                product.setBarcode(barcode);
            }
            
            boolean forSale = true;
            if (obj.has("for_sale")) {
                try { forSale = obj.get("for_sale").getAsBoolean(); } catch (Exception e) {}
            } else if (obj.has("active")) {
                try { forSale = obj.get("active").getAsBoolean(); } catch (Exception e) {}
            }
            product.setForSale(forSale);

            // Expiry Date Import Restoration
            String expiryDate = "";
            if (obj.has("expiry_at")) {
                expiryDate = obj.get("expiry_at").getAsString();
            }
            if (!expiryDate.isEmpty()) {
                product.setExpiryDate(expiryDate);
            }

            // Category Import Restoration
            String category = "";
            if (obj.has("category")) {
                category = obj.get("category").getAsString().trim();
            }
            if (!category.isEmpty()) {
                product.setCategory(category);
            }

            api.createProduct(product).enqueue(new Callback<Product>() {
                @Override
                public void onResponse(Call<Product> call, Response<Product> response) {
                    int succ = successCount + (response.isSuccessful() ? 1 : 0);
                    if (response.isSuccessful() && response.body() != null) {
                        long oldId = obj.has("id") ? obj.get("id").getAsLong() : -1;
                        long newId = response.body().getId();
                        if (oldId != -1) {
                            oldToNewIdMap.put(oldId, newId);
                        }
                    }
                    if (!response.isSuccessful()) {
                        android.util.Log.e("BulkImport", "Failed to import product at index " + index + ": " + response.message());
                    }
                    uploadNextItem(items, links, categories, nextIdx, succ, progressDialog, progressBar, progressText);
                }

                @Override
                public void onFailure(Call<Product> call, Throwable t) {
                    android.util.Log.e("BulkImport", "Network failure at index " + index, t);
                    uploadNextItem(items, links, categories, nextIdx, successCount, progressDialog, progressBar, progressText);
                }
            });

        } else { // Service
            Service service = new Service();
            String name = obj.has("name") ? obj.get("name").getAsString() : "";
            Float price = 0.0f;
            try {
                price = obj.has("price") ? obj.get("price").getAsFloat() : 0.0f;
            } catch (Exception e) {}
            boolean active = true;
            if (obj.has("is_active")) {
                try { active = obj.get("is_active").getAsBoolean(); } catch (Exception e) {}
            } else if (obj.has("active")) {
                try { active = obj.get("active").getAsBoolean(); } catch (Exception e) {}
            }

            service.setName(name);
            service.setPrice(price);
            service.setActive(active);

            // Extract service products linkings
            long oldServiceId = obj.has("id") ? obj.get("id").getAsLong() : -1;
            if (oldServiceId != -1 && links != null && links.size() > 0) {
                java.util.List<LinkedProduct> serviceLinks = new ArrayList<>();
                for (int i = 0; i < links.size(); i++) {
                    JsonObject linkObj = links.get(i).getAsJsonObject();
                    long linkServId = linkObj.has("service_id") ? linkObj.get("service_id").getAsLong() : -1;
                    if (linkServId == oldServiceId) {
                        long prodId = linkObj.has("product_id") ? linkObj.get("product_id").getAsLong() : -1;
                        int qty = linkObj.has("quantity") ? linkObj.get("quantity").getAsInt() : 1;
                        if (prodId != -1) {
                            serviceLinks.add(new LinkedProduct(prodId, qty, null));
                        }
                    }
                }
                if (!serviceLinks.isEmpty()) {
                    service.setLinkedProducts(serviceLinks);
                }
            }

            api.createService(service).enqueue(new Callback<Service>() {
                @Override
                public void onResponse(Call<Service> call, Response<Service> response) {
                    int succ = successCount + (response.isSuccessful() ? 1 : 0);
                    if (!response.isSuccessful()) {
                        android.util.Log.e("BulkImport", "Failed to import service at index " + index + ": " + response.message());
                    }
                    uploadNextItem(items, links, categories, nextIdx, succ, progressDialog, progressBar, progressText);
                }

                @Override
                public void onFailure(Call<Service> call, Throwable t) {
                    android.util.Log.e("BulkImport", "Network failure at index " + index, t);
                    uploadNextItem(items, links, categories, nextIdx, successCount, progressDialog, progressBar, progressText);
                }
            });
        }
    }

    private void importCategoryLinks(JsonArray categories, int successCount, AlertDialog progressDialog, TextView progressText) {
        progressText.setText("Importing categories...");
        
        JsonArray mappedCategories = new JsonArray();
        for (int i = 0; i < categories.size(); i++) {
            JsonObject catObj = categories.get(i).getAsJsonObject();
            String name = catObj.has("name") ? catObj.get("name").getAsString() : "";
            if (name.isEmpty()) continue;

            String idsStr = catObj.has("product_ids") ? catObj.get("product_ids").getAsString() : "[]";
            List<Long> oldIds = parseProductIds(idsStr);
            JsonArray newIdsJson = new JsonArray();
            for (Long oldId : oldIds) {
                if (oldToNewIdMap.containsKey(oldId)) {
                    newIdsJson.add(oldToNewIdMap.get(oldId));
                }
            }
            
            JsonObject mappedCat = new JsonObject();
            mappedCat.addProperty("name", name);
            mappedCat.add("product_ids", newIdsJson);
            mappedCategories.add(mappedCat);
        }

        if (mappedCategories.size() > 0) {
            AppApi api = ApiClient.getClient(this).create(AppApi.class);
            api.importCategories(mappedCategories).enqueue(new Callback<MessageResponse>() {
                @Override
                public void onResponse(Call<MessageResponse> call, Response<MessageResponse> response) {
                    progressDialog.dismiss();
                    showDialog(CatalogueActivity.this, "Import Complete", 
                            "Successfully imported " + successCount + " products with categories.");
                    reloadData();
                }

                @Override
                public void onFailure(Call<MessageResponse> call, Throwable t) {
                    progressDialog.dismiss();
                    showDialog(CatalogueActivity.this, "Import Complete", 
                            "Successfully imported " + successCount + " products, but category import failed: " + t.getMessage());
                    reloadData();
                }
            });
        } else {
            progressDialog.dismiss();
            showDialog(CatalogueActivity.this, "Import Complete", 
                    "Successfully imported " + successCount + " products.");
            reloadData();
        }
    }

    private List<Long> parseProductIds(String idsStr) {
        List<Long> list = new ArrayList<>();
        if (idsStr == null || idsStr.isEmpty()) return list;
        String clean = idsStr.replace("[", "").replace("]", "").trim();
        if (clean.isEmpty()) return list;
        String[] tokens = clean.split(",");
        for (String t : tokens) {
            try {
                list.add(Long.parseLong(t.trim()));
            } catch (Exception e) {}
        }
        return list;
    }
}
