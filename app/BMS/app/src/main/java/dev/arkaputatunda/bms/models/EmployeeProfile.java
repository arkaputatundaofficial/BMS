package dev.arkaputatunda.bms.models;

import com.google.gson.annotations.SerializedName;

public class EmployeeProfile {
    private String id;
    private String email;
    private String role;
    
    @SerializedName("full_name")
    private String fullName;
    
    private String uid;

    @SerializedName("current_schedule")
    private com.google.gson.JsonElement currentSchedule;

    @SerializedName("new_schedule")
    private com.google.gson.JsonElement newSchedule;

    public String getId() { return id; }
    public String getEmail() { return email; }
    public String getRole() { return role; }
    public String getFullName() { return fullName; }
    public String getUid() { return uid; }
    public com.google.gson.JsonElement getCurrentSchedule() { return currentSchedule; }
    public com.google.gson.JsonElement getNewSchedule() { return newSchedule; }

    public void setId(String id) { this.id = id; }
    public void setEmail(String email) { this.email = email; }
    public void setRole(String role) { this.role = role; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public void setUid(String uid) { this.uid = uid; }
    public void setCurrentSchedule(com.google.gson.JsonElement currentSchedule) { this.currentSchedule = currentSchedule; }
    public void setNewSchedule(com.google.gson.JsonElement newSchedule) { this.newSchedule = newSchedule; }
}
