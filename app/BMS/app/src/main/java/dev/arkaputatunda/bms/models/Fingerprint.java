package dev.arkaputatunda.bms.models;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

public class Fingerprint implements Serializable {
    private String id;
    private String name;

    @SerializedName("profile_id")
    private String profileId;

    @SerializedName("created_at")
    private String createdAt;

    @SerializedName("updated_at")
    private String updatedAt;

    public Fingerprint() {}

    public Fingerprint(String id, String name, String profileId) {
        this.id = id;
        this.name = name;
        this.profileId = profileId;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getProfileId() {
        return profileId;
    }

    public void setProfileId(String profileId) {
        this.profileId = profileId;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(String updatedAt) {
        this.updatedAt = updatedAt;
    }
}
