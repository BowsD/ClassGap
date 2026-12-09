package com.example.classgap;

import android.app.DatePickerDialog;
import android.content.res.ColorStateList;
import android.content.SharedPreferences;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Currency;
import java.util.Locale;
import java.util.List;
import java.util.UUID;

final class WorkTracker {
    private static final int INK = 0xFF152651;
    private static final int MUTED = 0xFF4F6284;
    private static final int ACCENT_BLUE = DashboardSurface.ACCENT_BLUE;
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM);

    private final MainActivity activity;
    private final DashboardSurface ui;
    private final SharedPreferences preferences;
    private final List<Project> projects = new ArrayList<>();
    private final ScrollView screen;
    private final LinearLayout content;
    private final NumberFormat currency = pesoFormat();

    WorkTracker(MainActivity activity) {
        this.activity = activity;
        ui = new DashboardSurface(activity);
        preferences = activity.getSharedPreferences("classgap_work", MainActivity.MODE_PRIVATE);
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

    Project featuredProject() {
        return featuredProject(projects);
    }

    static Project featuredProject(List<Project> projects) {
        List<Project> ordered = orderedProjects(projects);
        for (Project project : ordered) {
            if (!project.completed) return project;
        }
        return ordered.isEmpty() ? null : ordered.get(0);
    }

    static String deadlineLabel(Project project) {
        return "Due " + project.due.format(DATE_FORMAT);
    }

    void refresh() {
        int scrollPosition = screen.getScrollY();
        content.removeAllViews();
        List<Project> ordered = orderedProjects(projects);
        int active = 0;
        for (Project project : ordered) {
            if (!project.completed) active++;
        }
        content.addView(ui.panelHero("Work", active == 1 ? "1 active project"
                : active + " active projects", "work"));

        LinearLayout totals = ui.alignTopRow();
        int totalsBackground = activity.getColor(R.color.cg_panel_accent);
        ui.half(totals, ui.metric(currency.format(totalFees(projects, true)), "Paid earnings",
                "check", ACCENT_BLUE, totalsBackground));
        ui.half(totals, ui.metric(currency.format(totalFees(projects, false)), "Unpaid fees",
                "time", ACCENT_BLUE, totalsBackground));
        ui.add(content, totals, 12);
        ui.add(content, ui.action("Add project", null, DashboardSurface.WHITE, ACCENT_BLUE,
                () -> edit(null)), 9);

        ui.add(content, ui.section("Projects"), 16);
        ZonedDateTime now = ZonedDateTime.now();
        for (Project project : ordered) addProjectCard(project, now);
        if (ordered.isEmpty()) {
            LinearLayout empty = ui.card(14);
            empty.addView(ui.text("No freelance projects yet.", 14, MUTED, false));
            ui.add(content, empty, 7);
        }
        if (scrollPosition > 0) screen.post(() -> screen.scrollTo(0, scrollPosition));
    }

    private void addProjectCard(Project project, ZonedDateTime now) {
        LinearLayout card = ui.card(12);
        LinearLayout heading = ui.row();
        heading.addView(ui.iconBadge("work", DashboardSurface.SOFT_ACCENT_BLUE),
                new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout details = ui.column();
        details.setPadding(dp(8), 0, dp(5), 0);
        details.addView(ui.text(project.title, 16, INK, true));
        details.addView(ui.text(project.client + " • " + deadlineLabel(project), 12, MUTED, false));
        heading.addView(details, new LinearLayout.LayoutParams(0, -2, 1));
        heading.addView(ui.chip(project.paid ? "Paid" : "Unpaid", ACCENT_BLUE,
                DashboardSurface.SOFT_ACCENT_BLUE));
        card.addView(heading);
        if (!project.description.isEmpty()) {
            TextView description = ui.text(project.description, 13, MUTED, false);
            description.setMaxLines(3);
            description.setEllipsize(TextUtils.TruncateAt.END);
            ui.add(card, description, 8);
        }

        if (project.completed) {
            ui.add(card, ui.text("Completed", 12, ACCENT_BLUE, true), 8);
        } else if (!now.toInstant().isBefore(project.deadline(now.getZone()))) {
            ui.add(card, ui.text("Past due", 12, 0xFF854A00, true), 8);
        }

        LinearLayout progress = ui.row();
        int elapsed = project.elapsedPercent(now);
        progress.addView(ui.text(elapsed + "% of time used", 12, ACCENT_BLUE, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        progress.addView(ui.text(currency.format(BigDecimal.valueOf(project.cents, 2)), 13, INK, true));
        ui.add(card, progress, 11);
        ProgressBar bar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(elapsed);
        bar.setProgressTintList(ColorStateList.valueOf(ui.foreground(ACCENT_BLUE)));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(activity.getColor(R.color.cg_ring_track)));
        LinearLayout.LayoutParams barSize = new LinearLayout.LayoutParams(-1, dp(8));
        barSize.topMargin = dp(6);
        card.addView(bar, barSize);
        ui.makeClickable(card, () -> edit(project));
        ui.add(content, card, 8);
    }
    private static List<Project> orderedProjects(List<Project> projects) {
        List<Project> ordered = new ArrayList<>(projects);
        ordered.sort(Comparator.comparing((Project project) -> project.due)
                .thenComparing(project -> project.title));
        return ordered;
    }

    static NumberFormat pesoFormat() {
        DecimalFormat format = (DecimalFormat) NumberFormat.getCurrencyInstance(Locale.forLanguageTag("en-PH"));
        format.setCurrency(Currency.getInstance("PHP"));
        DecimalFormatSymbols symbols = format.getDecimalFormatSymbols();
        symbols.setCurrencySymbol("₱");
        format.setDecimalFormatSymbols(symbols);
        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        return format;
    }

    static BigDecimal totalFees(List<Project> projects, boolean paid) {
        BigDecimal total = BigDecimal.ZERO;
        for (Project project : projects) {
            if (project.paid == paid) total = total.add(BigDecimal.valueOf(project.cents, 2));
        }
        return total;
    }

    private void edit(Project existing) {
        LinearLayout fields = ui.dialogContent();
        int plainText = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
        EditText name = field(fields, "Project name", existing == null ? "" : existing.title, plainText, 80);
        EditText client = field(fields, "Client", existing == null ? "" : existing.client, plainText, 80);

        EditText description = new EditText(activity);
        description.setHint("Description (optional)");
        description.setInputType(plainText | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        description.setGravity(Gravity.TOP | Gravity.START);
        ui.styleField(description);
        description.setMinLines(2);
        description.setMaxLines(5);
        if (existing != null) description.setText(existing.description);
        ui.add(fields, description, 10);

        DeadlineField deadline = new DeadlineField(existing == null ? LocalDate.now() : existing.due);
        ui.add(fields, deadline.button, 10);


        EditText fee = field(fields, "Fee (₱)",
                existing == null ? "0.00" : BigDecimal.valueOf(existing.cents, 2).toPlainString(),
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL, 13);

        CheckBox paid = new CheckBox(activity);
        paid.setText("Payment received");
        paid.setChecked(existing != null && existing.paid);
        paid.setTextColor(ui.foreground(DashboardSurface.INK));
        paid.setButtonTintList(android.content.res.ColorStateList.valueOf(ui.foreground(ACCENT_BLUE)));
        ui.add(fields, paid, 6);

        CheckBox completed = new CheckBox(activity);
        if (existing != null) {
            completed.setText("Project completed");
            completed.setChecked(existing.completed);
            completed.setTextColor(ui.foreground(INK));
            completed.setButtonTintList(ColorStateList.valueOf(ui.foreground(ACCENT_BLUE)));
            ui.add(fields, completed, 6);
        }

        AlertDialog.Builder builder = ui.dialog(existing == null ? "Add project" : "Edit project",
                "work", ACCENT_BLUE, fields)
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", null);
        if (existing != null) builder.setNeutralButton("Delete", null);
        AlertDialog editor = ui.showDialog(builder, ACCENT_BLUE);
        editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String title = name.getText().toString().trim();
            if (title.isEmpty()) {
                name.setError("Enter a project name.");
                return;
            }
            String clientName = client.getText().toString().trim();
            if (clientName.isEmpty()) {
                client.setError("Enter a client name.");
                return;
            }

            long cents;
            try {
                cents = parseFee(fee.getText().toString());
            } catch (IllegalArgumentException exception) {
                fee.setError(exception.getMessage());
                return;
            }

            String id = existing == null ? UUID.randomUUID().toString() : existing.id;
            if (existing != null) projects.remove(existing);
            Instant start = existing == null ? Instant.now() : existing.startedAt;
            projects.add(new Project(id, title, clientName, deadline.value, start, completed.isChecked(),
                    cents, paid.isChecked(), description.getText().toString().trim()));
            save();
            editor.dismiss();
            refresh();
        });
        if (existing != null) {
            editor.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view ->
                    new AlertDialog.Builder(activity)
                            .setTitle("Delete this project?")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Delete", (dialog, which) -> {
                                projects.remove(existing);
                                save();
                                editor.dismiss();
                                refresh();
                            })
                            .show());
        }
    }

    static long parseFee(String raw) {
        String value = raw.trim().replace(',', '.');
        if (!value.matches("[0-9]{1,13}([.][0-9]{1,2})?")) {
            throw new IllegalArgumentException("Enter a non-negative fee with up to two decimal places.");
        }
        return new BigDecimal(value).movePointRight(2).longValueExact();
    }

    private EditText field(LinearLayout fields, String label, String value, int inputType, int limit) {
        TextView caption = ui.text(label, 13, MUTED, true);
        ui.add(fields, caption, fields.getChildCount() == 0 ? 0 : 10);
        EditText edit = new EditText(activity);
        edit.setId(View.generateViewId());
        caption.setLabelFor(edit.getId());
        edit.setInputType(inputType);
        edit.setSingleLine(true);
        edit.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
        edit.setText(value);
        ui.styleField(edit);
        ui.add(fields, edit, 4);
        return edit;
    }

    private final class DeadlineField {
        private LocalDate value;
        private final Button button;

        DeadlineField(LocalDate initial) {
            value = initial;
            button = new Button(activity);
            ui.stylePicker(button, "calendar", ACCENT_BLUE, DashboardSurface.SOFT_ACCENT_BLUE);
            updateLabel();
            button.setOnClickListener(view ->
                    new DatePickerDialog(activity, (picker, year, month, day) -> {
                        value = LocalDate.of(year, month + 1, day);
                        updateLabel();
                    }, value.getYear(), value.getMonthValue() - 1, value.getDayOfMonth()).show());
        }

        private void updateLabel() {
            button.setText("Deadline  " + value.format(DATE_FORMAT));
        }
    }

    private void load() {
        String saved = preferences.getString("projects", null);
        if (saved == null) {
            projects.add(new Project("demo-1", "Portfolio Redesign", "Studio North",
                    LocalDate.now().plusDays(7), Instant.now(), false, 850_000, false, ""));
            save();
            return;
        }
        Instant loadedAt = Instant.now();
        boolean migrated = false;
        try {
            JSONArray array = new JSONArray(saved);
            for (int index = 0; index < array.length(); index++) {
                JSONObject row = array.getJSONObject(index);
                long startMillis = row.optLong("startedAt", loadedAt.toEpochMilli());
                migrated |= !row.has("startedAt");
                projects.add(new Project(row.getString("id"), row.getString("title"),
                        row.getString("client"), LocalDate.parse(row.getString("due")),
                        Instant.ofEpochMilli(startMillis),
                        row.optBoolean("completed", row.optInt("progress", 0) >= 100),
                        row.getLong("cents"), row.getBoolean("paid"), row.optString("description", "")));
            }
        } catch (JSONException exception) {
            throw new IllegalStateException("Could not read freelance projects.", exception);
        }
        if (migrated) save();
    }

    private void save() {
        JSONArray array = new JSONArray();
        try {
            for (Project project : projects) {
                array.put(new JSONObject().put("id", project.id)
                        .put("title", project.title)
                        .put("client", project.client)
                        .put("description", project.description)
                        .put("due", project.due.toString())
                        .put("startedAt", project.startedAt.toEpochMilli())
                        .put("completed", project.completed)
                        .put("cents", project.cents)
                        .put("paid", project.paid));
            }
        } catch (JSONException exception) {
            throw new IllegalStateException("Could not save freelance projects.", exception);
        }
        preferences.edit().putString("projects", array.toString()).apply();
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    static final class Project {
        private final String id;
        final String title;
        private final String client;
        private final LocalDate due;
        private final Instant startedAt;
        private final boolean completed;
        private final long cents;
        private final boolean paid;
        private final String description;

        Project(String id, String title, String client, LocalDate due, Instant startedAt,
                boolean completed, long cents, boolean paid, String description) {
            this.id = id;
            this.description = description;
            this.title = title;
            this.client = client;
            this.due = due;
            this.startedAt = startedAt;
            this.completed = completed;
            this.cents = cents;
            this.paid = paid;
        }

        Instant deadline(ZoneId zone) {
            return due.plusDays(1).atStartOfDay(zone).toInstant();
        }

        int elapsedPercent(ZonedDateTime now) {
            Instant end = deadline(now.getZone());
            Instant current = now.toInstant();
            if (!current.isBefore(end)) return 100;
            if (!current.isAfter(startedAt) || !end.isAfter(startedAt)) return 0;
            double elapsed = current.toEpochMilli() - startedAt.toEpochMilli();
            double total = end.toEpochMilli() - startedAt.toEpochMilli();
            return Math.min(99, (int) (100.0 * elapsed / total));
        }
    }
}
