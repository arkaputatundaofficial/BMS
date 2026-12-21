package dev.arkaputatunda.bms;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.arkaputatunda.bms.models.AuthResponse;
import dev.arkaputatunda.bms.models.InvoiceRequest;
import dev.arkaputatunda.bms.models.LoginRequest;
import dev.arkaputatunda.bms.models.MessageResponse;
import dev.arkaputatunda.bms.models.PaginatedResult;
import dev.arkaputatunda.bms.models.Product;
import dev.arkaputatunda.bms.models.Service;
import dev.arkaputatunda.bms.models.SignupRequest;
import dev.arkaputatunda.bms.models.ForgotPasswordRequest;
import dev.arkaputatunda.bms.models.ResetPasswordRequest;
import okhttp3.ResponseBody;
import okhttp3.MultipartBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface AppApi {
    // --- AUTH ---
    @POST("api/auth/login")
    Call<AuthResponse> login(@Body LoginRequest request);

    @POST("api/auth/signup")
    Call<MessageResponse> signup(@Body SignupRequest request);

    @POST("api/auth/forgot-password")
    Call<MessageResponse> forgotPassword(@Body ForgotPasswordRequest request);

    @POST("api/auth/reset-password")
    Call<MessageResponse> resetPassword(@Body ResetPasswordRequest request);

    @DELETE("api/auth/account")
    Call<MessageResponse> deleteAccount();

    @GET("api/auth/profile")
    Call<JsonObject> getProfile(@Query("id") String id);

    @PUT("api/auth/profile")
    Call<JsonObject> updateProfile(@Body JsonObject body);

    @GET("api/attendance/employees")
    Call<java.util.List<dev.arkaputatunda.bms.models.EmployeeProfile>> getEmployees();

    @GET("api/attendance/user/{userId}/week")
    Call<java.util.List<String>> getWeeklyAttendance(@Path("userId") String userId);

    @GET("api/attendance/user/{userId}/history")
    Call<dev.arkaputatunda.bms.models.AttendanceHistoryResponse> getAttendanceHistory(@Path("userId") String userId);

    // --- SCHEDULE MANAGEMENT ---
    @PUT("api/attendance/schedule/{userId}")
    Call<JsonObject> updateSchedule(@Path("userId") String userId, @Body JsonObject body);

    @POST("api/attendance/schedule/approve")
    Call<JsonObject> approveSchedule();

    @POST("api/attendance/schedule/reject")
    Call<JsonObject> rejectSchedule();

    // --- FINGERPRINTS ---
    @GET("api/attendance/fingerprints")
    Call<java.util.List<dev.arkaputatunda.bms.models.Fingerprint>> getFingerprints();

    @POST("api/attendance/fingerprints")
    Call<JsonObject> registerFingerprint(@Body JsonObject body);

    @PUT("api/attendance/fingerprints/{id}/rename")
    Call<JsonObject> renameFingerprint(@Path("id") String id, @Body JsonObject body);

    @DELETE("api/attendance/fingerprints/{id}")
    Call<JsonObject> deleteFingerprint(@Path("id") String id);

    // --- BILLING ---
    @POST("api/billing/invoices")
    Call<JsonObject> createInvoice(@Body InvoiceRequest request);

    @GET("api/billing/customers/id/{id}")
    Call<JsonObject> getCustomer(@Path("id") String id);

    // --- CATALOGUE : PRODUCTS ---
    @GET("api/catalogue/products")
    Call<PaginatedResult<Product>> getProducts(
            @Query("page") int page,
            @Query("search") String search,
            @Query("for_sale") Boolean forSale
    );

    @GET("api/catalogue/products")
    Call<PaginatedResult<Product>> getProductsPaged(
            @Query("page") int page,
            @Query("search") String search,
            @Query("for_sale") Boolean forSale,
            @Query("pageSize") Integer pageSize
    );

    @GET("api/catalogue/products")
    Call<PaginatedResult<Product>> getProductsInCategoryPaged(
            @Query("page") int page,
            @Query("search") String search,
            @Query("for_sale") Boolean forSale,
            @Query("category") String category,
            @Query("pageSize") Integer pageSize
    );

    @POST("api/catalogue/products/categories/import")
    Call<MessageResponse> importCategories(@Body JsonArray body);

    @POST("api/catalogue/products/generate-sku")
    Call<JsonObject> generateSku(@Body JsonObject body);

    @POST("api/catalogue/products")
    Call<Product> createProduct(@Body Product product);

    @PUT("api/catalogue/products/{id}")
    Call<Product> updateProduct(@Path("id") long id, @Body Product product);

    @DELETE("api/catalogue/products/{id}")
    Call<MessageResponse> deleteProduct(@Path("id") long id);

    @PATCH("api/catalogue/products/{id}/stock")
    Call<MessageResponse> updateStock(@Path("id") long id, @Body JsonObject body);

    // --- CATALOGUE : SERVICES ---
    @GET("api/catalogue/services")
    Call<PaginatedResult<Service>> getServices(@Query("page") int page, @Query("search") String search);

    @GET("api/catalogue/services")
    Call<PaginatedResult<Service>> getServicesPaged(
            @Query("page") int page,
            @Query("search") String search,
            @Query("pageSize") Integer pageSize
    );

    @POST("api/catalogue/services")
    Call<Service> createService(@Body Service service);

    @PUT("api/catalogue/services/{id}")
    Call<Service> updateService(@Path("id") long id, @Body Service service);

    @DELETE("api/catalogue/services/{id}")
    Call<MessageResponse> deleteService(@Path("id") long id);

    @DELETE("api/catalogue/products")
    Call<MessageResponse> deleteAllProducts();

    @DELETE("api/catalogue/services")
    Call<MessageResponse> deleteAllServices();

    @GET("api/catalogue/products")
    Call<PaginatedResult<Product>> getAllProducts(@Query("all") boolean all);

    @GET("api/catalogue/services")
    Call<PaginatedResult<Service>> getAllServices(@Query("all") boolean all);

    @GET("api/catalogue/products/categories")
    Call<java.util.List<String>> getCategories();

    @retrofit2.http.Multipart
    @POST("api/catalogue/products/parse-file")
    Call<JsonObject> parseFile(@retrofit2.http.Part MultipartBody.Part file);

    @POST("api/billing/export")
    Call<ResponseBody> exportData(@Body JsonObject body);

    // --- CUSTOMERS CRUD & CONFIG ---
    @GET("api/billing/config")
    Call<JsonObject> getBillingConfig();

    @PUT("api/billing/config")
    Call<JsonObject> updateBillingConfig(@Body JsonObject body);

    @GET("api/billing/customers")
    Call<java.util.List<dev.arkaputatunda.bms.models.Customer>> getCustomers();

    @GET("api/billing/customers/search")
    Call<java.util.List<dev.arkaputatunda.bms.models.Customer>> searchCustomers(@Query("q") String query);

    @POST("api/billing/customers")
    Call<dev.arkaputatunda.bms.models.Customer> createCustomer(@Body dev.arkaputatunda.bms.models.Customer customer);

    @PUT("api/billing/customers/{id}")
    Call<dev.arkaputatunda.bms.models.Customer> updateCustomer(@Path("id") String id, @Body dev.arkaputatunda.bms.models.Customer customer);

    @DELETE("api/billing/customers/{id}")
    Call<dev.arkaputatunda.bms.models.MessageResponse> deleteCustomer(@Path("id") String id);
}
