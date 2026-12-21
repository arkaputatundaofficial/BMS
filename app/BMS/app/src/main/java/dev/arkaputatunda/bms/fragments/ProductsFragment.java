package dev.arkaputatunda.bms.fragments;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import dev.arkaputatunda.bms.ApiClient;
import dev.arkaputatunda.bms.AppApi;
import dev.arkaputatunda.bms.activities.CatalogueActivity;
import dev.arkaputatunda.bms.ItemBottomSheet;
import dev.arkaputatunda.bms.R;
import dev.arkaputatunda.bms.SessionManager;
import dev.arkaputatunda.bms.adapters.ProductAdapter;
import dev.arkaputatunda.bms.models.PaginatedResult;
import dev.arkaputatunda.bms.models.Product;
import dev.arkaputatunda.bms.models.MessageResponse;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import com.google.gson.JsonObject;
import android.widget.RelativeLayout;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

public class ProductsFragment extends Fragment {

    private ProductAdapter adapter;
    private TextView emptyView;
    private TextView tvPaginationInfo;
    private View pageScrollView;
    private LinearLayout llPageContainer, llPaginationContainer;
    private LinearLayout llInteractableContent, llReloadableContent;
    private androidx.core.widget.NestedScrollView nestedScrollView;
    private ProgressBar progressBar;
    private RecyclerView recyclerView;
    private com.google.android.material.textfield.TextInputEditText etSearch;

    private int currentPage = 0;
    private int preSearchPage = 0;
    private String currentSearchQuery = "";
    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable searchRunnable;
    private int paginationWindowIndex = 0;
    private int pageSize = 8;
    private int totalItems = 0;
    private final List<Product> currentProducts = new ArrayList<>();

    private RelativeLayout rlCategoryContainer;
    private FrameLayout flChipGroupContainer;
    private ChipGroup cgCategories;
    private ImageButton btnExpandChips;
    private String selectedCategory = null;
    private boolean isExpanded = false;
    private final List<String> loadedCategories = new java.util.ArrayList<>();

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_catalogue_list, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        recyclerView = view.findViewById(R.id.recyclerView);
        emptyView = view.findViewById(R.id.emptyView);
        tvPaginationInfo = view.findViewById(R.id.tvPaginationInfo);
        pageScrollView = view.findViewById(R.id.pageScrollView);
        llPageContainer = view.findViewById(R.id.llPageContainer);
        llPaginationContainer = view.findViewById(R.id.llPaginationContainer);
        progressBar = view.findViewById(R.id.progressBar);
        etSearch = view.findViewById(R.id.etSearch);
        rlCategoryContainer = view.findViewById(R.id.rlCategoryContainer);
        flChipGroupContainer = view.findViewById(R.id.flChipGroupContainer);
        cgCategories = view.findViewById(R.id.cgCategories);
        btnExpandChips = view.findViewById(R.id.btnExpandChips);
        llInteractableContent = view.findViewById(R.id.llInteractableContent);
        llReloadableContent = view.findViewById(R.id.llReloadableContent);
        nestedScrollView = view.findViewById(R.id.nestedScrollView);
        SessionManager sessionManager = new SessionManager(requireContext());
        pageSize = sessionManager.getPageSize();
        boolean isAdmin = sessionManager.isAdmin();

