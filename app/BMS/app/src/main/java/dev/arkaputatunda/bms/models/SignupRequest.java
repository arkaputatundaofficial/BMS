package dev.arkaputatunda.bms.models;

public class SignupRequest {
    private String email;
    private String password;
    private String full_name;
    private String role;

    public SignupRequest(String email, String password, String full_name, String role) {
        this.email = email;
        this.password = password;
        this.full_name = full_name;
        this.role = role;
    }
}
