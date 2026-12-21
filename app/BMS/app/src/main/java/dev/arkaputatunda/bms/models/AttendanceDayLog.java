package dev.arkaputatunda.bms.models;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

public class AttendanceDayLog implements Serializable {
    private String id;
    private String date;

    @SerializedName("arrived_at")
    private String arrivedAt;

    @SerializedName("departed_at")
    private String departedAt;

    private Boolean present;

    public AttendanceDayLog() {}

    public AttendanceDayLog(String date, String arrivedAt, String departedAt, Boolean present) {
        this.date = date;
        this.arrivedAt = arrivedAt;
        this.departedAt = departedAt;
        this.present = present;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public String getArrivedAt() {
        return arrivedAt;
    }

    public void setArrivedAt(String arrivedAt) {
        this.arrivedAt = arrivedAt;
    }

    public String getDepartedAt() {
        return departedAt;
    }

    public void setDepartedAt(String departedAt) {
        this.departedAt = departedAt;
    }

    public Boolean getPresent() {
        return present;
    }

    public void setPresent(Boolean present) {
        this.present = present;
    }
}
