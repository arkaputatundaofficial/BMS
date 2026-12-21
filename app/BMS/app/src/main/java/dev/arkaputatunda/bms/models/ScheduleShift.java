package dev.arkaputatunda.bms.models;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

public class ScheduleShift implements Serializable {
    private String day;

    @SerializedName("start_time")
    private String startTime;

    @SerializedName("end_time")
    private String endTime;

    private String label;

    public ScheduleShift() {}

    public ScheduleShift(String day, String startTime, String endTime, String label) {
        this.day = day;
        this.startTime = startTime;
        this.endTime = endTime;
        this.label = label;
    }

    public String getDay() {
        return day;
    }

    public void setDay(String day) {
        this.day = day;
    }

    public String getStartTime() {
        return startTime;
    }

    public void setStartTime(String startTime) {
        this.startTime = startTime;
    }

    public String getEndTime() {
        return endTime;
    }

    public void setEndTime(String endTime) {
        this.endTime = endTime;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }
}
