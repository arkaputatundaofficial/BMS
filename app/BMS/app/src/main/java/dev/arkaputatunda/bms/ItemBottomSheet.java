package dev.arkaputatunda.bms;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import android.widget.Toast;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputLayout;
import com.google.gson.JsonObject;

import dev.arkaputatunda.bms.activities.CatalogueActivity;
import dev.arkaputatunda.bms.models.Product;
import dev.arkaputatunda.bms.models.Service;
import dev.arkaputatunda.bms.models.LinkedProduct;
import dev.arkaputatunda.bms.models.PaginatedResult;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import androidx.appcompat.app.AlertDialog;

import java.util.ArrayList;
import java.util.List;
import okhttp3.OkHttpClient;
import android.graphics.Color;

public class ItemBottomSheet extends BottomSheetDialogFragment {

    public interface OnItemFormListener {
        void onProductSaved(Product product, boolean isEdit, ItemBottomSheet bottomSheet);
        void onServiceSaved(Service service, boolean isEdit, ItemBottomSheet bottomSheet);
        void onProductDeleted(Product product);
        void onServiceDeleted(Service service);
    }

    public static final int TYPE_PRODUCT = 1;
    public static final int TYPE_SERVICE = 2;

    public static final int MODE_VIEW = 1;
    public static final int MODE_EDIT = 2;
    public static final int MODE_ADD = 3;

    private static final String ARG_TYPE = "type";
    private static final String ARG_MODE = "mode";
    private static final String ARG_PRODUCT = "product";
    private static final String ARG_SERVICE = "service";

    private int type;
    private int mode;
    private Product existingProduct;
    private Service existingService;
    private OnItemFormListener listener;
    private boolean isAdmin;

    // View Container Elements
    private LinearLayout llViewContainer;
    private TextView tvDetailTitleView;
    private ImageButton btnEditMode, btnDelete;
    private TextView tvDetailIdView;
    private TextView tvDetailPriceView;
    private TextView tvMetaLabelView;
    private TextView tvDetailMetaView;
    private LinearLayout llSkuViewContainer;
    private TextView tvDetailSku;
    private LinearLayout llBarcodeViewContainer;
    private TextView tvDetailBarcode;
    private LinearLayout llForSaleViewContainer;
    private TextView tvDetailForSale;
    private LinearLayout llExpiryDateViewContainer;
    private TextView tvDetailExpiryDate;
    private LinearLayout llCategoryViewContainer;
    private TextView tvDetailCategoryView;
    private LinearLayout llExpiredBanner;
    private TextView tvExpiredBannerText;
    
    private LinearLayout llLinkedProductsViewContainer;
    private LinearLayout llLinkedProductsViewList;

    // Form Container Elements
    private LinearLayout llFormContainer;
    private TextView tvFormTitle;
    private EditText etName;
    private EditText etPrice;
    private EditText etStockCount;
    private View llStockCountContainer;
    private LinearLayout llSkuFormContainer;
    private TextInputLayout tilSku;
    private EditText etSku;
    private ImageButton btnGenerateSku;
    private LinearLayout llBarcodeFormContainer;
    private TextInputLayout tilBarcode;
    private EditText etBarcode;
    private ImageButton btnScanBarcode;
    private TextInputLayout tilExpiryDate;
    private EditText etExpiryDate;
    private TextInputLayout tilCategory;
    private android.widget.AutoCompleteTextView actvCategory;
    private MaterialSwitch swActive;
    private String selectedExpiryDateDb;
    private Button btnSubmit;
    private Button btnMinus;
    private Button btnPlus;
    
    private LinearLayout llLinkedProductsFormContainer;
    private LinearLayout llLinkedProductsFormList;
    private Button btnAddLinkedProduct;

    private List<LinkedProduct> currentLinkedProducts = new ArrayList<>();

    private final OkHttpClient httpClient = new OkHttpClient();

    public static ItemBottomSheet newInstanceForProduct(int mode, @Nullable Product product) {
        ItemBottomSheet fragment = new ItemBottomSheet();
        Bundle args = new Bundle();
        args.putInt(ARG_TYPE, TYPE_PRODUCT);
        args.putInt(ARG_MODE, mode);
        if (product != null) {
            args.putSerializable(ARG_PRODUCT, product);
        }
        fragment.setArguments(args);
        return fragment;
    }

