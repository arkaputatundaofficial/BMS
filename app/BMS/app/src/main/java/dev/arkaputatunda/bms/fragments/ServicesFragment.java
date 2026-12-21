package dev.arkaputatunda.bms.fragments;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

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
import dev.arkaputatunda.bms.adapters.ServiceAdapter;
import dev.arkaputatunda.bms.models.PaginatedResult;
import dev.arkaputatunda.bms.models.Service;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ServicesFragment extends Fragment {

    private ServiceAdapter adapter;
    private TextView emptyView;
    private TextView tvPaginationInfo;
    private View pageScrollView;
    private LinearLayout llPageContainer;
    private ProgressBar progressBar;
    private RecyclerView recyclerView;
    private LinearLayout llInteractableContent, llReloadableContent, llPaginationContainer;
    private androidx.core.widget.NestedScrollView nestedScrollView;
    private com.google.android.material.textfield.TextInputEditText etSearch;

    private int currentPage = 0;
    private int preSearchPage = 0;
    private String currentSearchQuery = "";
    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable searchRunnable;
    private int paginationWindowIndex = 0;
    private int pageSize = 8;
    private int totalItems = 0;
    private final List<Service> currentServices = new ArrayList<>();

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
        progressBar = view.findViewById(R.id.progressBar);
        etSearch = view.findViewById(R.id.etSearch);
        llInteractableContent = view.findViewById(R.id.llInteractableContent);
        llReloadableContent = view.findViewById(R.id.llReloadableContent);
        llPaginationContainer = view.findViewById(R.id.llPaginationContainer);
        nestedScrollView = view.findViewById(R.id.nestedScrollView);
        SessionManager sessionManager = new SessionManager(requireContext());
        pageSize = sessionManager.getPageSize();
        boolean isAdmin = sessionManager.isAdmin();

        TextView tvChangePageSize = view.findViewById(R.id.tvChangePageSize);
        if (tvChangePageSize != null) {
            tvChangePageSize.setPaintFlags(tvChangePageSize.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
            tvChangePageSize.setOnClickListener(v -> {
                android.content.Intent intent = new android.content.Intent(requireContext(), dev.arkaputatunda.bms.activities.SettingsActivity.class);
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

        emptyView.setText(R.string.empty_services);

        adapter = new ServiceAdapter();
        adapter.setAdmin(isAdmin);
        adapter.setOnServiceClickListener(service ->
                ItemBottomSheet.newInstanceForService(ItemBottomSheet.MODE_VIEW, service)
                        .show(getParentFragmentManager(), "service_detail"));

        adapter.setOnServiceActionListener(new ServiceAdapter.OnServiceActionListener() {
            @Override
            public void onEdit(Service service) {
                if (!isAdmin) {
                    Toast.makeText(getContext(), "Admin access required", Toast.LENGTH_SHORT).show();
                    return;
                }
                ItemBottomSheet.newInstanceForService(ItemBottomSheet.MODE_EDIT, service)
                        .show(getParentFragmentManager(), "edit_service");
            }

            @Override
            public void onDelete(Service service) {
                if (!isAdmin) {
                    Toast.makeText(getContext(), "Admin access required", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (getActivity() instanceof CatalogueActivity) {
                    ((CatalogueActivity) getActivity()).deleteService(service);
                }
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

        AppApi api = ApiClient.getClient(getContext()).create(AppApi.class);
        api.getServicesPaged(currentPage + 1, currentSearchQuery, pageSize).enqueue(new Callback<PaginatedResult<Service>>() {
            @Override
            public void onResponse(Call<PaginatedResult<Service>> call, Response<PaginatedResult<Service>> response) {
                if (getContext() == null) return;
                
                if (response.isSuccessful() && response.body() != null) {
                    PaginatedResult<Service> result = response.body();
                    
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
                    currentServices.clear();
                    currentServices.addAll(result.getData());
                    
                    adapter.setServices(currentServices);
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
                    CatalogueActivity.showDialog(getContext(), "Failed to load services", response.message());
                }
            }

            @Override
            public void onFailure(Call<PaginatedResult<Service>> call, Throwable t) {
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
        if (currentServices.isEmpty()) {
            emptyView.setVisibility(View.VISIBLE);
            if (llPaginationContainer != null) {
                llPaginationContainer.setVisibility(View.GONE);
            }
            pageScrollView.setVisibility(View.GONE);
            return;
        }

        emptyView.setVisibility(View.GONE);
        if (llPaginationContainer != null) {
            llPaginationContainer.setVisibility(View.VISIBLE);
        }
        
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
                    btnPage.setOnClickListener(v -> loadData(pageToLoad));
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
}
