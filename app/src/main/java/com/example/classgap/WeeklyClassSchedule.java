package com.example.classgap;

import android.app.TimePickerDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class WeeklyClassSchedule {
    private static final int BLUE = DashboardSurface.BLUE;
    private static final int WHITE = DashboardSurface.WHITE;
    private final MainActivity activity;
    private final DashboardSurface ui;
    private final SharedPreferences preferences;
    private final DateTimeFormatter clock;
    private List<Entry> timetable;

    WeeklyClassSchedule(MainActivity activity) {
        this.activity = activity;
        ui = new DashboardSurface(activity);
        preferences = weeklyPreferences(activity);
        clock = DateTimeFormatter.ofPattern(
                android.text.format.DateFormat.is24HourFormat(activity) ? "HH:mm" : "h:mm a");
        timetable = readWeeklyClasses(preferences);
    }

    private static SharedPreferences weeklyPreferences(Context context) {
        return context.getSharedPreferences("classgap_weekly_classes", Context.MODE_PRIVATE);
    }

    static List<Entry> readWeeklyClasses(Context context) {
        return readWeeklyClasses(weeklyPreferences(context));
    }

    private static List<Entry> readWeeklyClasses(SharedPreferences preferences) {
        List<Entry> timetable = new ArrayList<>();
        try {
            JSONArray rows = new JSONArray(preferences.getString("subjects", "[]"));
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                timetable.add(new Entry(DayOfWeek.of(row.getInt("day")),
                        row.getString("subject"), row.getInt("start"), row.getInt("end")));
            }
        } catch (JSONException exception) {
            throw new IllegalStateException("Could not load the weekly timetable.", exception);
        }
        return timetable;
    }

    int size() {
        return timetable.size();
    }

    List<CalendarSchedule.Event> eventsFor(LocalDate date, List<CalendarSchedule.Event> dated) {
        return merge(date, dated, timetable);
    }

    static List<CalendarSchedule.Event> merge(LocalDate date,
                                              List<CalendarSchedule.Event> dated,
                                              List<Entry> timetable) {
        List<CalendarSchedule.Event> day = new ArrayList<>();
        for (CalendarSchedule.Event event : dated) {
            if (event.date.equals(date)) day.add(event);
        }
        for (Entry entry : timetable) {
            if (entry.day != date.getDayOfWeek()) continue;
            int duplicate = -1;
            for (int i = 0; i < day.size(); i++) {
                CalendarSchedule.Event event = day.get(i);
                if (event.category.equals("Class") && event.start == entry.start
                        && event.end == entry.end && event.title.equalsIgnoreCase(entry.subject)) {
                    duplicate = i;
                    break;
                }
            }
            CalendarSchedule.Event repeating = new CalendarSchedule.Event("weekly:" + entry.start,
                    entry.subject, "Class", date, entry.start, entry.end, true);
            if (duplicate < 0) day.add(repeating);
            else day.set(duplicate, repeating);
        }
        day.sort(Comparator.comparingInt((CalendarSchedule.Event event) -> event.start)
                .thenComparingInt(event -> event.end));
        return day;
    }

    static List<Entry> validate(List<Entry> rows) {
        List<Entry> sorted = new ArrayList<>(rows);
        sorted.sort(Comparator.comparing((Entry entry) -> entry.day)
                .thenComparingInt(entry -> entry.start));
        Entry previous = null;
        for (Entry entry : sorted) {
            String day = entry.day.getDisplayName(TextStyle.FULL, Locale.getDefault());
            if (entry.subject.trim().isEmpty()) {
                throw new IllegalArgumentException(day + " has a row without a subject name.");
            }
            if (entry.start < 0 || entry.end > 1439 || entry.start >= entry.end) {
                throw new IllegalArgumentException(day + ": end time must be after start time for " + entry.subject + ".");
            }
            if (previous != null && previous.day == entry.day && previous.end > entry.start) {
                throw new IllegalArgumentException(day + ": " + previous.subject + " overlaps " + entry.subject + ".");
            }
            previous = entry;
        }
        return sorted;
    }

    void openEditor(LocalDate fromDate, List<CalendarSchedule.Event> dated, Runnable onSaved) {
        new Editor(fromDate, dated, onSaved).show();
    }

    private void save(List<Entry> entries) {
        JSONArray rows = new JSONArray();
        try {
            for (Entry entry : entries) {
                rows.put(new JSONObject().put("day", entry.day.getValue())
                        .put("subject", entry.subject).put("start", entry.start).put("end", entry.end));
            }
        } catch (JSONException exception) {
            throw new IllegalStateException("Could not save the weekly timetable.", exception);
        }
        preferences.edit().putString("subjects", rows.toString()).apply();
        timetable = entries;
        ClassGapReminders.refresh(activity);
    }

    private final class Editor {
        private final Map<DayOfWeek, List<Draft>> draft = new EnumMap<>(DayOfWeek.class);
        private final LocalDate fromDate;
        private final List<CalendarSchedule.Event> imports = new ArrayList<>();
        private final Runnable onSaved;
        private final LinearLayout dateTabs = ui.row();
        private final LinearLayout content = ui.column();
        private final TextView error = ui.text("", 13, 0xFF854A00, true);
        private final ScrollView scroll = new ScrollView(activity);
        private final HorizontalScrollView scroller = new HorizontalScrollView(activity);
        private DayOfWeek active;
        private AlertDialog dialog;

        Editor(LocalDate fromDate, List<CalendarSchedule.Event> dated, Runnable onSaved) {
            this.fromDate = fromDate;
            this.onSaved = onSaved;
            active = fromDate.getDayOfWeek();
            for (DayOfWeek day : DayOfWeek.values()) draft.put(day, new ArrayList<>());
            for (Entry entry : timetable) draft.get(entry.day).add(new Draft(entry.subject, entry.start, entry.end));
            for (CalendarSchedule.Event event : dated) {
                if (!event.weekly && event.category.equals("Class") && event.date.equals(fromDate)) {
                    imports.add(event);
                }
            }
        }

        void show() {
            LinearLayout form = ui.column();
            form.setPadding(ui.dp(18), ui.dp(5), ui.dp(18), ui.dp(12));
            form.setFocusableInTouchMode(true);
            form.addView(ui.text("Each subject repeats on the weekday you choose.", 13, DashboardSurface.MUTED, false));
            scroller.setHorizontalScrollBarEnabled(false);
            scroller.addView(dateTabs);
            ui.add(form, scroller, 8);
            error.setVisibility(View.GONE);
            error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            ui.add(form, error, 7);
            form.addView(content);
            scroll.addView(form);

            renderDay();
            dialog = new AlertDialog.Builder(activity)
                    .setTitle("Weekly class schedule")
                    .setView(scroll)
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Save timetable", null)
                    .create();
            Window window = dialog.getWindow();
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
            dialog.show();
            // AppCompat disables IME access if the selected weekday starts without an editor.
            window.clearFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> finish());
        }

        private void renderDay() {
            dateTabs.removeAllViews();
            content.removeAllViews();
            for (DayOfWeek day : DayOfWeek.values()) {
                boolean selected = day == active;
                TextView tab = ui.action(day.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                        null, selected ? WHITE : BLUE, selected ? BLUE : 0xFFE9F0FF, () -> {
                            active = day;
                            setError("");
                            renderDay();
                        });
                tab.setSelected(selected);
                tab.setContentDescription(day.getDisplayName(TextStyle.FULL, Locale.getDefault()));
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ui.dp(57), -2);
                params.setMarginEnd(ui.dp(5));
                dateTabs.addView(tab, params);
                if (selected) scroller.post(() -> scroller.smoothScrollTo(tab.getLeft() - ui.dp(10), 0));
            }

            ui.add(content, ui.section(active.getDisplayName(TextStyle.FULL, Locale.getDefault())), 8);
            List<Draft> subjects = draft.get(active);
            if (subjects.isEmpty()) {
                ui.add(content, ui.text("No subjects for this day.", 13, DashboardSurface.MUTED, false), 5);
            }
            for (Draft subject : subjects) addSubjectFields(subject);
            ui.add(content, ui.action("Add subject", "school", BLUE, 0xFFE8EEFF, () -> {
                List<Draft> current = draft.get(active);
                current.add(new Draft("", 8 * 60, 9 * 60));
                setError("");
                renderDay();
                scroll.post(() -> scroll.smoothScrollTo(0, content.getBottom()));
            }), 9);

            boolean hasSourceDay = false;
            for (DayOfWeek day : DayOfWeek.values()) {
                if (day != active && !draft.get(day).isEmpty()) hasSourceDay = true;
            }
            if (hasSourceDay) {
                ui.add(content, ui.action("Copy subjects from another day", null, BLUE, WHITE, this::chooseCopyDay), 6);
            }
            if (active == fromDate.getDayOfWeek() && !imports.isEmpty()) {
                ui.add(content, ui.action("Copy classes from the selected date", null, BLUE, WHITE, () -> {
                    for (CalendarSchedule.Event event : imports) {
                        appendUnique(new Draft(event.title, event.start, event.end));
                    }
                    renderDay();
                }), 6);
            }
        }

        private void addSubjectFields(Draft subject) {
            LinearLayout card = ui.card(8, 0xFFF8FAFF);
            EditText name = new EditText(activity);
            name.setHint("Subject name");
            name.setSingleLine(true);
            name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});
            name.setText(subject.subject);
            name.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence text, int start, int before, int count) {
                    subject.subject = text.toString();
                }
                @Override public void afterTextChanged(Editable text) {}
            });
            card.addView(name, new LinearLayout.LayoutParams(-1, -2));

            LinearLayout timeRow = ui.row();
            addTimeButton(timeRow, subject, true);
            addTimeButton(timeRow, subject, false);
            ui.add(card, timeRow, 5);
            TextView remove = ui.action("Remove subject", null, 0xFF795000, WHITE, () -> {
                draft.get(active).remove(subject);
                setError("");
                renderDay();
            });
            ui.add(card, remove, 4);
            ui.add(content, card, 8);
        }

        private void addTimeButton(LinearLayout row, Draft subject, boolean start) {
            String label = start ? "Start" : "End";
            TextView button = ui.action(timeLabel(label, start ? subject.start : subject.end),
                    null, BLUE, WHITE, () -> {});
            button.setOnClickListener(view -> {
                int minute = start ? subject.start : subject.end;
                new TimePickerDialog(activity, (picker, hour, minutes) -> {
                    int picked = hour * 60 + minutes;
                    if (start) subject.start = picked;
                    else subject.end = picked;
                    button.setText(timeLabel(label, picked));
                }, minute / 60, minute % 60,
                        android.text.format.DateFormat.is24HourFormat(activity)).show();
            });
            ui.half(row, button);
        }

        private String timeLabel(String label, int minute) {
            return label + " " + LocalTime.of(minute / 60, minute % 60).format(clock);
        }

        private void chooseCopyDay() {
            List<DayOfWeek> sources = new ArrayList<>();
            List<String> labels = new ArrayList<>();
            for (DayOfWeek candidate : DayOfWeek.values()) {
                if (candidate != active && !draft.get(candidate).isEmpty()) {
                    sources.add(candidate);
                    labels.add(candidate.getDisplayName(TextStyle.FULL, Locale.getDefault()));
                }
            }
            new AlertDialog.Builder(activity).setTitle("Copy from")
                    .setItems(labels.toArray(new String[0]), (choice, index) -> {
                        for (Draft source : draft.get(sources.get(index))) {
                            appendUnique(new Draft(source.subject, source.start, source.end));
                        }
                        setError("");
                        renderDay();
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        }

        private void appendUnique(Draft item) {
            List<Draft> subjects = draft.get(active);
            for (Draft subject : subjects) {
                if (subject.start == item.start && subject.end == item.end
                        && subject.subject.trim().equalsIgnoreCase(item.subject.trim())) return;
            }
            subjects.add(item);
        }

        private void finish() {
            List<Entry> rows = new ArrayList<>();
            for (DayOfWeek day : DayOfWeek.values()) {
                for (Draft subject : draft.get(day)) {
                    rows.add(new Entry(day, subject.subject.trim(), subject.start, subject.end));
                }
            }
            List<Entry> validated;
            try {
                validated = validate(rows);
            } catch (IllegalArgumentException exception) {
                setError(exception.getMessage());
                scroll.smoothScrollTo(0, 0);
                return;
            }
            save(validated);
            dialog.dismiss();
            onSaved.run();
        }

        private void setError(String message) {
            error.setText(message);
            error.setVisibility(message.isEmpty() ? View.GONE : View.VISIBLE);
        }
    }

    static final class Entry {
        final DayOfWeek day;
        final String subject;
        final int start;
        final int end;

        Entry(DayOfWeek day, String subject, int start, int end) {
            this.day = day;
            this.subject = subject;
            this.start = start;
            this.end = end;
        }
    }

    private static final class Draft {
        String subject;
        int start;
        int end;

        Draft(String subject, int start, int end) {
            this.subject = subject;
            this.start = start;
            this.end = end;
        }
    }
}
