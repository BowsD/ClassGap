package com.example.classgap;

import android.app.DatePickerDialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;

final class ProfileSetup {
    private static final String STATE = "classgap.profileSetup";
    private static final int HELLO = 0;
    private static final int DETAILS = 1;
    private static final int AVATAR = 2;
    private static final int CUSTOM = 0;
    private static final int MALE = 1;
    private static final int FEMALE = 2;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM);

    private final MainActivity activity;
    private final PlannerSettings settings;
    private final DashboardSurface ui;
    private final ScrollView screen;
    private final boolean hasCustomAvatar;
    private final Runnable complete;
    private int step;
    private int avatarChoice;
    private String name;
    private LocalDate birthdate;
    private EditText nameField;

    ProfileSetup(MainActivity activity, PlannerSettings settings, Bundle state, Runnable complete) {
        this.activity = activity;
        this.settings = settings;
        this.complete = complete;
        ui = new DashboardSurface(activity);
        hasCustomAvatar = settings.hasCustomAvatar();
        avatarChoice = hasCustomAvatar ? CUSTOM : settings.usesFemaleAvatar() ? FEMALE : MALE;
        name = settings.savedProfileName();
        birthdate = settings.birthdate();
        Bundle draft = state == null ? null : state.getBundle(STATE);
        if (draft != null) {
            step = draft.getInt("step");
            name = draft.getString("name", "");
            avatarChoice = draft.getInt("avatar");
            String date = draft.getString("birthdate", "");
            birthdate = date.isEmpty() ? null : LocalDate.parse(date);
        }

        screen = new ScrollView(activity);
        screen.setFillViewport(true);
        screen.setFocusableInTouchMode(true);
        screen.setClickable(true);
        ViewCompat.setOnApplyWindowInsetsListener(screen, (view, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });
        render();
    }

    View view() {
        return screen;
    }

    boolean showingHello() {
        return step == HELLO;
    }

    void back() {
        if (step == HELLO) {
            activity.finish();
            return;
        }
        rememberName();
        hideKeyboard();
        step--;
        render();
    }

    void saveDraft(Bundle out) {
        rememberName();
        Bundle draft = new Bundle();
        draft.putInt("step", step);
        draft.putInt("avatar", avatarChoice);
        draft.putString("name", name);
        draft.putString("birthdate", birthdate == null ? "" : birthdate.toString());
        out.putBundle(STATE, draft);
    }

    private void render() {
        nameField = null;
        screen.removeAllViews();
        if (showingHello()) {
            screen.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{0xFF091E56, 0xFF244BD7}));
        } else {
            screen.setBackgroundColor(activity.getColor(R.color.cg_background));
        }
        LinearLayout body = ui.column();
        body.setGravity(Gravity.CENTER);
        body.setPadding(dp(24), dp(20), dp(24), dp(24));
        screen.addView(body, new ScrollView.LayoutParams(-1, -2));
        if (showingHello()) {
            ImageView hello = new ImageView(activity);
            hello.setImageResource(R.drawable.ic_launch_hello);
            hello.setContentDescription(activity.getString(R.string.launch_greeting));
            body.addView(hello, new LinearLayout.LayoutParams(dp(230), dp(100)));
            TextView welcome = ui.text("Welcome to ClassGap", 20, DashboardSurface.WHITE, true);
            welcome.setGravity(Gravity.CENTER);
            ui.add(body, welcome, 12);
            ui.add(body, primary("Get started", () -> {
                step = DETAILS;
                render();
            }), 28);
        } else {
            LinearLayout card = ui.card(20);
            body.addView(card, new LinearLayout.LayoutParams(-1, -2));
            if (step == DETAILS) showDetails(card);
            else showAvatars(card);
        }
        screen.scrollTo(0, 0);
        screen.requestFocus();
        activity.updateSetupSystemBars();
    }

    private void showDetails(LinearLayout card) {
        card.addView(ui.text("Your profile", 26, DashboardSurface.INK, true));
        TextView nameLabel = ui.text("Name", 14, DashboardSurface.INK, true);
        ui.add(card, nameLabel, 20);
        nameField = new EditText(activity);
        nameField.setId(View.generateViewId());
        nameLabel.setLabelFor(nameField.getId());
        nameField.setSingleLine(true);
        nameField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        nameField.setFilters(new InputFilter[]{new InputFilter.LengthFilter(60)});
        nameField.setHint("Your name");
        nameField.setText(name);
        ui.styleField(nameField);
        ui.add(card, nameField, 6);

        ui.add(card, ui.text("Birthdate", 14, DashboardSurface.INK, true), 16);
        Button birthday = new Button(activity);
        ui.stylePicker(birthday, "calendar", DashboardSurface.BLUE, 0xFFEEF3FF);
        ui.add(card, birthday, 6);
        TextView age = ui.text("", 14, DashboardSurface.MUTED, false);
        ui.add(card, age, 8);
        TextView error = ui.text("Choose your birthdate to continue.", 14, DashboardSurface.BLUE, true);
        error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        error.setVisibility(View.GONE);
        ui.add(card, error, 8);
        showBirthdate(birthday, age);
        birthday.setOnClickListener(view -> {
            hideKeyboard();
            LocalDate today = LocalDate.now();
            LocalDate initial = birthdate == null ? today.minusYears(18) : birthdate;
            DatePickerDialog picker = new DatePickerDialog(activity, (widget, year, month, day) -> {
                birthdate = LocalDate.of(year, month + 1, day);
                error.setVisibility(View.GONE);
                showBirthdate(birthday, age);
            }, initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth());
            picker.getDatePicker().setMaxDate(today.atTime(12, 0).atZone(ZoneId.systemDefault())
                    .toInstant().toEpochMilli());
            picker.show();
        });
        ui.add(card, primary("Next", () -> {
            rememberName();
            if (name.isEmpty()) {
                nameField.setError("Enter your name.");
                nameField.requestFocus();
                return;
            }
            if (birthdate == null || birthdate.isAfter(LocalDate.now())) {
                error.setVisibility(View.VISIBLE);
                return;
            }
            hideKeyboard();
            step = AVATAR;
            render();
        }), 20);
        addBack(card);
    }

    private void showBirthdate(Button picker, TextView age) {
        picker.setText(birthdate == null ? "Choose birthdate" : birthdate.format(DATE));
        age.setText(birthdate == null ? "Age appears after you choose a birthdate."
                : "Age " + Period.between(birthdate, LocalDate.now()).getYears());
    }

    private void showAvatars(LinearLayout card) {
        card.addView(ui.text("Choose your avatar", 26, DashboardSurface.INK, true));
        RadioGroup choices = new RadioGroup(activity);
        choices.setOrientation(RadioGroup.VERTICAL);
        addChoice(choices, MALE, "Male avatar", R.drawable.classgap_student_avatar);
        addChoice(choices, FEMALE, "Female avatar", R.drawable.classgap_student_avatar_female);
        if (hasCustomAvatar) addChoice(choices, CUSTOM, "Keep current avatar", 0);
        choices.check(choiceId(avatarChoice));
        choices.setOnCheckedChangeListener((group, id) -> avatarChoice = id - choiceId(0));
        ui.add(card, choices, 10);
        ui.add(card, primary("Open Home", () -> {
            settings.saveSetup(name, birthdate, avatarChoice == FEMALE, avatarChoice == CUSTOM);
            complete.run();
        }), 20);
        addBack(card);
    }

    private void addChoice(RadioGroup choices, int value, String label, int drawable) {
        RadioButton button = new RadioButton(activity);
        button.setId(choiceId(value));
        button.setText(label);
        button.setTextColor(ui.foreground(DashboardSurface.INK));
        button.setTypeface(ui.typeface());
        button.setTextSize(15);
        button.setMinHeight(dp(76));
        button.setPadding(dp(10), dp(6), dp(10), dp(6));
        ImageView preview = new ImageView(activity);
        if (drawable == 0) settings.showAvatar(preview);
        else preview.setImageResource(drawable);
        android.graphics.drawable.Drawable avatar = preview.getDrawable().mutate();
        avatar.setBounds(0, 0, dp(60), dp(60));
        button.setCompoundDrawablesRelative(null, null, avatar, null);
        button.setCompoundDrawablePadding(dp(8));
        choices.addView(button, new RadioGroup.LayoutParams(-1, -2));
    }

    private int choiceId(int choice) {
        return 0x1000 + choice;
    }

    private View primary(String label, Runnable action) {
        return ui.action(label, null, DashboardSurface.WHITE, DashboardSurface.BLUE, action);
    }

    private void addBack(LinearLayout card) {
        ui.add(card, ui.action("Back", null, DashboardSurface.BLUE, 0xFFEEF3FF, this::back), 8);
    }

    private void rememberName() {
        if (nameField != null) name = nameField.getText().toString().trim();
    }

    private void hideKeyboard() {
        if (nameField != null) {
            activity.getSystemService(InputMethodManager.class)
                    .hideSoftInputFromWindow(nameField.getWindowToken(), 0);
            nameField.clearFocus();
        }
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
