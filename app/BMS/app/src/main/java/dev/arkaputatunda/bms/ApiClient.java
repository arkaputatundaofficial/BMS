package dev.arkaputatunda.bms;

import android.content.Context;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class ApiClient {
    public static String BASE_URL = "https://saloon-bms-server.vercel.app/";
    // run this adb command to reverse connect mobile with server in LAN connection: adb reverse tcp:8080 tcp:8080
    private static Retrofit retrofit = null;

    public static Retrofit getClient(Context context) {
        if (retrofit == null) {
            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.setLevel(HttpLoggingInterceptor.Level.BODY);

            SessionManager sessionManager = new SessionManager(context.getApplicationContext());

            OkHttpClient client = new OkHttpClient.Builder()
                    .addInterceptor(logging)
                    .addInterceptor(chain -> {
                        Request original = chain.request();
                        Request.Builder requestBuilder = original.newBuilder();
                        
                        String userId = sessionManager.getUserId();
                        if (userId != null) {
                            requestBuilder.header("X-User-Id", userId);
                        }
                        
                        requestBuilder.method(original.method(), original.body());
                        return chain.proceed(requestBuilder.build());
                    })
                    .build();

            com.google.gson.Gson gson = new com.google.gson.GsonBuilder()
                    .serializeNulls()
                    .create();

            retrofit = new Retrofit.Builder()
                    .baseUrl(BASE_URL)
                    .addConverterFactory(GsonConverterFactory.create(gson))
                    .client(client)
                    .build();
        }
        return retrofit;
    }
}