    public static ItemBottomSheet newInstanceForService(int mode, @Nullable Service service) {
        ItemBottomSheet fragment = new ItemBottomSheet();
        Bundle args = new Bundle();
        args.putInt(ARG_TYPE, TYPE_SERVICE);
        args.putInt(ARG_MODE, mode);
        if (service != null) {
            args.putSerializable(ARG_SERVICE, service);
        }
        fragment.setArguments(args);
        return fragment;
    }

    public void setOnItemFormListener(OnItemFormListener listener) {
        this.listener = listener;
    }

    @Override
    public void onAttach(@NonNull android.content.Context context) {
        super.onAttach(context);
        if (context instanceof OnItemFormListener) {
            listener = (OnItemFormListener) context;
        } else if (getParentFragment() instanceof OnItemFormListener) {
            listener = (OnItemFormListener) getParentFragment();
        } else if (getActivity() instanceof OnItemFormListener) {
            listener = (OnItemFormListener) getActivity();
        }
    }

    @Override
    public void onDetach() {
        super.onDetach();
        listener = null;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SessionManager sessionManager = new SessionManager(requireContext());
        isAdmin = sessionManager.isAdmin();
        if (getArguments() != null) {
            type = getArguments().getInt(ARG_TYPE);
            mode = getArguments().getInt(ARG_MODE);
            existingProduct = (Product) getArguments().getSerializable(ARG_PRODUCT);
            existingService = (Service) getArguments().getSerializable(ARG_SERVICE);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.bottom_sheet_item, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Find View Container Elements
        llViewContainer = view.findViewById(R.id.llViewContainer);
        tvDetailTitleView = view.findViewById(R.id.tvDetailTitle);
        btnEditMode = view.findViewById(R.id.btnEditMode);
        btnDelete = view.findViewById(R.id.btnDelete);
        tvDetailIdView = view.findViewById(R.id.tvDetailId);
        tvDetailPriceView = view.findViewById(R.id.tvDetailPrice);
        tvMetaLabelView = view.findViewById(R.id.tvMetaLabel);
        tvDetailMetaView = view.findViewById(R.id.tvDetailMeta);
        llSkuViewContainer = view.findViewById(R.id.llSkuViewContainer);
        tvDetailSku = view.findViewById(R.id.tvDetailSku);
        llBarcodeViewContainer = view.findViewById(R.id.llBarcodeViewContainer);
        tvDetailBarcode = view.findViewById(R.id.tvDetailBarcode);
        llForSaleViewContainer = view.findViewById(R.id.llForSaleViewContainer);
        tvDetailForSale = view.findViewById(R.id.tvDetailForSale);
        llExpiryDateViewContainer = view.findViewById(R.id.llExpiryDateViewContainer);
        tvDetailExpiryDate = view.findViewById(R.id.tvDetailExpiryDate);
        llCategoryViewContainer = view.findViewById(R.id.llCategoryViewContainer);
        tvDetailCategoryView = view.findViewById(R.id.tvDetailCategory);
        llExpiredBanner = view.findViewById(R.id.llExpiredBanner);
        tvExpiredBannerText = view.findViewById(R.id.tvExpiredBannerText);
        llLinkedProductsViewContainer = view.findViewById(R.id.llLinkedProductsViewContainer);
        llLinkedProductsViewList = view.findViewById(R.id.llLinkedProductsViewList);

        // Find Form Container Elements
        llFormContainer = view.findViewById(R.id.llFormContainer);
        tvFormTitle = view.findViewById(R.id.tvFormTitle);
        etName = view.findViewById(R.id.etName);
        etPrice = view.findViewById(R.id.etPrice);
        etStockCount = view.findViewById(R.id.etStockCount);
        llStockCountContainer = view.findViewById(R.id.llStockCountContainer);
        llSkuFormContainer = view.findViewById(R.id.llSkuFormContainer);
        tilSku = view.findViewById(R.id.tilSku);
        etSku = view.findViewById(R.id.etSku);
        btnGenerateSku = view.findViewById(R.id.btnGenerateSku);
        llBarcodeFormContainer = view.findViewById(R.id.llBarcodeFormContainer);
        tilBarcode = view.findViewById(R.id.tilBarcode);
        etBarcode = view.findViewById(R.id.etBarcode);
        btnScanBarcode = view.findViewById(R.id.btnScanBarcode);
        tilExpiryDate = view.findViewById(R.id.tilExpiryDate);
        etExpiryDate = view.findViewById(R.id.etExpiryDate);
        tilCategory = view.findViewById(R.id.tilCategory);
        actvCategory = view.findViewById(R.id.actvCategory);
        swActive = view.findViewById(R.id.swActive);

        View.OnClickListener dateClickListener = v -> showMonthYearPickerDialog();
        if (etExpiryDate != null) etExpiryDate.setOnClickListener(dateClickListener);
        if (tilExpiryDate != null) tilExpiryDate.setOnClickListener(dateClickListener);
        btnSubmit = view.findViewById(R.id.btnSubmit);
        btnMinus = view.findViewById(R.id.btnMinus);
        btnPlus = view.findViewById(R.id.btnPlus);
        
        llLinkedProductsFormContainer = view.findViewById(R.id.llLinkedProductsFormContainer);
        llLinkedProductsFormList = view.findViewById(R.id.llLinkedProductsFormList);
        btnAddLinkedProduct = view.findViewById(R.id.btnAddLinkedProduct);

        btnEditMode.setOnClickListener(v -> switchToEditMode());
        btnDelete.setOnClickListener(v -> deleteItem());
        btnSubmit.setOnClickListener(v -> submitForm());
        btnGenerateSku.setOnClickListener(v -> generateSkuWithAI());
        btnScanBarcode.setOnClickListener(v -> scanBarcode());
        
        if (btnAddLinkedProduct != null) {
            btnAddLinkedProduct.setOnClickListener(v -> showAddLinkedProductDialog());
        }

        btnMinus.setOnClickListener(v -> {
            String val = etStockCount.getText().toString();
            int current = TextUtils.isEmpty(val) ? 0 : Integer.parseInt(val);
            if (current > 0) {
                etStockCount.setText(String.valueOf(current - 1));
            }
        });

        btnPlus.setOnClickListener(v -> {
            String val = etStockCount.getText().toString();
            int current = TextUtils.isEmpty(val) ? 0 : Integer.parseInt(val);
            etStockCount.setText(String.valueOf(current + 1));
        });

        if (mode == MODE_VIEW) {
            setupViewMode();
        } else {
            setupFormMode(mode == MODE_EDIT);
        }

        if (!isAdmin) {
            btnEditMode.setVisibility(View.GONE);
            btnDelete.setVisibility(View.GONE);
        }
    }

    private void switchToEditMode() {
        mode = MODE_EDIT;
        setupFormMode(true);
    }

    private void setupViewMode() {
        llFormContainer.setVisibility(View.GONE);
        llViewContainer.setVisibility(View.VISIBLE);

        if (type == TYPE_PRODUCT && existingProduct != null) {
            tvDetailTitleView.setText(existingProduct.getDisplayName());
            tvDetailIdView.setText(String.valueOf(existingProduct.getId()));
            tvDetailPriceView.setText(existingProduct.getFormattedPrice());
            tvMetaLabelView.setText(R.string.label_stock);

            if(existingProduct.getStockCount() <= 0){
                tvDetailMetaView.setText(getString(R.string.out_of_stock));
                tvDetailMetaView.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_red));
            } else {
                tvDetailMetaView.setText(getString(R.string.stock_units, existingProduct.getStockCount()));
            }

            if (existingProduct.getSku() != null && !existingProduct.getSku().isEmpty()) {
                llSkuViewContainer.setVisibility(View.VISIBLE);
                tvDetailSku.setText(existingProduct.getSku());
            } else {
                llSkuViewContainer.setVisibility(View.GONE);
            }
            if (existingProduct.getBarcode() != null && !existingProduct.getBarcode().isEmpty()) {
                llBarcodeViewContainer.setVisibility(View.VISIBLE);
                tvDetailBarcode.setText(existingProduct.getBarcode());
            } else {
                llBarcodeViewContainer.setVisibility(View.GONE);
            }
            
            llForSaleViewContainer.setVisibility(View.VISIBLE);
            if (existingProduct.isForSale()) {
                tvDetailForSale.setText("Yes");
                tvDetailForSale.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_green));
            } else {
                tvDetailForSale.setText("No");
                tvDetailForSale.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_red));
            }

            if (existingProduct.getExpiryDate() != null && !existingProduct.getExpiryDate().isEmpty()) {
                llExpiryDateViewContainer.setVisibility(View.VISIBLE);
                String displayDate = formatDbDateToDisplay(existingProduct.getExpiryDate());
                if (existingProduct.isExpired()) {
                    tvDetailExpiryDate.setText(displayDate + " (EXPIRED)");
                    tvDetailExpiryDate.setTextColor(Color.parseColor("#DC2626"));
                    if (llExpiredBanner != null) {
                        llExpiredBanner.setVisibility(View.VISIBLE);
                        if (tvExpiredBannerText != null) {
                            tvExpiredBannerText.setText("⚠️ EXPIRED PRODUCT: Expired in " + displayDate + ". This product should not be sold or used.");
                        }
                    }
                } else {
                    tvDetailExpiryDate.setText(displayDate);
                    tvDetailExpiryDate.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_green));
                    if (llExpiredBanner != null) {
                        llExpiredBanner.setVisibility(View.GONE);
                    }
                }
            } else {
                llExpiryDateViewContainer.setVisibility(View.GONE);
                if (llExpiredBanner != null) {
                    llExpiredBanner.setVisibility(View.GONE);
                }
            }

            if (existingProduct.getCategory() != null && !existingProduct.getCategory().isEmpty()) {
                llCategoryViewContainer.setVisibility(View.VISIBLE);
                tvDetailCategoryView.setText(existingProduct.getCategory());
            } else {
                llCategoryViewContainer.setVisibility(View.GONE);
            }
        } else if (type == TYPE_SERVICE && existingService != null) {
            if (llExpiredBanner != null) {
                llExpiredBanner.setVisibility(View.GONE);
            }
            tvDetailTitleView.setText(existingService.getDisplayName());
            tvDetailIdView.setText(String.valueOf(existingService.getId()));
            tvDetailPriceView.setText(existingService.getFormattedPrice());
            tvMetaLabelView.setText(R.string.label_status);

            if (existingService.isActive()) {
                tvDetailMetaView.setText(R.string.status_active);
                tvDetailMetaView.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_green));
            } else {
                tvDetailMetaView.setText(R.string.status_inactive);
                tvDetailMetaView.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_red));
            }
            
            if (existingService.getLinkedProducts() != null && !existingService.getLinkedProducts().isEmpty()) {
                llLinkedProductsViewContainer.setVisibility(View.VISIBLE);
                llLinkedProductsViewList.removeAllViews();
                for (LinkedProduct lp : existingService.getLinkedProducts()) {
                    View itemView = getLayoutInflater().inflate(R.layout.item_linked_product, llLinkedProductsViewList, false);
                    TextView tvName = itemView.findViewById(R.id.tvLinkedProductName);
                    TextView tvQty = itemView.findViewById(R.id.tvLinkedProductQuantity);
                    itemView.findViewById(R.id.btnLinkedProductDecrease).setVisibility(View.GONE);
                    itemView.findViewById(R.id.btnLinkedProductIncrease).setVisibility(View.GONE);
                    
                    if (lp.getProduct() != null) {
                        tvName.setText(lp.getProduct().getName());
                    } else {
                        tvName.setText("Product #" + lp.getProductId());
                    }
                    tvQty.setText(lp.getQuantity() + "x");
                    llLinkedProductsViewList.addView(itemView);
                }
            } else {
                llLinkedProductsViewContainer.setVisibility(View.GONE);
            }
        }
    }

    private void setupFormMode(boolean isEdit) {
        llViewContainer.setVisibility(View.GONE);
        llFormContainer.setVisibility(View.VISIBLE);

        btnSubmit.setText(isEdit ? "Update" : "Save");

        if (type == TYPE_PRODUCT) {
            tvFormTitle.setText(isEdit ? "Edit Product" : "Add Product");
            llStockCountContainer.setVisibility(View.VISIBLE);
            llSkuFormContainer.setVisibility(View.VISIBLE);
            llBarcodeFormContainer.setVisibility(View.VISIBLE);
            tilExpiryDate.setVisibility(View.VISIBLE);
            tilCategory.setVisibility(View.VISIBLE);
            swActive.setVisibility(View.VISIBLE);
            swActive.setText("For Sale");

            AppApi api = ApiClient.getClient(requireContext()).create(AppApi.class);
            api.getCategories().enqueue(new retrofit2.Callback<List<String>>() {
                @Override
                public void onResponse(retrofit2.Call<List<String>> call, retrofit2.Response<List<String>> response) {
                    if (response.isSuccessful() && response.body() != null && getContext() != null) {
                        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(),
                                android.R.layout.simple_dropdown_item_1line, response.body());
                        actvCategory.setAdapter(adapter);
                    }
                }
                @Override
                public void onFailure(retrofit2.Call<List<String>> call, Throwable t) {}
            });

            if (isEdit && existingProduct != null) {
                etName.setText(existingProduct.getName());
                etPrice.setText(existingProduct.getPrice() != null ? String.valueOf(existingProduct.getPrice()) : "");
                etStockCount.setText(String.valueOf(existingProduct.getStockCount()));
                etSku.setText(existingProduct.getSku() != null ? existingProduct.getSku() : "");
                etBarcode.setText(existingProduct.getBarcode() != null ? existingProduct.getBarcode() : "");
                swActive.setChecked(existingProduct.isForSale());
                if (existingProduct.getExpiryDate() != null && !existingProduct.getExpiryDate().isEmpty()) {
                    etExpiryDate.setText(formatDbDateToDisplay(existingProduct.getExpiryDate()));
                    selectedExpiryDateDb = existingProduct.getExpiryDate();
                } else {
                    etExpiryDate.setText("");
                    selectedExpiryDateDb = null;
                }
                if (existingProduct.getCategory() != null) {
                    actvCategory.setText(existingProduct.getCategory(), false);
                } else {
                    actvCategory.setText("");
                }
            } else if (!isEdit) {
                etStockCount.setText("0");
                etSku.setText("");
                etBarcode.setText("");
                etExpiryDate.setText("");
                actvCategory.setText("");
                selectedExpiryDateDb = null;
                swActive.setChecked(true);
            }
        } else {
            tilExpiryDate.setVisibility(View.GONE);
            tilCategory.setVisibility(View.GONE);
            tvFormTitle.setText(isEdit ? "Edit Service" : "Add Service");
            llStockCountContainer.setVisibility(View.GONE);
            llSkuFormContainer.setVisibility(View.GONE);
            llBarcodeFormContainer.setVisibility(View.GONE);
            swActive.setVisibility(View.VISIBLE);
            swActive.setText("Is Active");
            llLinkedProductsFormContainer.setVisibility(View.VISIBLE);

            currentLinkedProducts.clear();
            if (isEdit && existingService != null) {
                etName.setText(existingService.getName());
                etPrice.setText(existingService.getPrice() != null ? String.valueOf(existingService.getPrice()) : "");
                swActive.setChecked(existingService.isActive());
                if (existingService.getLinkedProducts() != null) {
                    for (LinkedProduct lp : existingService.getLinkedProducts()) {
                        if (lp.getProductId() <= 0 && lp.getProduct() != null) {
                            lp.setProductId(lp.getProduct().getId());
                        }
                        currentLinkedProducts.add(lp);
                    }
                }
            }
            renderLinkedProductsFormList();
        }
    }

    private void renderLinkedProductsFormList() {
        if (llLinkedProductsFormList == null) return;
        llLinkedProductsFormList.removeAllViews();
        for (int i = 0; i < currentLinkedProducts.size(); i++) {
            final int index = i;
            LinkedProduct lp = currentLinkedProducts.get(i);
            View itemView = getLayoutInflater().inflate(R.layout.item_linked_product, llLinkedProductsFormList, false);
            
            TextView tvName = itemView.findViewById(R.id.tvLinkedProductName);
            TextView tvQty = itemView.findViewById(R.id.tvLinkedProductQuantity);
            ImageButton btnDec = itemView.findViewById(R.id.btnLinkedProductDecrease);
            ImageButton btnInc = itemView.findViewById(R.id.btnLinkedProductIncrease);
            
            if (lp.getProduct() != null) {
                tvName.setText(lp.getProduct().getName());
            } else {
                tvName.setText("Product #" + lp.getProductId());
            }
            tvQty.setText(String.valueOf(lp.getQuantity()));
            
            btnDec.setOnClickListener(v -> {
                int qty = lp.getQuantity();
                if (qty > 1) {
                    lp.setQuantity(qty - 1);
                    tvQty.setText(String.valueOf(lp.getQuantity()));
                } else {
                    currentLinkedProducts.remove(index);
                    renderLinkedProductsFormList();
                }
            });
            
            btnInc.setOnClickListener(v -> {
                lp.setQuantity(lp.getQuantity() + 1);
                tvQty.setText(String.valueOf(lp.getQuantity()));
            });
            
            llLinkedProductsFormList.addView(itemView);
        }
    }

    private void submitForm() {
        String name = etName.getText().toString().trim();
        String priceStr = etPrice.getText().toString().trim();

        if (type == TYPE_SERVICE && TextUtils.isEmpty(name)) {
            etName.setError("Name is required");
            return;
        }
        
        if (!name.isEmpty() && name.length() > 100) {
            etName.setError("Name cannot exceed 100 characters");
            return;
        }

        if (TextUtils.isEmpty(priceStr)) {
            etPrice.setError("Price is required");
            return;
        }

        Float price = null;
        try {
            price = Float.parseFloat(priceStr);
            if (price < 0) {
                etPrice.setError("Price cannot be negative");
                return;
            }
        } catch (NumberFormatException e) {
            etPrice.setError("Invalid price");
            return;
        }

        boolean isEdit = (mode == MODE_EDIT);

        if (type == TYPE_PRODUCT) {
            String stockStr = etStockCount.getText().toString().trim();
            int stock = 0;
            if (!TextUtils.isEmpty(stockStr)) {
                try {
                    stock = Integer.parseInt(stockStr);
                    if (stock < 0) {
                        etStockCount.setError("Stock cannot be negative");
                        return;
                    }
                } catch (NumberFormatException e) {
                    etStockCount.setError("Invalid stock");
                    return;
                }
            }

            Product product = new Product();
            if (isEdit && existingProduct != null) {
                product.setId(existingProduct.getId());
            }
            
            String skuStr = etSku.getText().toString().trim().toUpperCase();
            String barcodeStr = etBarcode.getText().toString().trim();
            
            if (TextUtils.isEmpty(skuStr) && TextUtils.isEmpty(barcodeStr)) {
                Toast.makeText(getContext(), "Either SKU or Barcode is required", Toast.LENGTH_SHORT).show();
                return;
            }

            if (!skuStr.isEmpty()) {
                if (skuStr.length() < 4 || skuStr.length() > 8) {
                    etSku.setError("SKU must be strictly 4 to 8 characters long");
                    return;
                }
                if (!skuStr.matches("^[A-Z0-9]+$")) {
                    etSku.setError("SKU must use ONLY uppercase letters and numbers");
                    return;
                }
            }
            
            if (!barcodeStr.isEmpty()) {
                if (!barcodeStr.matches("^[0-9]+$")) {
                    etBarcode.setError("Barcode must contain only numbers");
                    return;
                }
                if (barcodeStr.length() < 4 || barcodeStr.length() > 20) {
                    etBarcode.setError("Barcode length must be between 4 and 20 digits");
                    return;
                }
            }

            if (!name.isEmpty()) {
                product.setName(name);
            }
            product.setPrice(price);
            product.setStockCount(stock);
            if (!skuStr.isEmpty()) {
                product.setSku(skuStr);
            }
            
            if (!barcodeStr.isEmpty()) {
                product.setBarcode(barcodeStr);
            }
            product.setForSale(swActive.isChecked());
            
            if (selectedExpiryDateDb != null && !selectedExpiryDateDb.trim().isEmpty()) {
                product.setExpiryDate(selectedExpiryDateDb);
            } else {
                product.setExpiryDate(null);
            }
            
            String categoryText = actvCategory.getText().toString().trim();
            product.setCategory(categoryText.isEmpty() ? null : categoryText);
            
            setSubmitEnabled(false);
            if (listener != null) {
                listener.onProductSaved(product, isEdit, this);
            } else {
                dismiss();
            }
        } else {
            Service service = new Service();
            if (isEdit && existingService != null) {
                service.setId(existingService.getId());
            }
            service.setName(name);
            service.setPrice(price);
            service.setActive(swActive.isChecked());
            for (LinkedProduct lp : currentLinkedProducts) {
                if (lp.getProductId() <= 0 && lp.getProduct() != null) {
                    lp.setProductId(lp.getProduct().getId());
                }
            }
            service.setLinkedProducts(new ArrayList<>(currentLinkedProducts));

            setSubmitEnabled(false);
            if (listener != null) {
                listener.onServiceSaved(service, isEdit, this);
            } else {
                dismiss();
            }
        }
    }
    
    public void setSubmitEnabled(boolean enabled) {
        if (btnSubmit != null) {
            btnSubmit.setEnabled(enabled);
            btnSubmit.setText(enabled ? (mode == MODE_EDIT ? "Update" : "Save") : "Saving...");
        }
    }

    private void deleteItem() {
        if (listener != null) {
            if (type == TYPE_PRODUCT && existingProduct != null) {
                listener.onProductDeleted(existingProduct);
            } else if (type == TYPE_SERVICE && existingService != null) {
                listener.onServiceDeleted(existingService);
            }
        }
        dismiss();
    }
    
    private void scanBarcode() {
        BarcodeScannerDialog dialog = new BarcodeScannerDialog();
        dialog.setContinuousScanningAllowed(false);
        dialog.setOnBarcodeScannedListener(barcodes -> {
            if (!barcodes.isEmpty()) {
                if (etBarcode != null) {
                    etBarcode.setText(barcodes.get(0));
                }
            }
        });
        dialog.show(getChildFragmentManager(), "BarcodeScanner");
    }

    private void generateSkuWithAI() {
        String name = etName.getText().toString().trim();
        if (TextUtils.isEmpty(name)) {
            Toast.makeText(getContext(), "Please enter a product name first", Toast.LENGTH_SHORT).show();
            return;
        }

        String price = etPrice.getText().toString().trim();

        btnGenerateSku.setEnabled(false);
        btnSubmit.setEnabled(false);
        tilSku.setHint("Generating...");
        etSku.setText("");

        try {
            JsonObject body = new JsonObject();
            body.addProperty("name", name);
            body.addProperty("price", price);

            AppApi api = ApiClient.getClient(getContext()).create(AppApi.class);
            api.generateSku(body).enqueue(new retrofit2.Callback<JsonObject>() {
                @Override
                public void onResponse(@NonNull retrofit2.Call<JsonObject> call, @NonNull retrofit2.Response<com.google.gson.JsonObject> response) {
                    new Handler(Looper.getMainLooper()).post(() -> {
                        if (getContext() == null) return;
                        try {
                            if (response.isSuccessful() && response.body() != null) {
                                com.google.gson.JsonObject resJson = response.body();
                                if (resJson.has("sku")) {
                                    String generatedSku = resJson.get("sku").getAsString();
                                    etSku.setText(generatedSku);
                                } else {
                                    CatalogueActivity.showDialog(getContext(), "Error parsing response", "No SKU in response");
                                }
                            } else {
                                String errorMsg = "Response code: " + response.code();
                                try {
                                    if (response.errorBody() != null) {
                                        errorMsg = response.errorBody().string();
                                    }
                                } catch (Exception e) {}
                                CatalogueActivity.showDialog(getContext(), "Error from server: " + response.code(), errorMsg);
                            }
                        } catch (Exception e) {
                            CatalogueActivity.showDialog(getContext(), "Error parsing response", e.getMessage());
                        } finally {
                            resetGenerateUI();
                        }
                    });
                }

                @Override
                public void onFailure(@NonNull retrofit2.Call<JsonObject> call, @NonNull Throwable t) {
                    new Handler(Looper.getMainLooper()).post(() -> {
                        if (getContext() != null) {
                            CatalogueActivity.showDialog(getContext(), "Failed to generate SKU", t.getMessage());
                            resetGenerateUI();
                        }
                    });
                }
            });
        } catch (Exception e) {
            CatalogueActivity.showDialog(getContext(), "Failed to start generation", e.getMessage());
            resetGenerateUI();
        }
    }

    private void resetGenerateUI() {
        btnGenerateSku.setEnabled(true);
        btnSubmit.setEnabled(true);
        tilSku.setHint("SKU");
    }

    private void showAddLinkedProductDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_add_linked_product, null);
        builder.setView(dialogView);
        
        AlertDialog dialog = builder.create();
        
        EditText etSearch = dialogView.findViewById(R.id.etSearchProduct);
        ListView lvResults = dialogView.findViewById(R.id.lvSearchResults);
        
        AppApi api = ApiClient.getClient(requireContext()).create(AppApi.class);
        
        Handler searchHandler = new Handler(Looper.getMainLooper());
        final Runnable[] searchRunnable = new Runnable[1];

        ArrayAdapter<Product> adapter = new ArrayAdapter<Product>(requireContext(), android.R.layout.simple_list_item_1, new ArrayList<>()) {
            @NonNull
            @Override
            public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
                View view = super.getView(position, convertView, parent);
                TextView tv = view.findViewById(android.R.id.text1);
                Product p = getItem(position);
                if (p != null) {
                    tv.setText(p.getName() + " (Stock: " + p.getStockCount() + ")");
                }
                return view;
            }
        };
        lvResults.setAdapter(adapter);

        lvResults.setOnItemClickListener((parent, view, position, id) -> {
            Product selected = adapter.getItem(position);
            if (selected == null) return;
            
            boolean exists = false;
            for (LinkedProduct lp : currentLinkedProducts) {
                if (lp.getProductId() == selected.getId()) {
                    lp.setQuantity(lp.getQuantity() + 1);
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                currentLinkedProducts.add(0, new LinkedProduct(selected.getId(), 1, selected));
            }
            renderLinkedProductsFormList();
            dialog.dismiss();
        });
        
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                String query = s.toString().trim();
                
                if (searchRunnable[0] != null) {
                    searchHandler.removeCallbacks(searchRunnable[0]);
                }
                
                if (query.isEmpty()) {
                    adapter.clear();
                    return;
                }
                
                searchRunnable[0] = () -> {
                    api.getProducts(1, query, true).enqueue(new retrofit2.Callback<PaginatedResult<Product>>() {
                        @Override
                        public void onResponse(retrofit2.Call<PaginatedResult<Product>> call, retrofit2.Response<PaginatedResult<Product>> response) {
                            if (response.isSuccessful() && response.body() != null && getContext() != null) {
                                adapter.clear();
                                adapter.addAll(response.body().getData());
                            }
                        }

                        @Override
                        public void onFailure(retrofit2.Call<PaginatedResult<Product>> call, Throwable t) {
                        }
                    });
                };
                
                searchHandler.postDelayed(searchRunnable[0], 500);
            }
        });
        
        dialog.show();
    }

    private String formatDbDateToDisplay(String dbDate) {
        if (TextUtils.isEmpty(dbDate)) return "";
        try {
            java.text.SimpleDateFormat dbFormat = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US);
            java.text.SimpleDateFormat displayFormat = new java.text.SimpleDateFormat("MMMM yyyy", java.util.Locale.US);
            java.util.Date date = dbFormat.parse(dbDate);
            if (date != null) {
                return displayFormat.format(date);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return dbDate;
    }

    private void showMonthYearPickerDialog() {
        java.util.Calendar calendar = java.util.Calendar.getInstance();
        int currentYear = calendar.get(java.util.Calendar.YEAR);
        int currentMonth = calendar.get(java.util.Calendar.MONTH);

        int initialYear = currentYear;
        int initialMonth = currentMonth;
        if (!TextUtils.isEmpty(selectedExpiryDateDb)) {
            try {
                String[] parts = selectedExpiryDateDb.split("-");
                if (parts.length >= 2) {
                    initialYear = Integer.parseInt(parts[0]);
                    initialMonth = Integer.parseInt(parts[1]) - 1;
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle("Select Expiry Date");

        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.HORIZONTAL);
        container.setGravity(android.view.Gravity.CENTER);
        container.setPadding(48, 24, 48, 24);

        final android.widget.NumberPicker monthPicker = new android.widget.NumberPicker(requireContext());
        monthPicker.setMinValue(1);
        monthPicker.setMaxValue(12);
        monthPicker.setValue(initialMonth + 1);
        monthPicker.setDisplayedValues(new String[]{
                "January", "February", "March", "April", "May", "June",
                "July", "August", "September", "October", "November", "December"
        });

        final android.widget.NumberPicker yearPicker = new android.widget.NumberPicker(requireContext());
        yearPicker.setMinValue(currentYear - 5);
        yearPicker.setMaxValue(currentYear + 30);
        yearPicker.setValue(initialYear);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        monthPicker.setLayoutParams(params);
        yearPicker.setLayoutParams(params);

        container.addView(monthPicker);
        container.addView(yearPicker);
        builder.setView(container);

        builder.setPositiveButton("OK", (dialog, which) -> {
            int selectedMonth = monthPicker.getValue();
            int selectedYear = yearPicker.getValue();

            java.util.Calendar cal = java.util.Calendar.getInstance();
            cal.set(java.util.Calendar.YEAR, selectedYear);
            cal.set(java.util.Calendar.MONTH, selectedMonth - 1);
            java.text.SimpleDateFormat displayFormat = new java.text.SimpleDateFormat("MMMM yyyy", java.util.Locale.US);
            etExpiryDate.setText(displayFormat.format(cal.getTime()));

            selectedExpiryDateDb = String.format(java.util.Locale.US, "%04d-%02d-01", selectedYear, selectedMonth);
        });

        builder.setNegativeButton("Clear", (dialog, which) -> {
            etExpiryDate.setText("");
            selectedExpiryDateDb = null;
        });

        builder.setNeutralButton("Cancel", null);
        builder.show();
    }
}
