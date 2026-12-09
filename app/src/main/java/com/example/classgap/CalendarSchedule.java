package com.example.classgap;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.text.InputFilter;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Chronometer;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

final class CalendarSchedule {
    private static final int INK = 0xFF152651;
    private static final int BLUE = 0xFF244BD7;
    private static final String[] CATEGORIES = {"Class", "Work", "Task"};
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM);

    private final MainActivity activity;
    private final DashboardSurface ui;
    private final PlannerSettings settings;
    private final WeeklyClassSchedule weekly;
    private final SharedPreferences preferences;
    private final List<Event> events = new ArrayList<>();
    private final Set<String> inactiveOccurrences;
    private final ScrollView screen;
    private final LinearLayout content;
    private final LinearLayout availability;
    private Consumer<ZonedDateTime> gapDialogRefresh;
    private final DateTimeFormatter timeFormat;
    private LocalDate selectedDate = LocalDate.now();

    CalendarSchedule(MainActivity activity, PlannerSettings settings) {
        this.activity = activity;
        ui = new DashboardSurface(activity);
        this.settings = settings;
        weekly = new WeeklyClassSchedule(activity);
        preferences = calendarPreferences(activity);
        timeFormat = DateTimeFormatter.ofPattern(
                android.text.format.DateFormat.is24HourFormat(activity) ? "HH:mm" : "h:mm a"
        );
        inactiveOccurrences = new HashSet<>(readInactiveOccurrences(preferences));
        loadEvents();

        screen = new ScrollView(activity) {
            @Override protected void onVisibilityChanged(View changedView, int visibility) {
                super.onVisibilityChanged(changedView, visibility);
                if (changedView == this && visibility == View.VISIBLE && content != null) {
                    showDate(selectedDate);
                }
            }
        };
        screen.setFillViewport(true);
        screen.setVisibility(View.GONE);
        content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(16));
        screen.addView(content);
        availability = ui.column();
        showDate(selectedDate);
    }

    ScrollView view() {
        return screen;
    }

    LocalDate selectedDate() {
        return selectedDate;
    }

    void showDate(LocalDate date) {
        int previousScroll = date.equals(selectedDate) ? screen.getScrollY() : 0;
        selectedDate = date;
        content.removeAllViews();
        List<Event> day = scheduleRows(date);
        int scheduledCount = eventsOn(date).size();
        String activityCount = scheduledCount == 1 ? "1 scheduled activity" : scheduledCount + " scheduled activities";
        content.addView(ui.panelHero("Calendar", activityCount, "calendar"));

        LinearLayout dateBar = ui.row();
        TextView previous = ui.action("‹", null, BLUE, 0xFFE8EFFF,
                () -> showDate(selectedDate.minusDays(1)));
        previous.setTextSize(22);
        previous.setContentDescription("Previous day");
        dateBar.addView(previous, new LinearLayout.LayoutParams(dp(48), -2));

        TextView dateButton = ui.action(date.format(DATE_FORMAT), "calendar", INK, DashboardSurface.WHITE,
                this::chooseDate);
        dateButton.setContentDescription("Choose date. " + date.format(DATE_FORMAT));
        LinearLayout.LayoutParams dateSize = new LinearLayout.LayoutParams(0, -2, 1);
        dateSize.setMarginStart(dp(6));
        dateSize.setMarginEnd(dp(6));
        dateBar.addView(dateButton, dateSize);

        TextView next = ui.action("›", null, BLUE, 0xFFE8EFFF,
                () -> showDate(selectedDate.plusDays(1)));
        next.setTextSize(22);
        next.setContentDescription("Next day");
        dateBar.addView(next, new LinearLayout.LayoutParams(dp(48), -2));
        ui.add(content, dateBar, 12);

        LinearLayout actions = ui.row();
        ui.half(actions, ui.action("Add activity", null, DashboardSurface.WHITE, BLUE,
                () -> editEvent(null)));
        ui.half(actions, ui.action("Find gaps", "time", BLUE, 0xFFE3EDFF,
                () -> showGaps(selectedDate)));
        ui.add(content, actions, 8);
        LinearLayout weeklyCard = ui.card(11, activity.getColor(R.color.cg_panel_accent));
        LinearLayout weeklyRow = ui.row();
        weeklyRow.addView(ui.iconBadge("school", DashboardSurface.SOFT_ACCENT_BLUE),
                new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout weeklyDetails = ui.column();
        weeklyDetails.setPadding(dp(9), 0, dp(5), 0);
        weeklyDetails.addView(ui.text("Weekly class schedule", 15, INK, true));
        String weeklyCount = weekly.size() == 0 ? "Set up your repeating classes"
                : weekly.size() == 1 ? "1 class repeats each week" : weekly.size() + " classes repeat each week";
        weeklyDetails.addView(ui.text(weeklyCount, 12, DashboardSurface.MUTED, false));
        weeklyRow.addView(weeklyDetails, new LinearLayout.LayoutParams(0, -2, 1));
        weeklyRow.addView(ui.chip("Edit", DashboardSurface.ACCENT_BLUE, DashboardSurface.SOFT_ACCENT_BLUE));
        weeklyCard.addView(weeklyRow);
        ui.makeClickable(weeklyCard, this::editWeeklyClasses);
        ui.add(content, weeklyCard, 9);

        ui.add(content, availability, 12);
        refreshFreeTime(ZonedDateTime.now());

        ui.add(content, ui.section("Daily schedule"), 16);
        if (day.isEmpty()) {
            LinearLayout empty = ui.card(14);
            empty.addView(ui.text("No activities scheduled for this day.", 14, DashboardSurface.MUTED, false));
            ui.add(content, empty, 8);
        }
        for (Event event : day) addActivityCard(event);
        if (previousScroll == 0) screen.scrollTo(0, 0);
        else screen.post(() -> screen.scrollTo(0, previousScroll));
    }

    private void addActivityCard(Event event) {
        String symbol;
        int color;
        int tint;
        switch (event.category) {
            case "Class":
                symbol = "school";
                color = DashboardSurface.ACCENT_BLUE;
                tint = DashboardSurface.SOFT_ACCENT_BLUE;
                break;
            case "Work":
                symbol = "work";
                color = BLUE;
                tint = 0xFFE7EFFF;
                break;
            default:
                symbol = "task";
                color = DashboardSurface.ACCENT_BLUE;
                tint = DashboardSurface.SOFT_ACCENT_BLUE;
                break;
        }
        LinearLayout card = ui.card(11);
        LinearLayout line = ui.row();
        line.addView(ui.iconBadge(symbol, tint), new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout details = ui.column();
        details.setPadding(dp(9), 0, dp(6), 0);
        details.addView(ui.text(event.title, 15, INK, true));
        details.addView(ui.text(formatRange(event.start, event.end), 12, DashboardSurface.MUTED, false));
        boolean inactive = isInactive(event);
        if (event.weekly && !inactive) {
            details.addView(ui.text("Repeats weekly", 11, DashboardSurface.ACCENT_BLUE, true));
        }
        line.addView(details, new LinearLayout.LayoutParams(0, -2, 1));
        line.addView(ui.chip(inactive ? statusLabel(event) : event.category, color, tint));
        card.addView(line);
        ui.makeClickable(card, () -> {
            if (inactive) changeOccurrence(event, true, () -> {});
            else if (event.weekly) editWeeklyClasses();
            else editEvent(event);
        });
        ui.add(content, card, 7);
    }
    private void editWeeklyClasses() {
        weekly.openEditor(selectedDate, events, () -> showDate(selectedDate));
    }

    List<Event> scheduleRows(LocalDate date) {
        return weekly.eventsFor(date, events);
    }

    List<Event> eventsOn(LocalDate date) {
        List<Event> active = scheduleRows(date);
        active.removeIf(this::isInactive);
        return active;
    }

    boolean isInactive(Event event) {
        return inactiveOccurrences.contains(occurrenceKey(event));
    }

    static String occurrenceKey(Event event) {
        // Include the date so an exception never cancels the next week's class.
        String identity = event.weekly
                ? "weekly:" + event.start + ":" + event.end + ":" + event.title.toLowerCase(Locale.ROOT)
                : "dated:" + event.id;
        return event.date + "/" + identity;
    }

    String statusLabel(Event event) {
        return event.category.equals("Class") ? "No class" : "Skipped";
    }

    String actionLabel(Event event) {
        if (isInactive(event)) return "Restore";
        switch (event.category) {
            case "Class": return "No Class";
            case "Work": return "Reschedule";
            default: return "Skip";
        }
    }

    void performAction(Event event, Runnable onChanged) {
        if (event.category.equals("Work")) {
            rescheduleWork(event, onChanged);
        } else {
            changeOccurrence(event, isInactive(event), onChanged);
        }
    }

    private void changeOccurrence(Event event, boolean restore, Runnable onChanged) {
        boolean isClass = event.category.equals("Class");
        String heading = restore ? "Restore activity"
                : isClass ? "Mark as No Class" : "Skip scheduled task";
        String detail = restore ? "This activity will block time on the schedule again."
                : isClass ? "Only this date is affected."
                : "This frees the calendar block. Any deadline in Tasks stays active.";
        LinearLayout body = ui.dialogContent();
        body.addView(ui.section(event.title));
        ui.add(body, ui.text(detail, 14, DashboardSurface.MUTED, false), 8);

        int accent = DashboardSurface.ACCENT_BLUE;
        AlertDialog.Builder builder = ui.dialog(heading, isClass ? "school" : "task", accent, body)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(actionLabel(event), null);
        AlertDialog dialog = ui.showDialog(builder, accent);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            if (restore) {
                Event conflict = conflictingEvent(event, event.date, event.start, event.end);
                if (conflict != null) {
                    ui.add(body, ui.text("This overlaps " + conflict.title + ". Move that activity before restoring.",
                            13, 0xFF854A00, true), 8);
                    view.setEnabled(false);
                    return;
                }
                inactiveOccurrences.remove(occurrenceKey(event));
            } else {
                inactiveOccurrences.add(occurrenceKey(event));
            }
            preferences.edit().putStringSet("inactiveOccurrences", new HashSet<>(inactiveOccurrences)).apply();
            ClassGapReminders.refresh(activity);
            dialog.dismiss();
            refreshAfterAction(onChanged);
        });
    }

    private void rescheduleWork(Event event, Runnable onChanged) {
        LocalDate[] chosenDate = {event.date};
        LinearLayout body = ui.dialogContent();
        body.addView(ui.section(event.title));
        Button dateButton = new Button(activity);
        ui.stylePicker(dateButton, "calendar", BLUE, 0xFFEEF3FF);
        dateButton.setText(event.date.format(DATE_FORMAT));
        dateButton.setOnClickListener(view -> {
            LocalDate date = chosenDate[0];
            DatePickerDialog picker = new DatePickerDialog(activity, (widget, year, month, day) -> {
                chosenDate[0] = LocalDate.of(year, month + 1, day);
                dateButton.setText(chosenDate[0].format(DATE_FORMAT));
            }, date.getYear(), date.getMonthValue() - 1, date.getDayOfMonth());
            picker.show();
        });
        ui.add(body, dateButton, 10);
        TimeField start = new TimeField("Start", event.start);
        TimeField end = new TimeField("End", event.end);
        ui.stylePicker(start.button, "time", BLUE, 0xFFEEF3FF);
        ui.stylePicker(end.button, "time", BLUE, 0xFFEEF3FF);
        ui.add(body, start.button, 8);
        ui.add(body, end.button, 8);
        TextView error = ui.text("", 13, 0xFF854A00, false);
        error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ui.add(body, error, 6);

        AlertDialog dialog = ui.showDialog(ui.dialog("Reschedule work", "work", BLUE, body)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null), BLUE);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            LocalDate date = chosenDate[0];
            if (date.isBefore(LocalDate.now())) {
                error.setText("Choose today or a future date.");
                return;
            }
            if (end.minute <= start.minute) {
                error.setText("End time must be after the start time.");
                return;
            }
            Event conflict = conflictingEvent(event, date, start.minute, end.minute);
            if (conflict != null) {
                error.setText("This overlaps " + conflict.title + ". Choose another time.");
                return;
            }
            int index = events.indexOf(event);
            if (index < 0) {
                error.setText("This work block is no longer on the schedule.");
                return;
            }
            events.set(index, new Event(event.id, event.title, event.category, date, start.minute, end.minute));
            saveEvents();
            dialog.dismiss();
            refreshAfterAction(onChanged);
        });
    }

    private Event conflictingEvent(Event existing, LocalDate date, int start, int end) {
        for (Event other : eventsOn(date)) {
            if (other != existing && start < other.end && other.start < end) return other;
        }
        return null;
    }

    private void refreshAfterAction(Runnable onChanged) {
        if (screen.getVisibility() == View.VISIBLE) showDate(selectedDate);
        onChanged.run();
    }

    String formatRange(int start, int end) {
        return formatTime(start) + " – " + formatTime(end);
    }

    List<Gap> remainingGaps(ZonedDateTime now) {
        LocalDate date = now.toLocalDate();
        return HomePlanning.remainingGaps(eventsOn(date), date, HomePlanning.minuteOfDay(now),
                settings.dayStart(), settings.dayEnd(), settings.minimumGap());
    }

    void refreshFreeTime(ZonedDateTime now) {
        List<Gap> gaps = availableGaps(selectedDate, now);
        int freeMinutes = 0;
        for (Gap gap : gaps) freeMinutes += gap.end - gap.start;
        String gapCount = gaps.size() == 1 ? "1 available block" : gaps.size() + " available blocks";
        availability.removeAllViews();
        availability.addView(ui.metric(freeMinutes == 0 ? "No free time" : duration(freeMinutes) + " free",
                gapCount, "time", BLUE, activity.getColor(R.color.cg_panel_highlight)));
        refreshOpenGapDialog(now);
    }

    void refreshOpenGapDialog(ZonedDateTime now) {
        if (gapDialogRefresh != null) gapDialogRefresh.accept(now);
    }

    void showRemainingGaps(ZonedDateTime now, TaskPlanner taskPlanner) {
        LinearLayout body = ui.dialogContent();
        LinearLayout timer = ui.card(12, DashboardSurface.SOFT_ACCENT_BLUE);
        TextView timerLabel = ui.text("", 12, DashboardSurface.ACCENT_BLUE, true);
        timer.addView(timerLabel);
        Chronometer countdown = new Chronometer(activity);
        countdown.setCountDown(true);
        countdown.setTextColor(ui.foreground(INK));
        countdown.setTextSize(30);
        countdown.setTypeface(ui.typeface(), android.graphics.Typeface.BOLD);
        countdown.setFontFeatureSettings("'tnum' 1");
        ui.add(timer, countdown, 3);
        body.addView(timer);

        ui.add(body, ui.section("Next schedule"), 14);
        LinearLayout next = ui.card(12);
        TextView nextTitle = ui.text("", 14, INK, true);
        TextView nextDetail = ui.text("", 12, DashboardSurface.MUTED, false);
        next.addView(nextTitle);
        ui.add(next, nextDetail, 3);
        ui.add(body, next, 6);

        ui.add(body, ui.section("Available gaps"), 14);
        ui.add(body, ui.text("Minimum gap: " + duration(settings.minimumGap()),
                12, DashboardSurface.MUTED, false), 4);
        LinearLayout rows = ui.column();
        body.addView(rows);
        AlertDialog dialog = openGapDialog("Remaining free time today", body, now, current -> {
            LocalDate today = current.toLocalDate();
            int minute = HomePlanning.minuteOfDay(current);
            Event upcoming = nextEvent(eventsOn(today), minute);
            ZonedDateTime eventStart = upcoming == null ? null
                    : today.atTime(upcoming.start / 60, upcoming.start % 60).atZone(current.getZone());
            TaskPlanner.Task task = nextTaskDueToday(taskPlanner.pendingTasks(), current);
            ZonedDateTime taskDue = task == null ? null : task.deadline(current.getZone());

            ZonedDateTime target;
            if (taskDue != null && (eventStart == null || taskDue.isBefore(eventStart))) {
                timerLabel.setText("Time until the next task deadline");
                nextTitle.setText(task.title);
                nextDetail.setText("Due at " + formatTime(HomePlanning.minuteOfDay(taskDue)) + " · Task");
                target = taskDue;
            } else if (upcoming != null) {
                timerLabel.setText("Time until the next activity");
                nextTitle.setText(upcoming.title);
                nextDetail.setText(formatRange(upcoming.start, upcoming.end) + " · " + upcoming.category);
                target = eventStart;
            } else {
                nextTitle.setText("No upcoming activity today.");
                int end = settings.dayEnd();
                target = today.atTime(end / 60, end % 60).atZone(current.getZone());
                timerLabel.setText(current.isBefore(target) ? "Time until planning ends"
                        : "No remaining scheduled time today");
            }
            nextDetail.setVisibility(upcoming != null || taskDue != null ? View.VISIBLE : View.GONE);

            long remainingMillis = Duration.between(current, target).toMillis();
            if (remainingMillis > 0) {
                countdown.setBase(SystemClock.elapsedRealtime() + remainingMillis);
                countdown.setVisibility(View.VISIBLE);
                countdown.start();
            } else {
                countdown.stop();
                countdown.setVisibility(View.GONE);
            }

            rows.removeAllViews();
            String emptyMessage = minute >= settings.dayEnd() ? "No free blocks remain today."
                    : "No free blocks meet your minimum duration.";
            addGapRows(rows, remainingGaps(current), emptyMessage);
        });
        dialog.setOnDismissListener(ignored -> {
            countdown.stop();
            gapDialogRefresh = null;
        });
    }

    // pendingTasks returns tasks ordered by deadline.
    private static TaskPlanner.Task nextTaskDueToday(List<TaskPlanner.Task> tasks, ZonedDateTime now) {
        for (TaskPlanner.Task task : tasks) {
            ZonedDateTime deadline = task.deadline(now.getZone());
            if (deadline.toLocalDate().equals(now.toLocalDate()) && deadline.isAfter(now)) return task;
        }
        return null;
    }

    // eventsOn returns active activities ordered by start time.
    private static Event nextEvent(List<Event> events, int minute) {
        for (Event event : events) {
            if (event.start > minute) return event;
        }
        return null;
    }

    void showGaps(LocalDate date) {
        LinearLayout body = ui.dialogContent();
        body.addView(planningHoursCard());
        LinearLayout rows = ui.column();
        body.addView(rows);
        openGapDialog("Free blocks · " + date.format(DATE_FORMAT), body, ZonedDateTime.now(), now -> {
            rows.removeAllViews();
            String emptyMessage = date.isBefore(now.toLocalDate()) ? "This date has passed."
                    : "No free blocks meet your minimum duration.";
            addGapRows(rows, availableGaps(date, now), emptyMessage);
        });
    }

    private AlertDialog openGapDialog(String title, LinearLayout body, ZonedDateTime now,
                               Consumer<ZonedDateTime> refresh) {
        gapDialogRefresh = refresh;
        refreshOpenGapDialog(now);
        AlertDialog dialog = ui.showDialog(ui.dialog(title, "time", DashboardSurface.ACCENT_BLUE, body)
                .setPositiveButton("Close", null), DashboardSurface.ACCENT_BLUE);
        dialog.setOnDismissListener(ignored -> gapDialogRefresh = null);
        return dialog;
    }

    private LinearLayout planningHoursCard() {
        LinearLayout hours = ui.card(12, DashboardSurface.SOFT_ACCENT_BLUE);
        hours.addView(ui.text("Planning hours", 12, DashboardSurface.ACCENT_BLUE, true));
        ui.add(hours, ui.text(formatRange(settings.dayStart(), settings.dayEnd()), 16, INK, true), 2);
        ui.add(hours, ui.text("Minimum gap: " + duration(settings.minimumGap()),
                12, DashboardSurface.MUTED, false), 2);
        return hours;
    }

    private void addGapRows(LinearLayout body, List<Gap> gaps, String emptyMessage) {
        if (gaps.isEmpty()) {
            LinearLayout empty = ui.card(12);
            empty.addView(ui.text(emptyMessage, 14, INK, false));
            ui.add(body, empty, 10);
        }
        for (Gap gap : gaps) {
            LinearLayout card = ui.card(10);
            LinearLayout row = ui.row();
            row.addView(ui.iconBadge("time", DashboardSurface.SOFT_ACCENT_BLUE),
                    new LinearLayout.LayoutParams(ui.dp(36), ui.dp(36)));
            TextView range = ui.text(formatRange(gap.start, gap.end), 14, INK, true);
            range.setPaddingRelative(ui.dp(8), 0, ui.dp(6), 0);
            row.addView(range, new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(ui.chip(duration(gap.end - gap.start), DashboardSurface.ACCENT_BLUE, DashboardSurface.SOFT_ACCENT_BLUE));
            card.addView(row);
            ui.add(body, card, 8);
        }
    }

    private List<Gap> availableGaps(LocalDate date, ZonedDateTime now) {
        LocalDate today = now.toLocalDate();
        if (date.isBefore(today)) return List.of();
        if (date.equals(today)) return remainingGaps(now);
        return findGaps(eventsOn(date), date, settings.dayStart(), settings.dayEnd(), settings.minimumGap());
    }

    static List<Gap> findGaps(List<Event> events, LocalDate date, int dayStart, int dayEnd, int minimum) {
        List<Event> day = new ArrayList<>();
        for (Event event : events) {
            if (date.equals(event.date)) day.add(event);
        }
        day.sort(Comparator.comparingInt(event -> event.start));

        List<Gap> gaps = new ArrayList<>();
        int nextFree = dayStart;
        for (Event event : day) {
            if (event.end <= nextFree) continue;
            if (event.start >= dayEnd) break;
            if (event.start - nextFree >= minimum) gaps.add(new Gap(nextFree, event.start));
            nextFree = Math.min(dayEnd, Math.max(nextFree, event.end));
        }
        if (dayEnd - nextFree >= minimum) gaps.add(new Gap(nextFree, dayEnd));
        return gaps;
    }

    private void chooseDate() {
        new DatePickerDialog(activity, (picker, year, month, day) ->
                showDate(LocalDate.of(year, month + 1, day)), selectedDate.getYear(),
                selectedDate.getMonthValue() - 1, selectedDate.getDayOfMonth()).show();
    }

    private void editEvent(Event existing) {
        LocalDate date = selectedDate;
        LinearLayout fields = new LinearLayout(activity);
        fields.setOrientation(LinearLayout.VERTICAL);
        fields.setPadding(dp(20), dp(8), dp(20), dp(8));

        EditText title = new EditText(activity);
        title.setHint("Activity name");
        title.setSingleLine(true);
        title.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});
        if (existing != null) title.setText(existing.title);
        fields.addView(title);

        Spinner category = new Spinner(activity);
        ArrayAdapter<String> categories = new ArrayAdapter<>(activity,
                android.R.layout.simple_spinner_item, CATEGORIES);
        categories.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        category.setAdapter(categories);
        if (existing != null) {
            for (int index = 0; index < CATEGORIES.length; index++) {
                if (existing.category.equals(CATEGORIES[index])) category.setSelection(index);
            }
        }
        fields.addView(category, new LinearLayout.LayoutParams(-1, dp(48)));

        int suggestedEnd = Math.min(settings.dayEnd(), settings.dayStart() + 60);
        TimeField start = new TimeField("Start", existing == null ? settings.dayStart() : existing.start);
        TimeField end = new TimeField("End", existing == null ? suggestedEnd : existing.end);
        fields.addView(start.button);
        fields.addView(end.button);

        TextView error = ui.text("", 13, 0xFF854A00, false);
        error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        fields.addView(error);
        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle(existing == null ? "Add activity" : "Edit activity")
                .setView(fields)
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", null);
        if (existing != null) builder.setNeutralButton("Delete", null);
        AlertDialog dialog = builder.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String name = title.getText().toString().trim();
            if (name.isEmpty()) {
                title.setError("Enter an activity name.");
                return;
            }
            if (end.minute <= start.minute) {
                error.setText("End time must be after the start time.");
                return;
            }
            Event conflict = conflictingEvent(existing, date, start.minute, end.minute);
            if (conflict != null) {
                error.setText("This overlaps " + conflict.title + ". Choose another time.");
                return;
            }

            String id = existing == null ? UUID.randomUUID().toString() : existing.id;
            if (existing != null) events.remove(existing);
            events.add(new Event(id, name, category.getSelectedItem().toString(), date,
                    start.minute, end.minute));
            saveEvents();
            dialog.dismiss();
            showDate(date);
        });

        if (existing != null) {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view ->
                    new AlertDialog.Builder(activity)
                            .setTitle("Delete this activity?")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Delete", (confirm, which) -> {
                                events.remove(existing);
                                saveEvents();
                                dialog.dismiss();
                                showDate(date);
                            })
                            .show());
        }
    }

    private final class TimeField {
        private final Button button;
        private int minute;

        TimeField(String label, int initialMinute) {
            minute = initialMinute;
            button = new Button(activity);
            button.setAllCaps(false);
            button.setTextColor(ui.foreground(BLUE));
            button.setText(label + "  " + formatTime(minute));
            button.setOnClickListener(view ->
                    new TimePickerDialog(activity, (picker, hour, minutes) -> {
                        minute = hour * 60 + minutes;
                        button.setText(label + "  " + formatTime(minute));
                    }, minute / 60, minute % 60,
                            android.text.format.DateFormat.is24HourFormat(activity)).show());
        }
    }

    private void loadEvents() {
        String saved = preferences.getString("events", null);
        if (saved == null) {
            LocalDate today = LocalDate.now();
            events.add(new Event("sample-1", "Computer Science Class", "Class", today, 480, 570));
            events.add(new Event("sample-2", "Freelance Work", "Work", today, 660, 780));
            events.add(new Event("sample-3", "Mathematics Class", "Class", today, 930, 1020));
            events.add(new Event("sample-4", "Assignment Submission", "Task", today, 1140, 1200));
            saveEvents();
        } else {
            events.addAll(readEvents(preferences));
        }
    }

    private static SharedPreferences calendarPreferences(Context context) {
        return context.getSharedPreferences("classgap_calendar", Context.MODE_PRIVATE);
    }

    static Set<String> readInactiveOccurrences(Context context) {
        return readInactiveOccurrences(calendarPreferences(context));
    }

    private static Set<String> readInactiveOccurrences(SharedPreferences preferences) {
        return preferences.getStringSet("inactiveOccurrences", Set.of());
    }

    static List<Event> readEvents(Context context) {
        return readEvents(calendarPreferences(context));
    }

    private static List<Event> readEvents(SharedPreferences preferences) {
        List<Event> events = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(preferences.getString("events", "[]"));
            for (int index = 0; index < array.length(); index++) {
                JSONObject row = array.getJSONObject(index);
                events.add(new Event(row.getString("id"), row.getString("title"),
                        row.getString("category"), LocalDate.parse(row.getString("date")),
                        row.getInt("start"), row.getInt("end")));
            }
        } catch (JSONException exception) {
            throw new IllegalStateException("Could not read calendar entries.", exception);
        }
        return events;
    }

    private void saveEvents() {
        JSONArray array = new JSONArray();
        try {
            for (Event event : events) {
                array.put(new JSONObject()
                        .put("id", event.id)
                        .put("title", event.title)
                        .put("category", event.category)
                        .put("date", event.date.toString())
                        .put("start", event.start)
                        .put("end", event.end));
            }
        } catch (JSONException exception) {
            throw new IllegalStateException("Could not save calendar entries.", exception);
        }
        preferences.edit().putString("events", array.toString()).apply();
        ClassGapReminders.refresh(activity);
    }

    String formatTime(int minute) {
        return LocalTime.of(minute / 60, minute % 60).format(timeFormat);
    }

    static String duration(int minutes) {
        int hours = minutes / 60;
        int remainder = minutes % 60;
        if (hours == 0) return remainder + "m";
        return remainder == 0 ? hours + "h" : hours + "h " + remainder + "m";
    }

    private int dp(int amount) {
        return Math.round(amount * activity.getResources().getDisplayMetrics().density);
    }

    static final class Event {
        final String id;
        final String title;
        final String category;
        final LocalDate date;
        final int start;
        final int end;

        final boolean weekly;

        Event(String id, String title, String category, LocalDate date, int start, int end) {
            this(id, title, category, date, start, end, false);
        }

        Event(String id, String title, String category, LocalDate date, int start, int end, boolean weekly) {
            this.id = id;
            this.title = title;
            this.category = category;
            this.date = date;
            this.start = start;
            this.end = end;
            this.weekly = weekly;
        }
    }

    static final class Gap {
        final int start;
        final int end;

        Gap(int start, int end) {
            this.start = start;
            this.end = end;
        }
    }
}
