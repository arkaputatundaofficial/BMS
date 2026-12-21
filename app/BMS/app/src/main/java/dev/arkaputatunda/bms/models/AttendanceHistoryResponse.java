package dev.arkaputatunda.bms.models;

import com.google.gson.JsonElement;
import com.google.gson.annotations.SerializedName;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class AttendanceHistoryResponse implements Serializable {

    @SerializedName("current_schedule")
    private JsonElement currentSchedule;

    @SerializedName("logs")
    private List<AttendanceDayLog> logs = new ArrayList<>();

    public AttendanceHistoryResponse() {}

    public JsonElement getCurrentSchedule() {
        return currentSchedule;
    }

    public void setCurrentSchedule(JsonElement currentSchedule) {
        this.currentSchedule = currentSchedule;
    }

    public List<AttendanceDayLog> getLogs() {
        return logs != null ? logs : new ArrayList<>();
    }

    public void setLogs(List<AttendanceDayLog> logs) {
        this.logs = logs;
    }
}
