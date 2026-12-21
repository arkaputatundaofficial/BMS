package dev.arkaputatunda.bms.models;

public class AuthResponse {
    private User user;
    private Session session;

    public User getUser() { return user; }
    public Session getSession() { return session; }

    public static class User {
        private String id;
        private String email;
        private String role;

        @com.google.gson.annotations.SerializedName("full_name")
        private String fullName;

        private String password;

        public String getId() { return id; }
        public String getEmail() { return email; }
        public String getRole() { return role; }
        public String getFullName() { return fullName; }
        public String getPassword() { return password; }
    }

    public static class Session {
        private String access_token;
        private String refresh_token;

        public String getAccessToken() { return access_token; }
        public String getRefreshToken() { return refresh_token; }
    }
}
