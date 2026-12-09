package com.example.classgap;

import android.app.TimePickerDialog;
import android.app.DatePickerDialog;
import android.graphics.Bitmap;
import android.content.SharedPreferences;
import android.content.Context;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;

import java.time.LocalTime;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.FormatStyle;
import java.time.format.DateTimeFormatter;

final class PlannerSettings {
    static final int DEFAULT_START = 8 * 60;
    static final int DEFAULT_END = 20 * 60;
    static final int DEFAULT_MINIMUM = 15;
    private static final int INK = 0xFF152651;
    private static final int MUTED = 0xFF4F6284;
    private static final int BLUE = 0xFF244BD7;
    private static final String PREFERENCES = "classgap_settings";
    private static final String PROFILE_SETUP_COMPLETE = "profileSetupComplete";
    private static final String FEMALE_AVATAR = "femaleAvatar";
    private static final String APPEARANCE = "appearanceMode";
    private static final String[] APPEARANCE_NAMES = {"System default", "Light (white)", "Dark (black)"};
    private static final int[] APPEARANCE_MODES = {
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
            AppCompatDelegate.MODE_NIGHT_NO,
            AppCompatDelegate.MODE_NIGHT_YES
    };

    private final MainActivity activity;
    private final DashboardSurface ui;
    private final SharedPreferences preferences;
    private final ScrollView screen;
    private final LinearLayout content;
    private Bitmap avatar;
    private static final DateTimeFormatter PROFILE_DATE = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM);

    PlannerSettings(MainActivity activity) {
        this.activity = activity;
        ui = new DashboardSurface(activity);
        preferences = activity.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
        screen = new ScrollView(activity);
        screen.setFillViewport(true);
        screen.setVisibility(View.GONE);
        content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(16));
        screen.addView(content);
        reloadAvatar();
    }

    static int savedAppearance(Context context) {
        return context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .getInt(APPEARANCE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    private int appearanceIndex() {
        int mode = savedAppearance(activity);
        for (int i = 0; i < APPEARANCE_MODES.length; i++) {
            if (APPEARANCE_MODES[i] == mode) return i;
        }
        return 0;
    }

    ScrollView view() {
        return screen;
    }

    String displayName() {
        return preferences.getString("displayName", "Darren");
    }

    boolean needsProfileSetup() {
        return !preferences.getBoolean(PROFILE_SETUP_COMPLETE, false);
    }

    String savedProfileName() {
        return preferences.getString("displayName", "");
    }

    boolean usesFemaleAvatar() {
        return preferences.getBoolean(FEMALE_AVATAR, false);
    }

    boolean hasCustomAvatar() {
        return avatar != null;
    }

    void saveSetup(String name, LocalDate birthday, boolean female, boolean keepCurrentAvatar) {
        if (!keepCurrentAvatar && hasCustomAvatar()) ProfileAvatar.reset(activity);
        preferences.edit()
                .putString("displayName", name)
                .putString("birthdate", birthday.toString())
                .putBoolean(FEMALE_AVATAR, keepCurrentAvatar ? usesFemaleAvatar() : female)
                .putBoolean(PROFILE_SETUP_COMPLETE, true)
                .apply();
        reloadAvatar();
    }

    void reloadAvatar() {
        avatar = ProfileAvatar.read(activity);
        refresh();
    }

    void showAvatar(ImageView image) {
        if (avatar == null) image.setImageResource(usesFemaleAvatar()
                ? R.drawable.classgap_student_avatar_female : R.drawable.classgap_student_avatar);
        else image.setImageBitmap(avatar);
    }

    LocalDate birthdate() {
        String saved = preferences.getString("birthdate", "");
        return saved.isEmpty() ? null : LocalDate.parse(saved);
    }
    int dayStart() {
        return preferences.getInt("dayStart", DEFAULT_START);
    }

    int dayEnd() {
        return preferences.getInt("dayEnd", DEFAULT_END);
    }

    int minimumGap() {
        return preferences.getInt("minimumGap", DEFAULT_MINIMUM);
    }

    void refresh() {
        content.removeAllViews();
        content.addView(ui.panelHero("Settings", "Profile and planning", "settings"));

        ui.add(content, ui.section("Profile"), 16);
        LinearLayout profile = ui.card(12);
        LinearLayout profileRow = ui.row();
        ImageView image = new ImageView(activity);
        image.setBackgroundResource(R.drawable.bg_classgap_avatar);
        showAvatar(image);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setClipToOutline(true);
        image.setContentDescription("Change avatar");
        image.setOnClickListener(view -> avatarOptions());
        profileRow.addView(image, new LinearLayout.LayoutParams(dp(52), dp(52)));
        LinearLayout profileDetails = ui.column();
        profileDetails.setPadding(dp(10), 0, dp(8), 0);
        profileDetails.addView(ui.text(displayName(), 17, INK, true));
        String username = preferences.getString("username", "");
        if (!username.isEmpty()) profileDetails.addView(ui.text("@" + username, 13, MUTED, false));
        LocalDate birthday = birthdate();
        if (birthday != null) {
            int age = Period.between(birthday, LocalDate.now()).getYears();
            profileDetails.addView(ui.text("Born " + birthday.format(PROFILE_DATE) + " · Age " + age,
                    12, MUTED, false));
        }
        profileRow.addView(profileDetails, new LinearLayout.LayoutParams(0, -2, 1));
        profile.addView(profileRow);
        String bio = preferences.getString("bio", "");
        if (!bio.isEmpty()) ui.add(profile, ui.text(bio, 14, INK, false), 9);

        LinearLayout profileActions = ui.row();
        ui.half(profileActions, ui.action("Edit profile", null, DashboardSurface.WHITE, BLUE,
                this::editProfile));
        ui.half(profileActions, ui.action("Change avatar", null, BLUE, 0xFFE9EFFF,
                this::avatarOptions));
        ui.add(profile, profileActions, 10);
        ui.add(content, profile, 6);

        ui.add(content, ui.section("Appearance"), 16);
        addPlanningSetting("App theme", APPEARANCE_NAMES[appearanceIndex()], "settings",
                DashboardSurface.ACCENT_BLUE, DashboardSurface.SOFT_ACCENT_BLUE, this::chooseAppearance);
        addPlanningSetting("Phone reminders",
                ClassGapReminders.notificationsAllowed(activity) ? "Allowed · one hour before" : "Tap to allow notifications",
                "bell", BLUE, 0xFFE8EEFF, activity::manageReminders);
        ui.add(content, ui.section("Gap Time Finder"), 16);
        addPlanningSetting("Planning hours", time(dayStart()) + " – " + time(dayEnd()),
                "calendar", BLUE, 0xFFE8EEFF, this::editHours);
        addPlanningSetting("Minimum gap", minimumGap() + " minutes", "time",
                DashboardSurface.ACCENT_BLUE, DashboardSurface.SOFT_ACCENT_BLUE, this::editMinimum);
    }

    private void chooseAppearance() {
        new AlertDialog.Builder(activity)
                .setTitle("App theme")
                .setSingleChoiceItems(APPEARANCE_NAMES, appearanceIndex(), (dialog, which) -> {
                    int mode = APPEARANCE_MODES[which];
                    preferences.edit().putInt(APPEARANCE, mode).apply();
                    dialog.dismiss();
                    activity.getDelegate().setLocalNightMode(mode);
                    refresh();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void addPlanningSetting(String label, String value, String symbol, int color, int tint,
                                    Runnable edit) {
        LinearLayout card = ui.card(12);
        LinearLayout line = ui.row();
        line.addView(ui.iconBadge(symbol, tint), new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout details = ui.column();
        details.setGravity(Gravity.CENTER_VERTICAL);
        details.setMinimumHeight(dp(47));
        details.setPadding(dp(9), 0, dp(5), 0);
        details.addView(ui.text(label, 15, INK, true));
        details.addView(ui.text(value, 13, MUTED, false));
        line.addView(details, new LinearLayout.LayoutParams(0, -2, 1));
        line.addView(ui.text("›", 20, BLUE, false));
        card.addView(line);
        ui.makeClickable(card, edit);
        ui.add(content, card, 7);
    }
    private void avatarOptions() {
        if (avatar == null) {
            activity.pickProfileAvatar();
            return;
        }
        new AlertDialog.Builder(activity).setTitle("Profile avatar")
                .setItems(new String[]{"Choose photo", "Use default avatar"}, (dialog, choice) -> {
                    if (choice == 0) activity.pickProfileAvatar();
                    else activity.resetProfileAvatar();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void editProfile() {
        LinearLayout fields = ui.dialogContent();
        EditText name = input(fields, "Name shown on Home", displayName(),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS, 48);
        EditText username = input(fields, "Username (optional)", preferences.getString("username", ""),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, 25);

        LocalDate[] date = {birthdate()};
        LinearLayout dateRow = ui.row();
        Button birthdayButton = new Button(activity);
        ui.stylePicker(birthdayButton, "calendar", BLUE, 0xFFEEF3FF);
        birthdayButton.setText(birthdateLabel(date[0]));
        birthdayButton.setOnClickListener(view -> {
            LocalDate initial = date[0] == null ? LocalDate.now().minusYears(18) : date[0];
            DatePickerDialog picker = new DatePickerDialog(activity, (widget, year, month, day) -> {
                date[0] = LocalDate.of(year, month + 1, day);
                birthdayButton.setText(birthdateLabel(date[0]));
            }, initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth());
            picker.getDatePicker().setMaxDate(System.currentTimeMillis());
            picker.show();
        });
        dateRow.addView(birthdayButton, new LinearLayout.LayoutParams(0, -2, 1));
        dateRow.addView(ui.action("Clear", null, BLUE, 0xFFEEF3FF, () -> {
            date[0] = null;
            birthdayButton.setText(birthdateLabel(null));
        }));
        ui.add(fields, dateRow, 10);

        int multiLine = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
        EditText bio = input(fields, "Bio (optional)", preferences.getString("bio", ""), multiLine, 240);
        bio.setSingleLine(false);
        bio.setInputType(multiLine);
        bio.setMinLines(2);
        bio.setGravity(Gravity.TOP | Gravity.START);

        AlertDialog editor = openEditor("Edit profile", "settings", BLUE, fields);
        editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String displayName = name.getText().toString().trim();
            if (displayName.isEmpty()) {
                name.setError("Enter a display name.");
                return;
            }
            String chosenUsername = username.getText().toString().trim();
            if (chosenUsername.startsWith("@")) chosenUsername = chosenUsername.substring(1);
            if (!chosenUsername.matches("[A-Za-z0-9._]{0,24}")) {
                username.setError("Use up to 24 letters, numbers, periods, or underscores.");
                return;
            }

            preferences.edit()
                    .putString("displayName", displayName)
                    .putString("username", chosenUsername)
                    .putString("birthdate", date[0] == null ? "" : date[0].toString())
                    .putString("bio", bio.getText().toString().trim())
                    .apply();
            editor.dismiss();
            refresh();
        });
    }

    private String birthdateLabel(LocalDate date) {
        return date == null ? "Set birthdate" : "Birthdate: " + date.format(PROFILE_DATE);
    }
    private void editHours() {
        LinearLayout form = ui.dialogContent();
        TimeField start = new TimeField("Start of day", dayStart());
        TimeField end = new TimeField("End of day", dayEnd());
        form.addView(start.button);
        ui.add(form, end.button, 8);
        TextView feedback = ui.text("", 13, 0xFF854A00, false);
        feedback.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        form.addView(feedback);

        AlertDialog editor = openEditor("Planning hours", "time", DashboardSurface.ACCENT_BLUE, form);
        editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            if (start.minute >= end.minute) {
                feedback.setText("End time must be after the start time on the same day.");
                return;
            }
            preferences.edit().putInt("dayStart", start.minute).putInt("dayEnd", end.minute).apply();
            editor.dismiss();
            refresh();
        });
    }

    private void editMinimum() {
        LinearLayout form = ui.dialogContent();
        EditText minutes = input(form, "Free block length in minutes",
                Integer.toString(minimumGap()), InputType.TYPE_CLASS_NUMBER, 3);
        AlertDialog editor = openEditor("Minimum gap", "time", DashboardSurface.ACCENT_BLUE, form);
        editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            try {
                int value = Integer.parseInt(minutes.getText().toString().trim());
                if (value < 1 || value > 720) throw new NumberFormatException();
                preferences.edit().putInt("minimumGap", value).apply();
                editor.dismiss();
                refresh();
            } catch (NumberFormatException exception) {
                minutes.setError("Enter a whole number from 1 to 720.");
            }
        });
    }

    private final class TimeField {
        private final Button button;
        private int minute;

        TimeField(String label, int initialMinute) {
            minute = initialMinute;
            button = new Button(activity);
            ui.stylePicker(button, "time", DashboardSurface.ACCENT_BLUE, DashboardSurface.SOFT_ACCENT_BLUE);
            button.setText(label + "  " + time(minute));
            button.setOnClickListener(view ->
                    new TimePickerDialog(activity, (picker, hour, minutes) -> {
                        minute = hour * 60 + minutes;
                        button.setText(label + "  " + time(minute));
                    }, minute / 60, minute % 60,
                            android.text.format.DateFormat.is24HourFormat(activity)).show());
        }
    }

    private AlertDialog openEditor(String title, String symbol, int accent, LinearLayout form) {
        return ui.showDialog(ui.dialog(title, symbol, accent, form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null), accent);
    }

    private EditText input(LinearLayout form, String label, String value, int inputType, int limit) {
        TextView caption = ui.text(label, 13, MUTED, true);
        ui.add(form, caption, form.getChildCount() == 0 ? 0 : 10);
        EditText field = new EditText(activity);
        field.setId(View.generateViewId());
        caption.setLabelFor(field.getId());
        field.setInputType(inputType);
        field.setSingleLine(true);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
        field.setText(value);
        ui.styleField(field);
        ui.add(form, field, 4);
        return field;
    }

    private String time(int minute) {
        String pattern = android.text.format.DateFormat.is24HourFormat(activity) ? "HH:mm" : "h:mm a";
        return LocalTime.of(minute / 60, minute % 60).format(DateTimeFormatter.ofPattern(pattern));
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
