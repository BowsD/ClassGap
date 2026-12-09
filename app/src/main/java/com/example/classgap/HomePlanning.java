package com.example.classgap;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

final class HomePlanning {
    static final int TASK_ALLOWANCE_HOURS = 5;

    private HomePlanning() {}

    static List<CalendarSchedule.Gap> remainingGaps(List<CalendarSchedule.Event> appointments,
                                                   LocalDate date, int minute,
                                                   int dayStart, int dayEnd, int minimum) {
        List<CalendarSchedule.Gap> remaining = new ArrayList<>();
        for (CalendarSchedule.Gap gap : CalendarSchedule.findGaps(
                appointments, date, dayStart, dayEnd, minimum)) {
            int start = Math.max(gap.start, minute);
            if (gap.end - start >= minimum) remaining.add(new CalendarSchedule.Gap(start, gap.end));
        }
        return remaining;
    }

    static Focus priority(List<CalendarSchedule.Event> appointments, List<TaskPlanner.Task> tasks,
                          ZonedDateTime now) {
        int minute = minuteOfDay(now);
        CalendarSchedule.Event currentClass = null;
        CalendarSchedule.Event nextClass = null;
        for (CalendarSchedule.Event appointment : appointments) {
            if (!"Class".equals(appointment.category) || !appointment.date.equals(now.toLocalDate())) {
                continue;
            }
            if (appointment.start <= minute && minute < appointment.end
                    && (currentClass == null || appointment.start < currentClass.start)) {
                currentClass = appointment;
            } else if (appointment.start > minute
                    && (nextClass == null || appointment.start < nextClass.start)) {
                nextClass = appointment;
            }
        }
        if (currentClass != null) return new Focus(currentClass, nextClass, null);

        TaskPlanner.Task firstTask = null;
        for (TaskPlanner.Task task : tasks) {
            if (!isPriorityTask(task, now)) continue;
            if (firstTask == null || task.deadline(now.getZone()).isBefore(firstTask.deadline(now.getZone()))) {
                firstTask = task;
            }
        }
        return new Focus(null, nextClass, firstTask);
    }

    static boolean isPriorityTask(TaskPlanner.Task task, ZonedDateTime now) {
        return !task.isDone() && !now.isBefore(task.deadline(now.getZone()).minusHours(TASK_ALLOWANCE_HOURS));
    }

    static int minuteOfDay(ZonedDateTime time) {
        return time.getHour() * 60 + time.getMinute();
    }

    static final class Focus {
        final CalendarSchedule.Event currentClass;
        final CalendarSchedule.Event nextClass;
        final TaskPlanner.Task task;

        Focus(CalendarSchedule.Event currentClass, CalendarSchedule.Event nextClass, TaskPlanner.Task task) {
            this.currentClass = currentClass;
            this.nextClass = nextClass;
            this.task = task;
        }
    }
}