        TextView tvChangePageSize = view.findViewById(R.id.tvChangePageSize);
        if (tvChangePageSize != null) {
            tvChangePageSize.setPaintFlags(tvChangePageSize.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
            tvChangePageSize.setOnClickListener(v -> {
                Intent intent = new Intent(requireContext(), dev.arkaputatunda.bms.activities.SettingsActivity.class);
                intent.putExtra("show_page_size_dialog", true);
                startActivity(intent);
            });
        }

        etSearch.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(android.text.Editable s) {
                if (searchRunnable != null) {
                    searchHandler.removeCallbacks(searchRunnable);
                }
                String newQuery = s.toString().trim();
                if (newQuery.equals(currentSearchQuery)) return;

                if (newQuery.isEmpty() && !currentSearchQuery.isEmpty()) {
                    currentSearchQuery = "";
                    loadData(preSearchPage);
                    return;
                }

                if (currentSearchQuery.isEmpty()) {
                    preSearchPage = currentPage;
                }

                searchRunnable = () -> {
                    currentSearchQuery = newQuery;
                    loadData(0);
                };
                searchHandler.postDelayed(searchRunnable, 500);
            }
        });

        etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                if (searchRunnable != null) {
                    searchHandler.removeCallbacks(searchRunnable);
                }
                String newQuery = etSearch.getText().toString().trim();
                if (!newQuery.equals(currentSearchQuery)) {
                    if (currentSearchQuery.isEmpty()) {
                        preSearchPage = currentPage;
                    }
                    currentSearchQuery = newQuery;
                    loadData(0);
                }
                android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) requireContext().getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.hideSoftInputFromWindow(etSearch.getWindowToken(), 0);
                return true;
            }
            return false;
        });

        emptyView.setText(R.string.empty_products);

        adapter = new ProductAdapter();
        adapter.setOnProductClickListener(product ->
                ItemBottomSheet.newInstanceForProduct(ItemBottomSheet.MODE_VIEW, product)
                        .show(getParentFragmentManager(), "product_detail"));

        adapter.setOnProductActionListener(new ProductAdapter.OnProductActionListener() {
            @Override
            public void onStockChanged(Product product, int newStock, int position) {
                // Update local UI instantly
                product.setStockCount(newStock);
                adapter.notifyItemChanged(position);

                // Update in backend
                AppApi api = ApiClient.getClient(getContext()).create(AppApi.class);
                JsonObject body = new JsonObject();
                body.addProperty("stock_count", newStock);
                api.updateStock(product.getId(), body).enqueue(new Callback<MessageResponse>() {
                    @Override
                    public void onResponse(Call<MessageResponse> call, Response<MessageResponse> response) {
                        if (!response.isSuccessful()) {
                            CatalogueActivity.showDialog(getContext(), "Failed to update stock", response.message());
                        }
                    }

                    @Override
                    public void onFailure(Call<MessageResponse> call, Throwable t) {
                        CatalogueActivity.showDialog(getContext(), "Failed to update stock", t.getMessage());
                    }
                });
            }
        });

        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(adapter);

        loadData(0);
    }

    @Override
    public void onResume() {
        super.onResume();
        int newSize = new SessionManager(requireContext()).getPageSize();
        if (newSize != pageSize) {
            pageSize = newSize;
            loadData(0);
        }
    }

    public void reloadCurrentPage() {
        loadData(currentPage);
    }

    public void loadData(int page) {
        if (progressBar == null) return;
        
        currentPage = page;
        paginationWindowIndex = page / 4;
        progressBar.setVisibility(View.VISIBLE);
        if (llReloadableContent != null) {
            llReloadableContent.setVisibility(View.INVISIBLE);
        }
        emptyView.setVisibility(View.GONE);

        if (flChipGroupContainer != null) {
            isExpanded = false;
            float density = getResources().getDisplayMetrics().density;
            ViewGroup.LayoutParams lp = flChipGroupContainer.getLayoutParams();
            lp.height = (int) (52 * density);
            flChipGroupContainer.setLayoutParams(lp);
            if (btnExpandChips != null) {
                btnExpandChips.setRotation(180f);
            }
        }
        
        if (page == 0) {
            loadCategories();
        }

        AppApi api = ApiClient.getClient(getContext()).create(AppApi.class);
        Call<PaginatedResult<Product>> call = (selectedCategory != null) ?
                api.getProductsInCategoryPaged(currentPage + 1, currentSearchQuery, null, selectedCategory, pageSize) :
                api.getProductsPaged(currentPage + 1, currentSearchQuery, null, pageSize);

        call.enqueue(new Callback<PaginatedResult<Product>>() {
            @Override
            public void onResponse(Call<PaginatedResult<Product>> call, Response<PaginatedResult<Product>> response) {
                if (getContext() == null) return;
                
                if (response.isSuccessful() && response.body() != null) {
                    PaginatedResult<Product> result = response.body();
                    
                    if (result.getData().isEmpty() && currentPage > 0) {
                        loadData(currentPage - 1);
                        return;
                    }
                    
                    progressBar.setVisibility(View.GONE);
                    if (llReloadableContent != null) {
                        llReloadableContent.setVisibility(View.VISIBLE);
                    }
                    
                    // Backend handles pagination metadata
                    totalItems = result.getPagination().getTotalItems();
                    currentProducts.clear();
                    currentProducts.addAll(result.getData());
                    
                    adapter.setProducts(currentProducts);
                    updatePaginationUI();
                    if (nestedScrollView != null) {
                        nestedScrollView.scrollTo(0, 0);
                    }
                    recyclerView.scrollToPosition(0);
                } else {
                    progressBar.setVisibility(View.GONE);
                    if (llReloadableContent != null) {
                        llReloadableContent.setVisibility(View.VISIBLE);
                    }
                    CatalogueActivity.showDialog(getContext(), "Failed to load products", response.message());
                }
            }

            @Override
            public void onFailure(Call<PaginatedResult<Product>> call, Throwable t) {
                if (getContext() == null) return;
                progressBar.setVisibility(View.GONE);
                if (llReloadableContent != null) {
                    llReloadableContent.setVisibility(View.VISIBLE);
                }
                CatalogueActivity.showDialog(getContext(), "Network error", t.getMessage());
            }
        });
    }

    private void updatePaginationUI() {
        if (currentProducts.isEmpty()) {
            emptyView.setVisibility(View.VISIBLE);
            llPaginationContainer.setVisibility(View.GONE);
            pageScrollView.setVisibility(View.GONE);
            return;
        }

        emptyView.setVisibility(View.GONE);
        llPaginationContainer.setVisibility(View.VISIBLE);
        
        int startItem = (currentPage * pageSize) + 1;
        int endItem = Math.min(startItem + pageSize - 1, totalItems);
        tvPaginationInfo.setText(getString(R.string.pagination_info, startItem, endItem, totalItems));

        int totalPages = (int) Math.ceil((double) totalItems / pageSize);
        
        if (totalPages > 1) {
            pageScrollView.setVisibility(View.VISIBLE);
            llPageContainer.removeAllViews();
            
            int startPage = paginationWindowIndex * 4;
            int endPage = Math.min(startPage + 3, totalPages - 1);
            
            if (startPage > 0) {
                com.google.android.material.button.MaterialButton btnPrev = createPaginationButton("<");
                btnPrev.setOnClickListener(v -> {
                    paginationWindowIndex--;
                    updatePaginationUI();
                });
                llPageContainer.addView(btnPrev);
            }
            
            for (int i = startPage; i <= endPage; i++) {
                com.google.android.material.button.MaterialButton btnPage = createPaginationButton(String.valueOf(i + 1));
                
                if (i == currentPage) {
                    btnPage.setEnabled(false);
                } else {
                    final int pageToLoad = i;
                    btnPage.setOnClickListener(v -> {
                        loadData(pageToLoad);
                        
                    });
                }
                
                llPageContainer.addView(btnPage);
            }
            
            if (endPage < totalPages - 1) {
                com.google.android.material.button.MaterialButton btnNext = createPaginationButton(">");
                btnNext.setOnClickListener(v -> {
                    paginationWindowIndex++;
                    updatePaginationUI();
                });
                llPageContainer.addView(btnNext);
            }
        } else {
            pageScrollView.setVisibility(View.GONE);
        }
    }

    private com.google.android.material.button.MaterialButton createPaginationButton(String text) {
        com.google.android.material.button.MaterialButton btn = new com.google.android.material.button.MaterialButton(getContext());
        btn.setText(text);
        btn.setCornerRadius((int) (4 * getResources().getDisplayMetrics().density));
        btn.setInsetBottom(0);
        btn.setInsetTop(0);
        btn.setMinWidth(0);
        btn.setMinimumWidth(0);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(0, 0, 8, 0);
        btn.setLayoutParams(params);
        return btn;
    }

    private void loadCategories() {
        AppApi api = ApiClient.getClient(getContext()).create(AppApi.class);
        api.getCategories().enqueue(new Callback<List<String>>() {
            @Override
            public void onResponse(Call<List<String>> call, Response<List<String>> response) {
                if (getContext() == null) return;
                if (response.isSuccessful() && response.body() != null) {
                    List<String> categories = response.body();
                    loadedCategories.clear();
                    loadedCategories.addAll(categories);
                    if (!categories.isEmpty()) {
                        rlCategoryContainer.setVisibility(View.VISIBLE);
                        setupAndAdjustCategoriesChips(loadedCategories);
                    } else {
                        rlCategoryContainer.setVisibility(View.GONE);
                    }
                } else {
                    rlCategoryContainer.setVisibility(View.GONE);
                }
            }
            @Override
            public void onFailure(Call<List<String>> call, Throwable t) {
                if (getContext() != null) {
                    rlCategoryContainer.setVisibility(View.GONE);
                }
            }
        });
    }

    private void setupAndAdjustCategoriesChips(List<String> categoriesList) {
        cgCategories.removeAllViews();
        
        Chip allChip = (Chip) LayoutInflater.from(requireContext()).inflate(R.layout.item_category_chip, cgCategories, false);
        allChip.setText("All");
        allChip.setChecked(selectedCategory == null);
        allChip.setChipIconVisible(allChip.isChecked());
        allChip.setOnClickListener(v -> {
            isExpanded = false;
            float density = getResources().getDisplayMetrics().density;
            ViewGroup.LayoutParams lp = flChipGroupContainer.getLayoutParams();
            lp.height = (int) (52 * density);
            flChipGroupContainer.setLayoutParams(lp);
            btnExpandChips.setRotation(180f);

            if (selectedCategory != null) {
                selectedCategory = null;
                setupAndAdjustCategoriesChips(categoriesList);
                loadData(0);
            } else {
                setupAndAdjustCategoriesChips(categoriesList);
            }
        });
        cgCategories.addView(allChip);

        List<String> orderedList = new ArrayList<>(categoriesList);
        if (selectedCategory != null && orderedList.contains(selectedCategory)) {
            orderedList.remove(selectedCategory);
            orderedList.add(0, selectedCategory);
        }

        for (final String catName : orderedList) {
            Chip chip = (Chip) LayoutInflater.from(requireContext()).inflate(R.layout.item_category_chip, cgCategories, false);
            
            String displayText = catName.trim();
            int spaceIdx = displayText.indexOf(' ');
            if (spaceIdx != -1) {
                displayText = displayText.substring(0, spaceIdx) + "...";
            }
            chip.setText(displayText);
            chip.setChecked(catName.equals(selectedCategory));
            chip.setChipIconVisible(chip.isChecked());
            
            chip.setOnClickListener(v -> {
                isExpanded = false;
                float density = getResources().getDisplayMetrics().density;
                ViewGroup.LayoutParams lp = flChipGroupContainer.getLayoutParams();
                lp.height = (int) (52 * density);
                flChipGroupContainer.setLayoutParams(lp);
                btnExpandChips.setRotation(180f);

                if (!catName.equals(selectedCategory)) {
                    selectedCategory = catName;
                    setupAndAdjustCategoriesChips(categoriesList);
                    loadData(0);
                } else {
                    setupAndAdjustCategoriesChips(categoriesList);
                }
            });
            cgCategories.addView(chip);
        }

        // Programmatically measure chip group wrapping height
        float density = getResources().getDisplayMetrics().density;
        int singleRowHeight = (int) (52 * density);
        int singleRowThreshold = (int) (60 * density);

        int parentWidth = flChipGroupContainer.getWidth();
        if (parentWidth == 0) {
            int screenWidth = getResources().getDisplayMetrics().widthPixels;
            parentWidth = screenWidth - (int) (80 * density);
        }
        cgCategories.measure(
            View.MeasureSpec.makeMeasureSpec(parentWidth, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        );
        int chipGroupHeight = cgCategories.getMeasuredHeight();

        if (chipGroupHeight > singleRowThreshold) {
            btnExpandChips.setVisibility(View.VISIBLE);
            ViewGroup.LayoutParams params = flChipGroupContainer.getLayoutParams();
            if (!isExpanded) {
                params.height = singleRowHeight;
                btnExpandChips.setRotation(180f);
            } else {
                params.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                btnExpandChips.setRotation(0f);
            }
            flChipGroupContainer.setLayoutParams(params);
            
            btnExpandChips.setOnClickListener(v -> {
                ViewGroup.LayoutParams lp = flChipGroupContainer.getLayoutParams();
                if (isExpanded) {
                    lp.height = singleRowHeight;
                    flChipGroupContainer.setLayoutParams(lp);
                    btnExpandChips.animate().rotation(180f).setDuration(250).start();
                    isExpanded = false;
                } else {
                    lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                    flChipGroupContainer.setLayoutParams(lp);
                    btnExpandChips.animate().rotation(0f).setDuration(250).start();
                    isExpanded = true;
                }
            });
        } else {
            btnExpandChips.setVisibility(View.GONE);
            ViewGroup.LayoutParams params = flChipGroupContainer.getLayoutParams();
            params.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            flChipGroupContainer.setLayoutParams(params);
        }
    }
}
