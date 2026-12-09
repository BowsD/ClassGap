package com.example.classgap;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.app.AlarmManager;
import android.content.Intent;
import android.provider.Settings;
import android.animation.ValueAnimator;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.net.Uri;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.activity.OnBackPressedCallback;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import android.graphics.Typeface;
import android.widget.LinearLayout;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.ImageButton;
import android.widget.ImageView;

import androidx.appcompat.app.AlertDialog;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final String[] TABS = {
            "Home", "Calendar", "Acads", "Work", "Settings"
    };

    private static final long LAUNCH_GREETING_DURATION_MS = 2000L;
    private static final long PROFILE_WAVE_INTERVAL_MS = 5000L;
    private static boolean welcomedInThisProcess;
    private static final ExecutorService PROFILE_IO = Executors.newSingleThreadExecutor();
    private ActivityResultLauncher<String> avatarPicker;
    private ActivityResultLauncher<String> notificationPermission;
    private int selectedTab = 0;
    private CalendarSchedule schedule;
    private TaskPlanner taskPlanner;
    private WorkTracker workTracker;
    private PlannerSettings settings;
    private Typeface dashboardTypeface;
    private View launchGreeting;
    private ProfileSetup profileSetup;
    private boolean welcomePending;
    private View profileWave;
    private ObjectAnimator profileWaveAnimator;
    private boolean activityResumed;
    private boolean choosingAvatar;
    private final Runnable fadeLaunchGreeting = () -> {
        if (launchGreeting == null) return;
        if (ValueAnimator.areAnimatorsEnabled()) {
            launchGreeting.animate().alpha(0f).setDuration(180L)
                    .withEndAction(this::dismissLaunchGreeting).start();
        } else {
            dismissLaunchGreeting();
        }
    };
    private DashboardSurface appearance;
    private LinearLayout priorityCard;
    private ImageView priorityIcon;
    private TextView priorityTitle;
    private TextView priorityDetail;
    private int priorityDestination;
    private LocalDate displayedHomeDate;
    private boolean displayedOverdue;
    private final Handler homeClock = new Handler(Looper.getMainLooper());
    private final Runnable waveProfile = new Runnable() {
        @Override public void run() {
            if (!ValueAnimator.areAnimatorsEnabled()) return;
            profileWave.setPivotX(profileWave.getWidth() * 0.55f);
            profileWave.setPivotY(profileWave.getHeight() * 0.78f);
            profileWaveAnimator.start();
            homeClock.postDelayed(this, PROFILE_WAVE_INTERVAL_MS);
        }
    };
    private final Runnable homeTick = new Runnable() {
        @Override public void run() {
            if (selectedTab == 0 && schedule != null) {
                ZonedDateTime now = ZonedDateTime.now();
                if (!now.toLocalDate().equals(displayedHomeDate)
                        || displayedOverdue != taskPlanner.hasOverdue(now)) {
                    showDailyOverview();
                } else {
                    renderLiveHome(now, schedule.eventsOn(now.toLocalDate()), taskPlanner.pendingTasks());
                }
            } else if (selectedTab == 1 && schedule != null) {
                schedule.refreshFreeTime(ZonedDateTime.now());
            } else if (selectedTab == 3 && workTracker != null) {
                workTracker.refresh();
            }
            scheduleNextMinute();
        }
    };
    private static final String[] TAB_ICONS = {"home", "calendar", "book", "work", "settings"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        getDelegate().setLocalNightMode(PlannerSettings.savedAppearance(this));
        super.onCreate(savedInstanceState);
        removeLegacyClassroomConnection();
        avatarPicker = registerForActivityResult(new ActivityResultContracts.GetContent(), this::onAvatarPicked);
        notificationPermission = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), allowed -> {
                    ClassGapReminders.refresh(this);
                    settings.refresh();
                });
        ClassGapReminders.createChannel(this);
        setContentView(R.layout.activity_main);
        appearance = new DashboardSurface(this);

        View root = findViewById(R.id.main);
        View homeDashboard = findViewById(R.id.homeDashboard);
        dashboardTypeface = appearance.typeface();
        applyDashboardTypeface(homeDashboard);
        profileWave = findViewById(R.id.homeProfileWave);
        profileWaveAnimator = ObjectAnimator.ofFloat(profileWave, View.ROTATION,
                0f, -22f, 18f, -16f, 12f, 0f);
        profileWaveAnimator.setDuration(950L);
        View topSystemInset = findViewById(R.id.topSystemInset);
        FrameLayout screenContent = findViewById(R.id.screenContent);
        RadioGroup navigation = findViewById(R.id.bottomNavigation);
        WindowInsetsControllerCompat systemBars = WindowCompat.getInsetsController(getWindow(), root);
        systemBars.setAppearanceLightNavigationBars(!appearance.isDark());
        getWindow().setNavigationBarContrastEnforced(false);

        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, 0, bars.right, 0);
            android.view.ViewGroup.LayoutParams top = topSystemInset.getLayoutParams();
            if (top.height != bars.top) {
                top.height = bars.top;
                topSystemInset.setLayoutParams(top);
            }
            navigation.setPadding(dp(4), dp(3), dp(4), bars.bottom + dp(1));
            return insets;
        });

        settings = new PlannerSettings(this);
        schedule = new CalendarSchedule(this, settings);
        screenContent.addView(schedule.view(), new FrameLayout.LayoutParams(-1, -1));
        taskPlanner = new TaskPlanner(this);
        screenContent.addView(taskPlanner.view(), new FrameLayout.LayoutParams(-1, -1));
        workTracker = new WorkTracker(this);
        screenContent.addView(workTracker.view(), new FrameLayout.LayoutParams(-1, -1));
        screenContent.addView(settings.view(), new FrameLayout.LayoutParams(-1, -1));
        findViewById(R.id.homeProfileAvatar).setOnClickListener(view ->
                navigation.check(navigation.getChildAt(4).getId())
        );
        for (int id : new int[]{R.id.taskAssignment, R.id.taskPresentation, R.id.taskClient}) {
            findViewById(id).setSaveEnabled(false);
        }
        if (savedInstanceState != null) {
            selectedTab = savedInstanceState.getInt("selectedTab", 0);
            String date = savedInstanceState.getString("calendarDate");
            if (date != null) schedule.showDate(LocalDate.parse(date));
        }

        findViewById(R.id.availableGapCard).setOnClickListener(view ->
                schedule.showRemainingGaps(ZonedDateTime.now(), taskPlanner)
        );
        findViewById(R.id.viewAllSchedule).setOnClickListener(view -> {
            schedule.showDate(LocalDate.now());
            navigation.check(navigation.getChildAt(1).getId());
        });
        connectSummaryCards(navigation);
        decorateHome(navigation);
        ColorStateList tabColors = new ColorStateList(
                new int[][]{
                        new int[]{android.R.attr.state_checked},
                        new int[]{}
                },
                new int[]{getColor(R.color.cg_blue), getColor(R.color.cg_muted)}
        );

        for (int index = 0; index < TABS.length; index++) {
            RadioButton tab = new RadioButton(this);
            tab.setId(View.generateViewId());
            tab.setText(TABS[index]);
            tab.setTextColor(tabColors);
            tab.setTextSize(11);
            tab.setTypeface(dashboardTypeface);
            tab.setButtonDrawable(null);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(dp(3), dp(6), dp(3), dp(9));
            tab.setCompoundDrawablePadding(dp(3));
            StateListDrawable icon = new StateListDrawable();
            icon.addState(new int[]{android.R.attr.state_checked},
                    DashboardIcon.layered(TAB_ICONS[index], dp(24)));
            icon.addState(new int[0], new DashboardIcon(TAB_ICONS[index], dp(24), getColor(R.color.cg_muted)));
            tab.setCompoundDrawablesWithIntrinsicBounds(null, icon, null, null);

            StateListDrawable background = new StateListDrawable();
            LayerDrawable selected = new LayerDrawable(new Drawable[]{
                    rounded(Color.TRANSPARENT, 0), rounded(getColor(R.color.cg_blue), 2)
            });
            selected.setLayerWidth(1, dp(40));
            selected.setLayerHeight(1, dp(2));
            selected.setLayerGravity(1, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            selected.setLayerInsetBottom(1, dp(3));
            background.addState(new int[]{android.R.attr.state_checked}, selected);
            background.addState(new int[0], rounded(Color.TRANSPARENT, 12));
            tab.setBackground(new RippleDrawable(ColorStateList.valueOf(0x20244BD7),
                    background, rounded(Color.WHITE, 12)));

            int tabHeight = dp(58);
            navigation.addView(tab, new RadioGroup.LayoutParams(0, tabHeight, 1f));
        }

        navigation.setOnCheckedChangeListener((group, checkedId) -> {
            View checkedTab = group.findViewById(checkedId);
            if (checkedTab == null) {
                return;
            }

            selectedTab = group.indexOfChild(checkedTab);
            boolean isHome = selectedTab == 0;
            topSystemInset.setBackgroundColor(isHome ? 0xFF183254 : getColor(R.color.cg_background));
            systemBars.setAppearanceLightStatusBars(!isHome && !appearance.isDark());
            boolean isCalendar = selectedTab == 1;
            boolean isTasks = selectedTab == 2;
            boolean isWork = selectedTab == 3;
            boolean isSettings = selectedTab == 4;
            homeDashboard.setVisibility(isHome ? View.VISIBLE : View.GONE);
            schedule.view().setVisibility(isCalendar ? View.VISIBLE : View.GONE);
            taskPlanner.view().setVisibility(isTasks ? View.VISIBLE : View.GONE);
            workTracker.view().setVisibility(isWork ? View.VISIBLE : View.GONE);
            settings.view().setVisibility(isSettings ? View.VISIBLE : View.GONE);

            if (isHome) showDailyOverview();
            if (isTasks) taskPlanner.refresh();
            if (isWork) workTracker.refresh();
            if (isSettings) settings.refresh();
            updateProfileWave();
        });

        openReminderTab(getIntent(), navigation);
        navigation.check(navigation.getChildAt(selectedTab).getId());
        welcomePending = savedInstanceState == null || !welcomedInThisProcess;
        if (settings.needsProfileSetup()) {
            welcomePending = false;
            root.setVisibility(View.INVISIBLE);
            OnBackPressedCallback setupBack = new OnBackPressedCallback(true) {
                @Override
                public void handleOnBackPressed() {
                    profileSetup.back();
                }
            };
            profileSetup = new ProfileSetup(this, settings, savedInstanceState, () -> {
                ((ViewGroup) profileSetup.view().getParent()).removeView(profileSetup.view());
                profileSetup = null;
                setupBack.remove();
                welcomedInThisProcess = true;
                root.setVisibility(View.VISIBLE);
                navigation.check(navigation.getChildAt(0).getId());
                showDailyOverview();
                systemBars.setAppearanceLightNavigationBars(!appearance.isDark());
                systemBars.setAppearanceLightStatusBars(false);
                updateProfileWave();
            });
            getOnBackPressedDispatcher().addCallback(this, setupBack);
            addContentView(profileSetup.view(), new FrameLayout.LayoutParams(-1, -1));
            ViewCompat.requestApplyInsets(profileSetup.view());
            updateSetupSystemBars();
        }
    }

    private void removeLegacyClassroomConnection() {
        String store = "classgap_classroom";
        if (getSharedPreferences(store, MODE_PRIVATE).getAll().isEmpty()) return;
        android.app.job.JobScheduler jobs = getSystemService(android.app.job.JobScheduler.class);
        jobs.cancel(41701);
        jobs.cancel(41702);
        deleteSharedPreferences(store);
    }

    void updateSetupSystemBars() {
        if (profileSetup == null) return;
        WindowInsetsControllerCompat bars = WindowCompat.getInsetsController(getWindow(), profileSetup.view());
        boolean light = !profileSetup.showingHello() && !appearance.isDark();
        bars.setAppearanceLightStatusBars(light);
        bars.setAppearanceLightNavigationBars(light);
    }

    private void showLaunchGreeting(View dashboard) {
        FrameLayout hello = new FrameLayout(this);
        hello.setContentDescription(getString(R.string.launch_greeting));
        ImageView lettering = new ImageView(this);
        lettering.setImageResource(R.drawable.ic_launch_hello);
        lettering.setScaleType(ImageView.ScaleType.FIT_CENTER);
        lettering.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        hello.addView(lettering, new FrameLayout.LayoutParams(dp(230), dp(100), Gravity.CENTER));
        hello.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF091E56, 0xFF244BD7}));
        hello.setOnClickListener(view -> dismissLaunchGreeting());

        launchGreeting = hello;
        dashboard.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        addContentView(hello, new FrameLayout.LayoutParams(-1, -1));
        WindowInsetsControllerCompat systemBars = WindowCompat.getInsetsController(getWindow(), dashboard);
        systemBars.setAppearanceLightNavigationBars(false);
        systemBars.setAppearanceLightStatusBars(false);
    }

    private void updateLaunchGreetingTimer() {
        if (profileSetup != null) return;
        boolean visible = activityResumed && hasWindowFocus();
        if (visible && welcomePending) {
            welcomePending = false;
            showLaunchGreeting(findViewById(R.id.main));
        }
        View greeting = launchGreeting;
        if (greeting == null) return;
        greeting.removeCallbacks(fadeLaunchGreeting);
        if (visible) {
            greeting.postDelayed(fadeLaunchGreeting, LAUNCH_GREETING_DURATION_MS);
        } else {
            greeting.animate().withEndAction(null).cancel();
            greeting.setAlpha(1f);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        updateLaunchGreetingTimer();
    }

    private void dismissLaunchGreeting() {
        View greeting = launchGreeting;
        if (greeting == null) return;
        welcomedInThisProcess = true;
        launchGreeting = null;
        greeting.removeCallbacks(fadeLaunchGreeting);
        greeting.animate().cancel();
        if (greeting.getParent() instanceof ViewGroup) {
            ((ViewGroup) greeting.getParent()).removeView(greeting);
        }
        View dashboard = findViewById(R.id.main);
        dashboard.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        WindowInsetsControllerCompat systemBars = WindowCompat.getInsetsController(getWindow(), dashboard);
        systemBars.setAppearanceLightNavigationBars(!appearance.isDark());
        systemBars.setAppearanceLightStatusBars(selectedTab != 0 && !appearance.isDark());
        updateProfileWave();
    }

    private void updateProfileWave() {
        homeClock.removeCallbacks(waveProfile);
        profileWaveAnimator.cancel();
        profileWave.setRotation(0f);
        if (activityResumed && selectedTab == 0 && launchGreeting == null && profileSetup == null
                && ValueAnimator.areAnimatorsEnabled()) {
            homeClock.post(waveProfile);
        }
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        if (!choosingAvatar && launchGreeting == null && profileSetup == null) welcomePending = true;
    }

    @Override
    protected void onResume() {
        super.onResume();
        activityResumed = true;
        updateLaunchGreetingTimer();
        updateProfileWave();
        if (schedule != null) {
            if (selectedTab == 0) showDailyOverview();
            else if (selectedTab == 1) schedule.refreshFreeTime(ZonedDateTime.now());
        }
        ClassGapReminders.refresh(this);
        if (selectedTab == 4) settings.refresh();
        scheduleNextMinute();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        RadioGroup navigation = findViewById(R.id.bottomNavigation);
        openReminderTab(intent, navigation);
    }

    private void openReminderTab(Intent intent, RadioGroup navigation) {
        int tab = intent.getIntExtra(ClassGapReminders.EXTRA_TAB, -1);
        String date = intent.getStringExtra(ClassGapReminders.EXTRA_DATE);
        intent.removeExtra(ClassGapReminders.EXTRA_TAB);
        intent.removeExtra(ClassGapReminders.EXTRA_DATE);
        if (tab != 1 && tab != 2) return;
        selectedTab = tab;
        if (tab == 1) {
            LocalDate destination = LocalDate.now();
            if (date != null) {
                try {
                    destination = LocalDate.parse(date);
                } catch (java.time.format.DateTimeParseException ignored) {
                    // A stale link can fall back to today's schedule.
                }
            }
            schedule.showDate(destination);
        }
        navigation.check(navigation.getChildAt(tab).getId());
    }

    void manageReminders() {
        if (!ClassGapReminders.notificationsAllowed(this)) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED
                    && !getPreferences(MODE_PRIVATE).getBoolean("reminderPermissionAsked", false)) {
                getPreferences(MODE_PRIVATE).edit().putBoolean("reminderPermissionAsked", true).apply();
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
            } else {
                startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
            }
            return;
        }

        boolean precise = getSystemService(AlarmManager.class).canScheduleExactAlarms();
        AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                .setTitle("Phone reminders")
                .setMessage(precise ? "ClassGap will remind you about upcoming calendar activities and pending task deadlines one hour before they start or are due."
                        : "ClassGap schedules reminders one hour before a calendar activity or task deadline. Android may delay delivery. Enable precise timing for more timely reminders.")
                .setNegativeButton("Close", null);
        if (!precise) {
            dialog.setPositiveButton("Enable precise timing", (window, button) ->
                    startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.fromParts("package", getPackageName(), null))));
        }
        dialog.show();
    }

    @Override
    protected void onPause() {
        activityResumed = false;
        updateProfileWave();
        homeClock.removeCallbacks(homeTick);
        updateLaunchGreetingTimer();
        super.onPause();
    }

    private void scheduleNextMinute() {
        homeClock.removeCallbacks(homeTick);
        long delay = 60_000L - Math.floorMod(System.currentTimeMillis(), 60_000L);
        homeClock.postDelayed(homeTick, delay);
    }

    void pickProfileAvatar() {
        choosingAvatar = true;
        avatarPicker.launch("image/*");
    }

    void resetProfileAvatar() {
        PROFILE_IO.execute(() -> {
            ProfileAvatar.reset(getApplicationContext());
            runOnUiThread(this::refreshProfileAvatar);
        });
    }

    private void onAvatarPicked(Uri image) {
        choosingAvatar = false;
        if (image == null) return;
        PROFILE_IO.execute(() -> {
            try {
                ProfileAvatar.save(getApplicationContext(), image);
                runOnUiThread(this::refreshProfileAvatar);
            } catch (IOException | RuntimeException exception) {
                runOnUiThread(() -> {
                    if (!isDestroyed()) Toast.makeText(this, "Could not open that image.", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void refreshProfileAvatar() {
        if (isDestroyed() || settings == null) return;
        settings.reloadAvatar();
        settings.showAvatar(findViewById(R.id.homeProfileAvatar));
    }

    private void applyDashboardTypeface(View view) {
        if (view instanceof TextView) {
            TextView label = (TextView) view;
            Typeface original = label.getTypeface();
            label.setTypeface(dashboardTypeface, original == null ? Typeface.NORMAL : original.getStyle());
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int index = 0; index < group.getChildCount(); index++) {
                applyDashboardTypeface(group.getChildAt(index));
            }
        }
    }

    private void decorateHome(RadioGroup navigation) {
        findViewById(R.id.homeHeader).setBackground(new DashboardIcon.HeaderBackdrop());
        placeLayeredIcon(R.id.homeBrand, "school-brand", 40);
        TextView brand = findViewById(R.id.homeBrand);
        SpannableString brandText = new SpannableString("ClassGap");
        brandText.setSpan(new ForegroundColorSpan(0xFF9FD8FF), 5, 8, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        brand.setText(brandText);
        placeLayeredIcon(R.id.availableGapCard, "time", 28);
        placeIcon(R.id.homeScheduleHeading, "calendar", getColor(R.color.cg_blue), 19);
        placeIcon(R.id.homeWorkHeading, "work", Color.WHITE, 16);
        placeIcon(R.id.homeTasksHeading, "check", Color.WHITE, 16);
        addPriorityCard(navigation);

        ProgressBar progress = findViewById(R.id.homeProjectProgress);
        progress.setProgressDrawable(new DashboardIcon.Ring(getResources().getDisplayMetrics().density,
                getColor(R.color.cg_ring), getColor(R.color.cg_ring_track)));

        ImageButton bell = findViewById(R.id.homeDeadlineBell);
        bell.setOnClickListener(view -> {
            List<String> deadlines = taskPlanner.deadlineLines(ZonedDateTime.now());
            String message = deadlines.isEmpty()
                    ? "No task deadlines are overdue or due within the next three days."
                    : TextUtils.join("\n\n", deadlines);
            new AlertDialog.Builder(this)
                    .setTitle("Task deadlines")
                    .setMessage(message)
                    .setNeutralButton("Open Acads", (dialog, which) ->
                            navigation.check(navigation.getChildAt(2).getId()))
                    .setPositiveButton("Close", null)
                    .show();
        });
    }

    private void placeLayeredIcon(int viewId, String symbol, int size) {
        TextView label = findViewById(viewId);
        label.setCompoundDrawablesRelativeWithIntrinsicBounds(DashboardIcon.layered(symbol, dp(size)),
                null, null, null);
    }

    private void placeIcon(int viewId, String symbol, int color, int size) {
        TextView label = findViewById(viewId);
        label.setCompoundDrawablesRelativeWithIntrinsicBounds(
                new DashboardIcon(symbol, dp(size), color), null, null, null);
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(radius));
        return background;
    }

    private void showDailyOverview() {
        TextView profileName = findViewById(R.id.homeProfileName);
        settings.showAvatar(findViewById(R.id.homeProfileAvatar));
        String displayName = settings.displayName();
        profileName.setText(displayName.endsWith("!") ? displayName : displayName + "!");
        ZonedDateTime now = ZonedDateTime.now();
        LocalDate today = now.toLocalDate();
        displayedHomeDate = today;
        LinearLayout stats = findViewById(R.id.dailyStats);
        LinearLayout scheduleRows = findViewById(R.id.todayScheduleRows);
        stats.removeAllViews();
        scheduleRows.removeAllViews();

        int classes = 0;
        int workBlocks = 0;

        List<CalendarSchedule.Event> todayEvents = schedule.eventsOn(today);
        for (CalendarSchedule.Event event : todayEvents) {
            if (event.category.equals("Class")) classes++;
            else if (event.category.equals("Work")) workBlocks++;
        }
        List<CalendarSchedule.Event> rows = schedule.scheduleRows(today);
        for (int index = 0; index < rows.size(); index++) {
            addScheduleRow(scheduleRows, rows.get(index), index > 0, index < rows.size() - 1);
        }
        if (scheduleRows.getChildCount() == 0) {
            scheduleRows.addView(dashboardText("No activities scheduled today.", 13, 0xFF4F6284, false));
        }
        List<TaskPlanner.Task> pending = taskPlanner.pendingTasks();
        boolean hasOverdueTasks = taskPlanner.hasOverdue(now);
        displayedOverdue = hasOverdueTasks;

        addStatCard(stats, "school", String.valueOf(classes), "Classes today", 0xFF244BD7);
        addStatCard(stats, "work", String.valueOf(workBlocks), "Work blocks", 0xFF244BD7);
        addStatCard(stats, "check", String.valueOf(pending.size()), "Pending tasks", DashboardSurface.ACCENT_BLUE);
        addStatCard(
                stats, "progress",
                hasOverdueTasks ? "Review" : "On track",
                hasOverdueTasks ? "Overdue tasks" : "No overdue",
                DashboardSurface.ACCENT_BLUE
        );
        renderUpcomingTasks(pending);

        renderLiveHome(now, todayEvents, pending);
    }

    private void addPriorityCard(RadioGroup navigation) {
        DashboardSurface ui = new DashboardSurface(this);
        priorityCard = ui.card(11);
        priorityCard.setBackgroundResource(R.drawable.bg_classgap_feature);
        priorityCard.setElevation(dp(4));
        LinearLayout row = ui.row();
        priorityIcon = new ImageView(this);
        priorityIcon.setScaleType(ImageView.ScaleType.CENTER);
        priorityIcon.setBackground(rounded(0x3084C4FF, 12));
        priorityIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(priorityIcon, new LinearLayout.LayoutParams(dp(37), dp(37)));

        LinearLayout labels = ui.column();
        labels.setPadding(dp(8), 0, dp(4), 0);
        priorityTitle = ui.text("", 13, Color.WHITE, true);
        priorityDetail = ui.text("", 12, 0xFFE2EEFF, false);
        labels.addView(priorityTitle);
        labels.addView(priorityDetail);
        row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(ui.text("›", 19, 0xFFC4E4FF, true));
        priorityCard.addView(row);
        ui.makeClickable(priorityCard, () -> {
            if (priorityDestination == 1) schedule.showDate(LocalDate.now());
            navigation.check(navigation.getChildAt(priorityDestination).getId());
        });
        priorityCard.setVisibility(View.GONE);

        LinearLayout dashboard = findViewById(R.id.dashboardSections);
        View stats = findViewById(R.id.dailyStats);
        LinearLayout.LayoutParams position = new LinearLayout.LayoutParams(-1, -2);
        position.setMargins(dp(12), dp(10), dp(12), 0);
        dashboard.addView(priorityCard, dashboard.indexOfChild(stats) + 1, position);
    }

    private void renderLiveHome(ZonedDateTime now, List<CalendarSchedule.Event> events,
                                List<TaskPlanner.Task> pending) {
        int hour = now.getHour();
        TextView greeting = findViewById(R.id.homeGreeting);
        greeting.setText(hour < 12 ? "Good morning," : hour < 18 ? "Good afternoon," : "Good evening,");

        ImageButton bell = findViewById(R.id.homeDeadlineBell);
        String bellIcon = taskPlanner.deadlineLines(now).isEmpty() ? "bell" : "bell-alert";
        bell.setImageDrawable(DashboardIcon.layered(bellIcon, dp(25)));

        TextView gapCard = findViewById(R.id.availableGapCard);
        List<CalendarSchedule.Gap> remaining = schedule.remainingGaps(now);
        String label = "Available Gap";
        String value = "No gaps left";
        String description = "No remaining gaps today that meet the minimum length.";
        if (!remaining.isEmpty()) {
            CalendarSchedule.Gap first = remaining.get(0);
            String length = CalendarSchedule.duration(first.end - first.start);
            if (first.start == HomePlanning.minuteOfDay(now)) {
                value = length + " left";
                description = "Free now for " + length + ", until " + schedule.formatTime(first.end) + ".";
            } else {
                label = "Next available gap";
                value = schedule.formatTime(first.start);
                description = "Next available gap starts at " + value + " and lasts " + length + ".";
            }
        }
        SpannableString gap = new SpannableString(label + "\n" + value + "  ›");
        gap.setSpan(new RelativeSizeSpan(0.65f), 0, label.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        gap.setSpan(new StyleSpan(Typeface.BOLD), label.length() + 1, gap.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        gapCard.setText(gap);
        gapCard.setContentDescription("Available gap. " + description);

        HomePlanning.Focus focus = HomePlanning.priority(events, pending, now);
        renderPriority(focus, now);
        renderWorkProgress(now);
        schedule.refreshOpenGapDialog(now);
    }

    private void renderPriority(HomePlanning.Focus focus, ZonedDateTime now) {
        if (focus.currentClass != null) {
            showPriority("Class in progress", focus.currentClass.title
                    + " · Until " + schedule.formatTime(focus.currentClass.end), "school", 1);
        } else if (focus.task != null) {
            String title = focus.task.isOverdue(now) ? "Overdue task" : "Priority task";
            String detail = focus.task.title + " · Due " + taskPlanner.deadlineLabel(focus.task, now);
            if (focus.nextClass != null) {
                detail += "\nNext class at " + schedule.formatTime(focus.nextClass.start);
            }
            showPriority(title, detail, "task", 2);
        } else if (focus.nextClass != null) {
            showPriority("Next class", focus.nextClass.title + " · "
                    + schedule.formatRange(focus.nextClass.start, focus.nextClass.end), "school", 1);
        } else {
            showPriority("No priority right now", "View today's calendar.", "calendar", 1);
        }
    }

    private void showPriority(String title, String detail, String icon, int destination) {
        priorityDestination = destination;
        priorityTitle.setText(title);
        priorityDetail.setText(detail);
        priorityIcon.setImageDrawable(DashboardIcon.layered(icon, dp(24)));
        priorityCard.setVisibility(View.VISIBLE);
    }

    private void renderWorkProgress(ZonedDateTime now) {
        TextView percentage = findViewById(R.id.homeProjectPercentage);
        TextView details = findViewById(R.id.homeProjectDetails);
        ProgressBar progress = findViewById(R.id.homeProjectProgress);
        View ring = findViewById(R.id.homeProjectRing);
        WorkTracker.Project project = workTracker.featuredProject();
        if (project == null) {
            ring.setVisibility(View.GONE);
            details.setText("No projects yet.");
            return;
        }

        ring.setVisibility(View.VISIBLE);
        int elapsed = project.elapsedPercent(now);
        percentage.setText(elapsed + "%");
        percentage.setContentDescription(elapsed + " percent of time used");
        progress.setProgress(elapsed);
        details.setText(project.title + "\n" + WorkTracker.deadlineLabel(project) + "\nTime used");
    }

    private void connectSummaryCards(RadioGroup navigation) {
        findViewById(R.id.viewProjects).setOnClickListener(view ->
                navigation.check(navigation.getChildAt(3).getId())
        );

        findViewById(R.id.viewTasks).setOnClickListener(view ->
                navigation.check(navigation.getChildAt(2).getId())
        );

    }

    private void renderUpcomingTasks(List<TaskPlanner.Task> pending) {
        int[] slots = {R.id.taskAssignment, R.id.taskPresentation, R.id.taskClient};
        for (int index = 0; index < slots.length; index++) {
            CheckBox preview = findViewById(slots[index]);
            preview.setOnCheckedChangeListener(null);
            preview.setChecked(false);
            if (index >= pending.size()) {
                preview.setVisibility(View.GONE);
                continue;
            }
            TaskPlanner.Task task = pending.get(index);
            preview.setVisibility(View.VISIBLE);
            preview.setText(task.title);
            preview.setContentDescription("Complete " + task.title);
            preview.setOnCheckedChangeListener((button, checked) -> {
                if (checked) {
                    taskPlanner.setCompleted(task, true);
                    showDailyOverview();
                }
            });
        }
    }

    private void addStatCard(LinearLayout parent, String icon, String value, String label, int color) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setMinimumHeight(dp(72));
        card.setPadding(dp(4), dp(8), dp(4), dp(8));
        card.setBackgroundResource(R.drawable.bg_classgap_stat);

        android.widget.ImageView illustration = new android.widget.ImageView(this);
        illustration.setImageDrawable(DashboardIcon.layered(icon, dp(27)));
        illustration.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        card.addView(illustration, new LinearLayout.LayoutParams(dp(27), dp(27)));

        TextView number = dashboardText(value, 16, color, true);
        number.setGravity(Gravity.CENTER);
        card.addView(number);

        TextView caption = dashboardText(label, 11, 0xFF4F6284, false);
        caption.setGravity(Gravity.CENTER);
        card.addView(caption);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, 1f
        );
        if (parent.getChildCount() > 0) {
            params.setMarginStart(dp(6));
        }
        parent.addView(card, params);
    }

    private void addScheduleRow(LinearLayout parent, CalendarSchedule.Event event,
                                boolean hasPrevious, boolean hasNext) {
        boolean inactive = schedule.isInactive(event);
        int color = event.category.equals("Work") ? DashboardSurface.BLUE : DashboardSurface.ACCENT_BLUE;

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(44));

        View dot = new View(this);
        dot.setBackground(new DashboardIcon.Timeline(appearance.foreground(color),
                getColor(R.color.cg_timeline), hasPrevious, hasNext,
                getResources().getDisplayMetrics().density));
        dot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(dot, new LinearLayout.LayoutParams(dp(18), -1));

        LinearLayout details = appearance.column();
        details.setPaddingRelative(0, dp(5), dp(8), dp(5));
        details.addView(dashboardText(event.title, 13, inactive ? DashboardSurface.MUTED : DashboardSurface.INK, true));
        String status = inactive ? schedule.statusLabel(event) : event.category;
        details.addView(dashboardText(schedule.formatRange(event.start, event.end) + " · " + status,
                11, DashboardSurface.MUTED, false));
        row.addView(details, new LinearLayout.LayoutParams(0, -2, 1));

        String actionLabel = schedule.actionLabel(event);
        TextView action = appearance.action(actionLabel, null, color, 0xFFEEF3FF,
                () -> schedule.performAction(event, this::showDailyOverview));
        action.setTextSize(12);
        action.setMinimumWidth(dp(62));
        action.setContentDescription(actionLabel + ": " + event.title);
        row.addView(action, new LinearLayout.LayoutParams(-2, -2));

        parent.addView(row);
    }

    private TextView dashboardText(String value, int size, int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(appearance.foreground(color));
        text.setTypeface(dashboardTypeface, bold ? Typeface.BOLD : Typeface.NORMAL);
        return text;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }


    @Override
    protected void onSaveInstanceState(Bundle outState) {
        if (profileSetup != null) profileSetup.saveDraft(outState);
        outState.putInt("selectedTab", selectedTab);
        outState.putString("calendarDate", schedule.selectedDate().toString());
        super.onSaveInstanceState(outState);
    }
}
