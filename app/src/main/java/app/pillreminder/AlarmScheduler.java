package app.pillreminder;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Будильники: основной (следующий приём) и повтор (если не отметили). */
public final class AlarmScheduler {
    public static final String ACTION_DOSE = "app.pillreminder.DOSE";
    public static final String ACTION_REPEAT = "app.pillreminder.REPEAT";
    public static final String EXTRA_MED = "med";
    public static final String EXTRA_DAY = "day";
    public static final String EXTRA_MIN = "min";
    public static final String EXTRA_COUNT = "count";

    private AlarmScheduler() {}

    public static void schedule(Context c, Med m) {
        schedule(c, m, System.currentTimeMillis());
    }

    public static void schedule(Context c, Med m, long after) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        Dose next = m.enabled ? Schedule.next(m, after) : null;
        if (next == null) {
            am.cancel(pending(c, ACTION_DOSE, m.id, 0, 0, 0));
            if (!m.enabled) cancelRepeat(c, m.id);
            return;
        }
        setExact(c, am, next.millis(),
                pending(c, ACTION_DOSE, m.id, next.day(), next.minute, 0));
    }

    public static void rescheduleAll(Context c) {
        for (Med m : Store.meds(c)) schedule(c, m);
    }

    public static void scheduleRepeat(Context c, int medId, long day, int minute,
                                      int afterMinutes, int count) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        setExact(c, am, System.currentTimeMillis() + afterMinutes * 60_000L,
                pending(c, ACTION_REPEAT, medId, day, minute, count));
    }

    public static void cancelRepeat(Context c, int medId) {
        c.getSystemService(AlarmManager.class)
                .cancel(pending(c, ACTION_REPEAT, medId, 0, 0, 0));
    }

    public static void cancelAll(Context c, int medId) {
        c.getSystemService(AlarmManager.class)
                .cancel(pending(c, ACTION_DOSE, medId, 0, 0, 0));
        cancelRepeat(c, medId);
    }

    public static boolean canScheduleExact(Context c) {
        if (Build.VERSION.SDK_INT < 31) return true;
        return c.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }

    private static void setExact(Context c, AlarmManager am, long when, PendingIntent pi) {
        try {
            if (canScheduleExact(c)) {
                PendingIntent show = PendingIntent.getActivity(c, 0,
                        new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(when, show), pi);
                return;
            }
        } catch (SecurityException ignored) {
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
    }

    private static PendingIntent pending(Context c, String action, int medId,
                                         long day, int minute, int count) {
        Intent i = new Intent(c, AlarmReceiver.class)
                .setAction(action)
                .putExtra(EXTRA_MED, medId)
                .putExtra(EXTRA_DAY, day)
                .putExtra(EXTRA_MIN, minute)
                .putExtra(EXTRA_COUNT, count);
        return PendingIntent.getBroadcast(c, medId, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
