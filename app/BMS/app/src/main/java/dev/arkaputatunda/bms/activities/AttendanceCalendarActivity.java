package dev.arkaputatunda.bms.activities;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.activity.EdgeToEdge;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kizitonwose.calendar.core.CalendarDay;
import com.kizitonwose.calendar.core.CalendarMonth;
import com.kizitonwose.calendar.core.DayPosition;
import com.kizitonwose.calendar.view.CalendarView;
import com.kizitonwose.calendar.view.MonthDayBinder;
import com.kizitonwose.calendar.view.ViewContainer;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import dev.arkaputatunda.bms.ApiClient;
import dev.arkaputatunda.bms.AppApi;
import dev.arkaputatunda.bms.R;
import dev.arkaputatunda.bms.models.AttendanceDayLog;
import dev.arkaputatunda.bms.models.AttendanceHistoryResponse;
import dev.arkaputatunda.bms.models.ScheduleShift;
import kotlin.Unit;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AttendanceCalendarActivity extends AppCompatActivity {

    private static final int BUFFER_MINUTES = 20;

    // Status Colors
    private static final int COLOR_ON_TIME = Color.parseColor("#4CAF50"); // Green
    private static final int COLOR_AMBER = Color.parseColor("#FBC02D");   // Yellow
    private static final int COLOR_RED = Color.parseColor("#E53935");     // Red
    private static final int COLOR_GREY = Color.parseColor("#BDBDBD");    // Default Grey

    private CalendarView calendarView;
    private String targetUserId;
    private LocalDate selectedDate = LocalDate.now();

    private final Map<LocalDate, AttendanceDayLog> logsMap = new HashMap<>();
    private final Map<DayOfWeek, ScheduleShift> scheduleMap = new HashMap<>();

    private YearMonth startMonth;
    private YearMonth endMonth;

    // Detail Panel Views
    private TextView tvSelectedDate;
    private TextView tvScheduledShift;
    private View viewArrivalStatusDot;
    private TextView tvArrivalStatus;
    private TextView tvArrivalTimeDetails;
    private View viewDepartureStatusDot;
    private TextView tvDepartureStatus;
    private TextView tvDepartureTimeDetails;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_attendance_calendar);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.attendanceCalendar), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        MaterialToolbar toolbar = findViewById(R.id.toolbarCalendar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        targetUserId = getIntent().getStringExtra("EXTRA_USER_ID");
        if (targetUserId == null) {
            Toast.makeText(this, "Missing employee reference", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Bind Detail Views
        tvSelectedDate = findViewById(R.id.tvSelectedDate);
        tvScheduledShift = findViewById(R.id.tvScheduledShift);
        viewArrivalStatusDot = findViewById(R.id.viewArrivalStatusDot);
        tvArrivalStatus = findViewById(R.id.tvArrivalStatus);
        tvArrivalTimeDetails = findViewById(R.id.tvArrivalTimeDetails);
        viewDepartureStatusDot = findViewById(R.id.viewDepartureStatusDot);
        tvDepartureStatus = findViewById(R.id.tvDepartureStatus);
        tvDepartureTimeDetails = findViewById(R.id.tvDepartureTimeDetails);

        calendarView = findViewById(R.id.calendarView);

        // Configure date range: January to December of the current year
        YearMonth currentMonth = YearMonth.now();
        startMonth = YearMonth.of(currentMonth.getYear(), 1);
        endMonth = YearMonth.of(currentMonth.getYear(), 12);
        DayOfWeek firstDayOfWeek = DayOfWeek.MONDAY;

        calendarView.setup(startMonth, endMonth, firstDayOfWeek);
        calendarView.scrollToMonth(currentMonth);

        int textColorPrimary = resolveThemeColor(android.R.attr.textColorPrimary);
        int textColorSecondary = resolveThemeColor(android.R.attr.textColorSecondary);

        calendarView.setDayBinder(new MonthDayBinder<DayViewContainer>() {
            @NonNull
            @Override
            public DayViewContainer create(@NonNull View view) {
                return new DayViewContainer(view);
            }

            @Override
            public void bind(@NonNull DayViewContainer container, CalendarDay day) {
                LocalDate date = day.getDate();
                container.textView.setText(String.valueOf(date.getDayOfMonth()));

                // Selection outline styling
                if (date.equals(selectedDate)) {
                    container.llDayCell.setBackgroundResource(R.drawable.bg_calendar_day_selected);
                } else {
                    container.llDayCell.setBackgroundColor(Color.TRANSPARENT);
                }

                if (day.getPosition() == DayPosition.MonthDate) {
                    container.textView.setTextColor(textColorPrimary);

                    // Evaluate arrival and departure dot colors
                    AttendanceDayLog log = logsMap.get(date);
                    ScheduleShift shift = scheduleMap.get(date.getDayOfWeek());

                    int arrivalColor = COLOR_GREY;
                    int departureColor = COLOR_GREY;

                    if (log != null) {
                        arrivalColor = evaluateArrivalDotColor(log, shift);
                        departureColor = evaluateDepartureDotColor(log, shift);
                    }

                    container.viewArrivalDot.setBackgroundTintList(ColorStateList.valueOf(arrivalColor));
                    container.viewDepartureDot.setBackgroundTintList(ColorStateList.valueOf(departureColor));

                    // Click handler
                    container.getView().setOnClickListener(v -> {
                        LocalDate oldDate = selectedDate;
                        selectedDate = date;
                        calendarView.notifyDateChanged(oldDate);
                        calendarView.notifyDateChanged(selectedDate);
                        updateSelectedDayDetails(selectedDate);
                    });
                } else {
                    container.textView.setTextColor(textColorSecondary);
                    container.viewArrivalDot.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#E0E0E0")));
                    container.viewDepartureDot.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#E0E0E0")));
                    container.getView().setOnClickListener(null);
                }
            }
        });

        // Dynamic toolbar title
        calendarView.setMonthScrollListener(calendarMonth -> {
            updateToolbarTitle(calendarMonth.getYearMonth());
            return Unit.INSTANCE;
        });

        // Initialize details panel with default selected date (today)
        updateSelectedDayDetails(selectedDate);

        // Fetch attendance history and schedule from server
        fetchHistory();
    }

    private int resolveThemeColor(int attributeResId) {
        android.util.TypedValue typedValue = new android.util.TypedValue();
        if (getTheme().resolveAttribute(attributeResId, typedValue, true)) {
            if (typedValue.resourceId != 0) {
                return androidx.core.content.ContextCompat.getColor(this, typedValue.resourceId);
            } else {
                return typedValue.data;
            }
        }
        return Color.BLACK;
    }

    private void updateToolbarTitle(YearMonth month) {
        String titleName = month.getMonth().getDisplayName(TextStyle.FULL, Locale.getDefault()) + " " + month.getYear();
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(titleName);
        }
    }

    private YearMonth findFirstVisibleMonth() {
        CalendarMonth firstVisible = calendarView.findFirstVisibleMonth();
        return firstVisible != null ? firstVisible.getYearMonth() : null;
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_calendar, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_prev_month) {
            YearMonth visible = findFirstVisibleMonth();
            if (visible != null && visible.isAfter(startMonth)) {
                calendarView.smoothScrollToMonth(visible.minusMonths(1));
            }
            return true;
        } else if (id == R.id.action_next_month) {
            YearMonth visible = findFirstVisibleMonth();
            if (visible != null && visible.isBefore(endMonth)) {
                calendarView.smoothScrollToMonth(visible.plusMonths(1));
            }
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void fetchHistory() {
        AppApi api = ApiClient.getClient(this).create(AppApi.class);
        api.getAttendanceHistory(targetUserId).enqueue(new Callback<AttendanceHistoryResponse>() {
            @Override
            public void onResponse(Call<AttendanceHistoryResponse> call, Response<AttendanceHistoryResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    AttendanceHistoryResponse body = response.body();

                    // Parse schedule
                    parseScheduleJson(body.getCurrentSchedule());

                    // Parse logs
                    logsMap.clear();
                    DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
                    for (AttendanceDayLog log : body.getLogs()) {
                        if (log.getDate() != null) {
                            try {
                                LocalDate date = LocalDate.parse(log.getDate(), formatter);
                                logsMap.put(date, log);
                            } catch (Exception e) {
                                // Try parsing from arrived_at if date parsing failed
                                ZonedDateTime zdt = parseIsoTimestamp(log.getArrivedAt());
                                if (zdt != null) {
                                    logsMap.put(zdt.toLocalDate(), log);
                                }
                            }
                        }
                    }

                    calendarView.notifyCalendarChanged();
                    updateSelectedDayDetails(selectedDate);
                } else {
                    Toast.makeText(AttendanceCalendarActivity.this, "Failed to load history", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<AttendanceHistoryResponse> call, Throwable t) {
                Toast.makeText(AttendanceCalendarActivity.this, "Network error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void parseScheduleJson(JsonElement scheduleJson) {
        scheduleMap.clear();
        if (scheduleJson == null || !scheduleJson.isJsonArray()) return;

        JsonArray array = scheduleJson.getAsJsonArray();
        for (int i = 0; i < array.size(); i++) {
            if (!array.get(i).isJsonObject()) continue;
            JsonObject obj = array.get(i).getAsJsonObject();
            String dayStr = obj.has("day") && !obj.get("day").isJsonNull() ? obj.get("day").getAsString().trim() : "";
            String start = obj.has("start_time") && !obj.get("start_time").isJsonNull() ? obj.get("start_time").getAsString() : "";
            String end = obj.has("end_time") && !obj.get("end_time").isJsonNull() ? obj.get("end_time").getAsString() : "";
            String label = obj.has("label") && !obj.get("label").isJsonNull() ? obj.get("label").getAsString() : "";

            try {
                DayOfWeek dow = DayOfWeek.valueOf(dayStr.toUpperCase(Locale.US));
                scheduleMap.put(dow, new ScheduleShift(dayStr, start, end, label));
            } catch (Exception ignored) {}
        }
    }

    // =========================================================================
    // Evaluation Logic (Dual Indicator Dots & 20-Minute Buffer)
    // =========================================================================

    /**
     * Evaluates arrival dot color:
     * - Green: on time (within +-20m of scheduled start)
     * - Yellow: early arrival (> 20m before scheduled start)
     * - Red: late arrival (> 20m after scheduled start)
     * - Grey: no arrival log / rest day
     */
    private int evaluateArrivalDotColor(AttendanceDayLog log, ScheduleShift shift) {
        if (log.getArrivedAt() == null || log.getArrivedAt().isEmpty()) {
            return COLOR_GREY;
        }

        ZonedDateTime zdt = parseIsoTimestamp(log.getArrivedAt());
        if (zdt == null) return COLOR_GREY;

        if (shift == null || shift.getStartTime() == null || shift.getStartTime().isEmpty()) {
            // No scheduled shift on this day, but attended -> on time (green)
            return COLOR_ON_TIME;
        }

        int shiftStartMin = parseTimeToMinutes(shift.getStartTime());
        int actualArrMin = zdt.getHour() * 60 + zdt.getMinute();
        int diff = actualArrMin - shiftStartMin;

        if (diff < -BUFFER_MINUTES) {
            return COLOR_AMBER; // Early arrival
        } else if (diff <= BUFFER_MINUTES) {
            return COLOR_ON_TIME; // On time
        } else {
            return COLOR_RED; // Late arrival
        }
    }

    /**
     * Evaluates departure dot color:
     * - Green: on time (within +-20m of scheduled end)
     * - Yellow: late departure (> 20m after scheduled end)
     * - Red: early departure (> 20m before scheduled end)
     * - Grey: no departure log
     */
    private int evaluateDepartureDotColor(AttendanceDayLog log, ScheduleShift shift) {
        if (log.getDepartedAt() == null || log.getDepartedAt().isEmpty()) {
            return COLOR_GREY;
        }

        ZonedDateTime zdt = parseIsoTimestamp(log.getDepartedAt());
        if (zdt == null) return COLOR_GREY;

        if (shift == null || shift.getEndTime() == null || shift.getEndTime().isEmpty()) {
            // No scheduled shift on this day, but attended -> on time (green)
            return COLOR_ON_TIME;
        }

        int shiftEndMin = parseTimeToMinutes(shift.getEndTime());
        int actualDepMin = zdt.getHour() * 60 + zdt.getMinute();
        int diff = actualDepMin - shiftEndMin;

        if (diff < -BUFFER_MINUTES) {
            return COLOR_RED; // Early departure
        } else if (diff <= BUFFER_MINUTES) {
            return COLOR_ON_TIME; // On time
        } else {
            return COLOR_AMBER; // Late departure
        }
    }

    // =========================================================================
    // Detail Inspection Panel Updater
    // =========================================================================

    private void updateSelectedDayDetails(LocalDate date) {
        DateTimeFormatter fullDateFmt = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.getDefault());
        tvSelectedDate.setText(date.format(fullDateFmt));

        ScheduleShift shift = scheduleMap.get(date.getDayOfWeek());
        if (shift != null && shift.getStartTime() != null && shift.getEndTime() != null) {
            String labelStr = shift.getLabel() != null && !shift.getLabel().isEmpty() ? " (" + shift.getLabel() + ")" : "";
            tvScheduledShift.setText("Scheduled Shift: " + shift.getStartTime() + " – " + shift.getEndTime() + labelStr);
            tvScheduledShift.setTextColor(resolveThemeColor(android.R.attr.colorPrimary));
        } else {
            tvScheduledShift.setText("Scheduled Shift: None (Rest Day / Off Day)");
            tvScheduledShift.setTextColor(Color.parseColor("#757575"));
        }

        AttendanceDayLog log = logsMap.get(date);
        DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("hh:mm a", Locale.getDefault());

        // 1. Update Arrival Row
        if (log != null && log.getArrivedAt() != null && !log.getArrivedAt().isEmpty()) {
            ZonedDateTime arrZdt = parseIsoTimestamp(log.getArrivedAt());
            if (arrZdt != null) {
                String formattedTime = arrZdt.format(timeFmt);

                if (shift != null && shift.getStartTime() != null && !shift.getStartTime().isEmpty()) {
                    int shiftStartMin = parseTimeToMinutes(shift.getStartTime());
                    int actualArrMin = arrZdt.getHour() * 60 + arrZdt.getMinute();
                    int diff = actualArrMin - shiftStartMin;

                    if (diff < -BUFFER_MINUTES) {
                        int earlyMins = Math.abs(diff);
                        viewArrivalStatusDot.setBackgroundTintList(ColorStateList.valueOf(COLOR_AMBER));
                        tvArrivalStatus.setText("Early by " + formatMinutesSpan(earlyMins));
                        tvArrivalStatus.setTextColor(COLOR_AMBER);
                        tvArrivalTimeDetails.setText("Logged in early at " + formattedTime);
                    } else if (diff <= BUFFER_MINUTES) {
                        viewArrivalStatusDot.setBackgroundTintList(ColorStateList.valueOf(COLOR_ON_TIME));
                        tvArrivalStatus.setText("On Time");
                        tvArrivalStatus.setTextColor(COLOR_ON_TIME);
                        tvArrivalTimeDetails.setText("Logged in at " + formattedTime);
                    } else {
                        viewArrivalStatusDot.setBackgroundTintList(ColorStateList.valueOf(COLOR_RED));
                        tvArrivalStatus.setText("Late by " + formatMinutesSpan(diff));
                        tvArrivalStatus.setTextColor(COLOR_RED);
                        tvArrivalTimeDetails.setText("Logged in late at " + formattedTime);
                    }
                } else {
                    viewArrivalStatusDot.setBackgroundTintList(ColorStateList.valueOf(COLOR_ON_TIME));
                    tvArrivalStatus.setText("Attended (Off Day)");
                    tvArrivalStatus.setTextColor(COLOR_ON_TIME);
                    tvArrivalTimeDetails.setText("Logged in at " + formattedTime);
                }
            } else {
                setArrivalEmptyState();
            }
        } else {
            setArrivalEmptyState();
        }

        // 2. Update Departure Row
        if (log != null && log.getDepartedAt() != null && !log.getDepartedAt().isEmpty()) {
            ZonedDateTime depZdt = parseIsoTimestamp(log.getDepartedAt());
            if (depZdt != null) {
                String formattedTime = depZdt.format(timeFmt);

                if (shift != null && shift.getEndTime() != null && !shift.getEndTime().isEmpty()) {
                    int shiftEndMin = parseTimeToMinutes(shift.getEndTime());
                    int actualDepMin = depZdt.getHour() * 60 + depZdt.getMinute();
                    int diff = actualDepMin - shiftEndMin;

                    if (diff < -BUFFER_MINUTES) {
                        int earlyMins = Math.abs(diff);
                        viewDepartureStatusDot.setBackgroundTintList(ColorStateList.valueOf(COLOR_RED));
                        tvDepartureStatus.setText("Early by " + formatMinutesSpan(earlyMins));
                        tvDepartureStatus.setTextColor(COLOR_RED);
                        tvDepartureTimeDetails.setText("Logged out early at " + formattedTime);
                    } else if (diff <= BUFFER_MINUTES) {
                        viewDepartureStatusDot.setBackgroundTintList(ColorStateList.valueOf(COLOR_ON_TIME));
                        tvDepartureStatus.setText("On Time");
                        tvDepartureStatus.setTextColor(COLOR_ON_TIME);
                        tvDepartureTimeDetails.setText("Logged out at " + formattedTime);
                    } else {
                        viewDepartureStatusDot.setBackgroundTintList(ColorStateList.valueOf(COLOR_AMBER));
                        tvDepartureStatus.setText("Late by " + formatMinutesSpan(diff));
                        tvDepartureStatus.setTextColor(COLOR_AMBER);
                        tvDepartureTimeDetails.setText("Logged out late at " + formattedTime);
                    }
                } else {
                    viewDepartureStatusDot.setBackgroundTintList(ColorStateList.valueOf(COLOR_ON_TIME));
                    tvDepartureStatus.setText("Attended (Off Day)");
                    tvDepartureStatus.setTextColor(COLOR_ON_TIME);
                    tvDepartureTimeDetails.setText("Logged out at " + formattedTime);
                }
            } else {
                setDepartureEmptyState(log != null && log.getArrivedAt() != null);
            }
        } else {
            setDepartureEmptyState(log != null && log.getArrivedAt() != null);
        }
    }

    private void setArrivalEmptyState() {
        viewArrivalStatusDot.setBackgroundTintList(ColorStateList.valueOf(COLOR_GREY));
        tvArrivalStatus.setText("No Record");
        tvArrivalStatus.setTextColor(COLOR_GREY);
        tvArrivalTimeDetails.setText("No check-in recorded for this day");
    }

    private void setDepartureEmptyState(boolean hasArrival) {
        viewDepartureStatusDot.setBackgroundTintList(ColorStateList.valueOf(COLOR_GREY));
        if (hasArrival) {
            tvDepartureStatus.setText("Checked In (Active)");
            tvDepartureStatus.setTextColor(COLOR_AMBER);
            tvDepartureTimeDetails.setText("User is currently checked in; departure not yet logged");
        } else {
            tvDepartureStatus.setText("No Record");
            tvDepartureStatus.setTextColor(COLOR_GREY);
            tvDepartureTimeDetails.setText("No check-out recorded for this day");
        }
    }

    // Helper to format minutes into e.g. "25 mins", "1 hr", "1 hr 20 mins"
    private String formatMinutesSpan(int mins) {
        if (mins < 60) {
            return mins + (mins == 1 ? " min" : " mins");
        }
        int hrs = mins / 60;
        int rem = mins % 60;
        if (rem == 0) {
            return hrs + (hrs == 1 ? " hr" : " hrs");
        }
        return hrs + (hrs == 1 ? " hr " : " hrs ") + rem + (rem == 1 ? " min" : " mins");
    }

    private int parseTimeToMinutes(String timeStr) {
        try {
            String[] parts = timeStr.trim().split(":");
            int h = Integer.parseInt(parts[0]);
            int m = Integer.parseInt(parts[1]);
            return h * 60 + m;
        } catch (Exception e) {
            return 9 * 60; // default 09:00
        }
    }

    private ZonedDateTime parseIsoTimestamp(String isoStr) {
        if (isoStr == null || isoStr.isEmpty()) return null;
        try {
            return OffsetDateTime.parse(isoStr).atZoneSameInstant(ZoneId.systemDefault());
        } catch (Exception e1) {
            try {
                return java.time.Instant.parse(isoStr).atZone(ZoneId.systemDefault());
            } catch (Exception e2) {
                return null;
            }
        }
    }

    // DayViewContainer inner class
    static class DayViewContainer extends ViewContainer {
        final TextView textView;
        final View viewArrivalDot;
        final View viewDepartureDot;
        final View llDayCell;

        public DayViewContainer(View view) {
            super(view);
            textView = view.findViewById(R.id.calendarDayText);
            viewArrivalDot = view.findViewById(R.id.viewArrivalDot);
            viewDepartureDot = view.findViewById(R.id.viewDepartureDot);
            llDayCell = view.findViewById(R.id.llDayCell);
        }
    }
}
