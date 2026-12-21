package dev.arkaputatunda.bms;

import android.content.Context;
import android.content.SharedPreferences;

public class SessionManager {

    private static final String PREF_NAME = "BMSSession";
    private static final String KEY_ROLE = "role";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_NAME = "full_name";
    private static final String KEY_PASSWORD = "password";

    private final SharedPreferences pref;
    private final SharedPreferences.Editor editor;

    public SessionManager(Context context) {
        pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        editor = pref.edit();
    }

    public void createLoginSession(String role, String userId, String email, String fullName, String password) {
        editor.putString(KEY_ROLE, role);
        editor.putString(KEY_USER_ID, userId);
        editor.putString(KEY_EMAIL, email);
        editor.putString(KEY_NAME, fullName);
        editor.putString(KEY_PASSWORD, password);
        editor.apply();
    }

    public String getFullName() {
        return pref.getString(KEY_NAME, null);
    }

    public void setFullName(String fullName) {
        editor.putString(KEY_NAME, fullName).apply();
    }

    public void setEmail(String email) {
        editor.putString(KEY_EMAIL, email).apply();
    }

    public String getPassword() {
        return pref.getString(KEY_PASSWORD, null);
    }

    public void setPassword(String password) {
        editor.putString(KEY_PASSWORD, password).apply();
    }

    public String getRole() {
        return pref.getString(KEY_ROLE, null);
    }
    
    public String getUserId() {
        return pref.getString(KEY_USER_ID, null);
    }

    public String getEmail() {
        return pref.getString(KEY_EMAIL, null);
    }

    public boolean isLoggedIn() {
        return getUserId() != null;
    }

    public boolean isAdmin() {
        return "admin".equals(getRole());
    }

    public void logout() {
        editor.clear();
        editor.apply();
    }

    public int getPageSize() {
        return pref.getInt("page_size", 8);
    }

    public void setPageSize(int pageSize) {
        editor.putInt("page_size", pageSize).apply();
    }
}
