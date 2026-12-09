package com.example.classgap;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.SharedPreferences;
import android.graphics.Paint;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

final class TaskPlanner {
    private static final int INK = 0xFF152651;
    private static final int BLUE = 0xFF244BD7;
    private static final int MUTED = 0xFF4F6284;
    private static final int OVERDUE = 0xFF854A00;
    static final int DEFAULT_DUE_MINUTE = 23 * 60 + 59;
    private static final List<String> CATEGORIES = List.of("Class", "Work");
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM);

    private final MainActivity activity;
    private final DashboardSurface ui;
    private final SharedPreferences preferences;
    private final List<Task> tasks = new ArrayList<>();
    private final ScrollView screen;
    private final LinearLayout content;
    private final Set<Task> selectedPending = new HashSet<>();
    private LinearLayout pendingActions;

    TaskPlanner(MainActivity activity) {
        this.activity = activity;
        ui = new DashboardSurface(activity);
        preferences = taskPreferences(activity);
        load();

        screen = new ScrollView(activity);
        screen.setFillViewport(true);
        screen.setVisibility(View.GONE);
        content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(16));
        screen.addView(content);
        refresh();
    }

    ScrollView view() {
        return screen;
    }

    void refresh() {
        int scrollPosition = screen.getScrollY();
        content.removeAllViews();

        ZonedDateTime now = ZonedDateTime.now();
        List<Task> pending = pendingTasks();
        selectedPending.retainAll(new HashSet<>(pending));
        List<Task> completed = orderedTasks(true);
        long overdue = pending.stream().filter(task -> task.isOverdue(now)).count();
        String summary = overdue == 0 ? "No overdue deadlines"
                : overdue == 1 ? "1 overdue task" : overdue + " overdue tasks";
        content.addView(ui.panelHero("Acads", summary, "book"));

        LinearLayout totals = ui.alignTopRow();
        ui.half(totals, ui.metric(Integer.toString(pending.size()), "Pending", "time",
                BLUE, activity.getColor(R.color.cg_panel_highlight)));
        ui.half(totals, ui.metric(Integer.toString(completed.size()), "Completed", "check",
                DashboardSurface.ACCENT_BLUE, activity.getColor(R.color.cg_panel_accent)));
        ui.add(content, totals, 12);
        ui.add(content, ui.action("Add task", null, DashboardSurface.WHITE,
                DashboardSurface.ACCENT_BLUE, () -> edit(null)), 9);

        addGroup("Pending", pending, "No pending tasks.", now);
        pendingActions = ui.row();
        ui.half(pendingActions, ui.action("Cancel", null, BLUE, 0xFFE8EEFF, () -> {
            selectedPending.clear();
            refresh();
        }));
        ui.half(pendingActions, ui.action("Completed", "check", DashboardSurface.WHITE,
                DashboardSurface.ACCENT_BLUE, this::completeSelected));
        ui.add(content, pendingActions, 8);
        updatePendingActions();
        addGroup("Completed", completed, "No completed tasks yet.", now);
        if (scrollPosition > 0) screen.post(() -> screen.scrollTo(0, scrollPosition));
    }
    List<Task> pendingTasks() {
        return orderedTasks(false);
    }

    private List<Task> orderedTasks(boolean done) {
        List<Task> result = new ArrayList<>();
        for (Task task : tasks) {
            if (task.done == done) result.add(task);
        }
        ZoneId zone = ZoneId.systemDefault();
        result.sort(Comparator.comparing((Task task) -> task.deadline(zone))
                .thenComparing(task -> task.title));
        return result;
    }

    boolean hasOverdue(ZonedDateTime now) {
        for (Task task : tasks) {
            if (!task.done && task.isOverdue(now)) return true;
        }
        return false;
    }

    String deadlineLabel(Task task, ZonedDateTime now) {
        ZonedDateTime deadline = task.deadline(now.getZone());
        String dateLabel = deadline.toLocalDate().equals(now.toLocalDate())
                ? "Today" : deadline.toLocalDate().format(DATE_FORMAT);
        return dateLabel + " at " + formatTime(deadline.toLocalTime());
    }

    List<String> deadlineLines(ZonedDateTime now) {
        LocalDate nextThreeDays = now.toLocalDate().plusDays(3);
        List<String> lines = new ArrayList<>();
        for (Task task : pendingTasks()) {
            if (task.due.isAfter(nextThreeDays)) continue;
            String status = task.isOverdue(now) ? "Overdue: " : "Due: ";
            lines.add(task.title + "  •  " + status + deadlineLabel(task, now));
        }
        return lines;
    }

    private String formatTime(LocalTime time) {
        String pattern = android.text.format.DateFormat.is24HourFormat(activity) ? "HH:mm" : "h:mm a";
        return time.format(DateTimeFormatter.ofPattern(pattern));
    }
    void setCompleted(Task task, boolean completed) {
        if (task.done == completed) return;
        task.done = completed;
        save();
        refresh();
    }

    private void completeSelected() {
        if (selectedPending.isEmpty()) return;
        for (Task task : selectedPending) task.done = true;
        selectedPending.clear();
        save();
        refresh();
    }

    private void updatePendingActions() {
        pendingActions.setVisibility(selectedPending.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void addGroup(String heading, List<Task> entries, String emptyMessage, ZonedDateTime now) {
        ui.add(content, ui.section(heading), 16);
        LinearLayout group = ui.card(10);
        if (entries.isEmpty()) {
            TextView empty = ui.text(emptyMessage, 13, MUTED, false);
            empty.setPadding(dp(3), dp(4), 0, dp(4));
            group.addView(empty);
        }

        for (Task task : entries) {
            if (group.getChildCount() > 0) {
                View rule = new View(activity);
                rule.setBackgroundColor(activity.getColor(R.color.cg_border));
                group.addView(rule, new LinearLayout.LayoutParams(-1, dp(1)));
            }
            LinearLayout row = ui.row();
            CheckBox checkbox = new CheckBox(activity);
            checkbox.setButtonTintList(new ColorStateList(
                    new int[][]{new int[]{android.R.attr.state_checked}, new int[0]},
                    new int[]{ui.foreground(DashboardSurface.ACCENT_BLUE), activity.getColor(R.color.cg_check_outline)}));
            checkbox.setChecked(task.done || selectedPending.contains(task));
            if (task.done) {
                checkbox.setContentDescription("Reopen " + task.title);
                checkbox.setOnCheckedChangeListener((button, checked) -> setCompleted(task, checked));
            } else {
                checkbox.setContentDescription("Select " + task.title);
                checkbox.setOnCheckedChangeListener((button, checked) -> {
                    if (checked) selectedPending.add(task);
                    else selectedPending.remove(task);
                    updatePendingActions();
                });
            }
            row.addView(checkbox, new LinearLayout.LayoutParams(dp(48), dp(48)));

            LinearLayout details = ui.column();
            details.setGravity(Gravity.CENTER_VERTICAL);
            details.setPadding(0, dp(8), dp(6), dp(8));
            details.setMinimumHeight(dp(56));
            TextView label = ui.text(task.title, 15, task.done ? MUTED : INK, true);
            if (task.done) label.setPaintFlags(label.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            details.addView(label);
            boolean overdue = !task.done && task.isOverdue(now);
            details.addView(ui.text(task.category + "  •  " + (overdue ? "Overdue: " : "Due: ")
                    + deadlineLabel(task, now), 12, overdue ? OVERDUE : MUTED, false));
            if (!task.description.isEmpty()) {
                TextView description = ui.text(task.description, 13, MUTED, false);
                description.setMaxLines(3);
                description.setEllipsize(TextUtils.TruncateAt.END);
                ui.add(details, description, 4);
            }
            if (!overdue && HomePlanning.isPriorityTask(task, now)) {
                details.addView(ui.text("Priority · due within 5 hours", 11, DashboardSurface.ACCENT_BLUE, true));
            }
            ui.makeClickable(details, () -> edit(task));
            row.addView(details, new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(ui.text("›", 19, MUTED, false));
            group.addView(row);
        }
        ui.add(content, group, 6);
    }
    private void edit(Task existing) {
        LinearLayout fields = ui.dialogContent();

        EditText name = new EditText(activity);
        name.setHint("Task name");
        name.setSingleLine(true);
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});
        if (existing != null) name.setText(existing.title);
        ui.styleField(name);
        fields.addView(name);

        EditText description = new EditText(activity);
        description.setHint("Description (optional)");
        description.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        description.setGravity(Gravity.TOP | Gravity.START);
        ui.styleField(description);
        description.setMinLines(2);
        description.setMaxLines(5);
        if (existing != null) description.setText(existing.description);
        ui.add(fields, description, 10);

        Spinner category = new Spinner(activity);
        List<String> options = new ArrayList<>(CATEGORIES);
        int selection = existing == null ? 0 : CATEGORIES.indexOf(existing.category);
        if (selection < 0) {
            // Keep a saved category on edit unless the user selects a current one.
            selection = options.size();
            options.add("Keep existing category");
        }
        ArrayAdapter<String> choices = new ArrayAdapter<>(activity,
                android.R.layout.simple_spinner_item, options);
        choices.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        category.setAdapter(choices);
        category.setSelection(selection);
        LinearLayout categoryCard = ui.card(8, 0xFFF5F8FF);
        TextView categoryLabel = ui.text("Category", 12, MUTED, true);
        category.setId(View.generateViewId());
        categoryLabel.setLabelFor(category.getId());
        categoryCard.addView(categoryLabel);
        categoryCard.addView(category, new LinearLayout.LayoutParams(-1, dp(48)));
        ui.add(fields, categoryCard, 10);

        DeadlineField deadline = new DeadlineField(existing == null ? LocalDate.now() : existing.due,
                existing == null ? DEFAULT_DUE_MINUTE : existing.dueMinute);
        ui.add(fields, deadline.controls, 10);

        AlertDialog.Builder builder = ui.dialog(existing == null ? "Add task" : "Edit task",
                "book", DashboardSurface.ACCENT_BLUE, fields)
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", null);
        if (existing != null) builder.setNeutralButton("Delete", null);
        AlertDialog editor = ui.showDialog(builder, DashboardSurface.ACCENT_BLUE);

        editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String title = name.getText().toString().trim();
            if (title.isEmpty()) {
                name.setError("Enter a task name.");
                return;
            }
            int position = category.getSelectedItemPosition();
            String chosenCategory = position < CATEGORIES.size() ? CATEGORIES.get(position) : existing.category;
            String notes = description.getText().toString().trim();
            if (existing == null) {
                tasks.add(new Task(UUID.randomUUID().toString(), title,
                        chosenCategory, deadline.date, deadline.minute, false, notes));
            } else {
                existing.title = title;
                existing.description = notes;
                existing.category = chosenCategory;
                existing.due = deadline.date;
                existing.dueMinute = deadline.minute;
            }
            save();
            editor.dismiss();
            refresh();
        });

        if (existing != null) {
            editor.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view ->
                    new AlertDialog.Builder(activity)
                            .setTitle("Delete this task?")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Delete", (dialog, which) -> {
                                tasks.remove(existing);
                                save();
                                editor.dismiss();
                                refresh();
                            })
                            .show()
            );
        }
    }

    private final class DeadlineField {
        private LocalDate date;
        private int minute;
        private final LinearLayout controls;

        DeadlineField(LocalDate initialDate, int initialMinute) {
            date = initialDate;
            minute = initialMinute;
            controls = ui.column();

            Button dateButton = new Button(activity);
            ui.stylePicker(dateButton, "calendar", DashboardSurface.ACCENT_BLUE, DashboardSurface.SOFT_ACCENT_BLUE);
            dateButton.setText("Due date  " + date.format(DATE_FORMAT));
            dateButton.setOnClickListener(view ->
                    new DatePickerDialog(activity, (picker, year, month, day) -> {
                        date = LocalDate.of(year, month + 1, day);
                        dateButton.setText("Due date  " + date.format(DATE_FORMAT));
                    }, date.getYear(), date.getMonthValue() - 1, date.getDayOfMonth()).show());
            controls.addView(dateButton);

            Button timeButton = new Button(activity);
            ui.stylePicker(timeButton, "time", DashboardSurface.ACCENT_BLUE, DashboardSurface.SOFT_ACCENT_BLUE);
            timeButton.setText(timeButtonLabel());
            timeButton.setOnClickListener(view ->
                    new TimePickerDialog(activity, (picker, hour, minutes) -> {
                        minute = hour * 60 + minutes;
                        timeButton.setText(timeButtonLabel());
                    }, minute / 60, minute % 60,
                            android.text.format.DateFormat.is24HourFormat(activity)).show());
            ui.add(controls, timeButton, 8);
        }

        private String timeButtonLabel() {
            return "Due time  " + formatTime(LocalTime.of(minute / 60, minute % 60));
        }
    }
    private void load() {
        String saved = preferences.getString("tasks", null);
        if (saved == null) {
            LocalDate today = LocalDate.now();
            tasks.add(new Task("demo-1", "Finish CS Assignment", "Class", today, false));
            tasks.add(new Task("demo-2", "Prepare Presentation", "Class", today.plusDays(1), false));
            tasks.add(new Task("demo-3", "Reply to Client", "Work", today, true));
            save();
        } else {
            tasks.addAll(readTasks(preferences));
        }
    }

    private static SharedPreferences taskPreferences(Context context) {
        return context.getSharedPreferences("classgap_tasks", Context.MODE_PRIVATE);
    }

    static List<Task> readTasks(Context context) {
        return readTasks(taskPreferences(context));
    }

    private static List<Task> readTasks(SharedPreferences preferences) {
        List<Task> tasks = new ArrayList<>();
        try {
            JSONArray rows = new JSONArray(preferences.getString("tasks", "[]"));
            for (int index = 0; index < rows.length(); index++) {
                JSONObject row = rows.getJSONObject(index);
                tasks.add(new Task(row.getString("id"), row.getString("title"),
                        row.getString("category"), LocalDate.parse(row.getString("due")),
                        row.optInt("dueMinute", DEFAULT_DUE_MINUTE), row.getBoolean("done"), row.optString("description", "")));
            }
        } catch (JSONException exception) {
            throw new IllegalStateException("Could not read your tasks.", exception);
        }
        return tasks;
    }

    private void save() {
        JSONArray rows = new JSONArray();
        try {
            for (Task task : tasks) {
                rows.put(new JSONObject().put("id", task.id)
                        .put("title", task.title)
                        .put("category", task.category)
                        .put("description", task.description)
                        .put("due", task.due.toString())
                        .put("dueMinute", task.dueMinute)
                        .put("done", task.done));
            }
        } catch (JSONException exception) {
            throw new IllegalStateException("Could not save your tasks.", exception);
        }
        preferences.edit().putString("tasks", rows.toString()).apply();
        ClassGapReminders.refresh(activity);
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    static final class Task {
        final String id;
        String title;
        private String category;
        private String description;
        private LocalDate due;
        private int dueMinute;
        private boolean done;

        Task(String id, String title, String category, LocalDate due, boolean done) {
            this(id, title, category, due, DEFAULT_DUE_MINUTE, done);
        }

        Task(String id, String title, String category, LocalDate due, int dueMinute, boolean done) {
            this(id, title, category, due, dueMinute, done, "");
        }

        Task(String id, String title, String category, LocalDate due, int dueMinute, boolean done, String description) {
            this.id = id;
            this.description = description;
            this.title = title;
            this.category = category;
            this.due = due;
            this.dueMinute = dueMinute >= 0 && dueMinute < 1440 ? dueMinute : DEFAULT_DUE_MINUTE;
            this.done = done;
        }

        ZonedDateTime deadline(ZoneId zone) {
            return due.atTime(dueMinute / 60, dueMinute % 60).atZone(zone);
        }

        boolean isDone() {
            return done;
        }

        boolean isOverdue(ZonedDateTime now) {
            return !now.isBefore(deadline(now.getZone()));
        }
    }
}
