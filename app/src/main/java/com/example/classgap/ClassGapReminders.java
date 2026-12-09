package com.example.classgap;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.text.format.DateFormat;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ClassGapReminders extends BroadcastReceiver {
    private static final String CHANNEL = "upcoming_schedule";
    private static final String ALARM = "com.example.classgap.UPCOMING_REMINDER";
    static final String EXTRA_TAB = "reminderTab";
    static final String EXTRA_DATE = "reminderDate";
    private static final String DELIVERED = "delivered";
    private static final long LEAD_MS = 60 * 60 * 1000L;
    private static final int WEEKLY_LOOKAHEAD_DAYS = 7;

    static void createChannel(Context context) {
        NotificationChannel channel = new NotificationChannel(CHANNEL, "Upcoming schedule",
                NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription("Reminders for calendar activities and pending task deadlines");
        context.getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    static boolean notificationsAllowed(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        NotificationChannel channel = manager.getNotificationChannel(CHANNEL);
        return context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED
                && manager.areNotificationsEnabled()
                && (channel == null || channel.getImportance() != NotificationManager.IMPORTANCE_NONE);
    }

    static void refresh(Context context) {
        update(context, false);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        update(context, ALARM.equals(intent.getAction()));
    }

    private static void update(Context context, boolean deliver) {
        AlarmManager alarms = context.getSystemService(AlarmManager.class);
        PendingIntent trigger = PendingIntent.getBroadcast(context, 0,
                new Intent(context, ClassGapReminders.class).setAction(ALARM), PendingIntent.FLAG_IMMUTABLE);
        if (!notificationsAllowed(context)) {
            alarms.cancel(trigger);
            return;
        }
        createChannel(context);

        ZonedDateTime now = ZonedDateTime.now();
        long nowMillis = now.toInstant().toEpochMilli();
        List<WeeklyClassSchedule.Entry> weekly = WeeklyClassSchedule.readWeeklyClasses(context);
        List<Reminder> upcoming = upcoming(context, now, weekly);
        SharedPreferences storage = context.getSharedPreferences("classgap_reminders", Context.MODE_PRIVATE);
        Set<String> previous = storage.getStringSet(DELIVERED, Set.of());
        Set<String> retained = new HashSet<>();
        long nextAlarm = Long.MAX_VALUE;
        for (Reminder item : upcoming) {
            long reminderTime = item.when.toInstant().toEpochMilli() - LEAD_MS;
            if (previous.contains(item.key)) {
                retained.add(item.key);
            } else if (deliver && reminderTime <= nowMillis) {
                postNotification(context, item);
                retained.add(item.key);
            } else {
                nextAlarm = Math.min(nextAlarm, reminderTime);
            }
        }
        if (!retained.equals(previous)) storage.edit().putStringSet(DELIVERED, retained).apply();

        if (!weekly.isEmpty()) {
            long recheck = now.toLocalDate().plusDays(WEEKLY_LOOKAHEAD_DAYS)
                    .atStartOfDay(now.getZone()).toInstant().toEpochMilli();
            nextAlarm = Math.min(nextAlarm, recheck);
        }
        if (nextAlarm == Long.MAX_VALUE) {
            alarms.cancel(trigger);
            return;
        }
        long triggerAt = Math.max(nowMillis + 1000L, nextAlarm);
        if (alarms.canScheduleExactAlarms()) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, trigger);
                return;
            } catch (SecurityException ignored) {
                // Exact alarm access can change between checking and scheduling.
            }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, trigger);
    }

    private static List<Reminder> upcoming(Context context, ZonedDateTime now,
                                           List<WeeklyClassSchedule.Entry> weekly) {
        List<Reminder> upcoming = new ArrayList<>();
        for (TaskPlanner.Task task : TaskPlanner.readTasks(context)) {
            ZonedDateTime deadline = task.deadline(now.getZone());
            if (!task.isDone() && deadline.isAfter(now)) {
                upcoming.add(new Reminder("task/" + task.id + "/" + deadline.toLocalDateTime(),
                        task.title, "Task due", deadline, 2));
            }
        }

        List<CalendarSchedule.Event> dated = CalendarSchedule.readEvents(context);
        Set<LocalDate> dates = new HashSet<>();
        LocalDate today = now.toLocalDate();
        for (CalendarSchedule.Event event : dated) {
            if (!event.date.isBefore(today)) dates.add(event.date);
        }
        if (!weekly.isEmpty()) {
            for (int i = 0; i <= WEEKLY_LOOKAHEAD_DAYS; i++) dates.add(today.plusDays(i));
        }
        Set<String> inactive = CalendarSchedule.readInactiveOccurrences(context);
        for (LocalDate date : dates) {
            for (CalendarSchedule.Event event : WeeklyClassSchedule.merge(date, dated, weekly)) {
                String occurrence = CalendarSchedule.occurrenceKey(event);
                if (inactive.contains(occurrence)) continue;
                ZonedDateTime start = date.atTime(event.start / 60, event.start % 60).atZone(now.getZone());
                if (start.isAfter(now)) {
                    upcoming.add(new Reminder("calendar/" + occurrence + "/" + event.start, event.title,
                            event.category + " starts", start, 1));
                }
            }
        }
        return upcoming;
    }

    private static void postNotification(Context context, Reminder item) {
        if (!notificationsAllowed(context)) return;
        Intent openApp = new Intent(context, MainActivity.class)
                .setData(Uri.fromParts("classgap-reminder", item.key, null))
                .putExtra(EXTRA_TAB, item.tab)
                .putExtra(EXTRA_DATE, item.when.toLocalDate().toString())
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent open = PendingIntent.getActivity(context, item.tab, openApp,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String time = DateFormat.getTimeFormat(context).format(Date.from(item.when.toInstant()));
        Notification notification = new Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_classgap_monochrome)
                .setContentTitle(item.title)
                .setContentText(item.label + " at " + time)
                .setCategory(item.tab == 1 ? Notification.CATEGORY_EVENT : Notification.CATEGORY_REMINDER)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build();
        context.getSystemService(NotificationManager.class).notify(item.key, 0, notification);
    }

    private static final class Reminder {
        final String key;
        final String title;
        final String label;
        final ZonedDateTime when;
        final int tab;

        Reminder(String key, String title, String label, ZonedDateTime when, int tab) {
            this.key = key;
            this.title = title;
            this.label = label;
            this.when = when;
            this.tab = tab;
        }
    }
}