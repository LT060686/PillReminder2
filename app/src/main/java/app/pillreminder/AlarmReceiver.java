package app.pillreminder;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import java.time.LocalDate;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        String action = intent.getAction();
        int medId = intent.getIntExtra(AlarmScheduler.EXTRA_MED, -1);
        long day = intent.getLongExtra(AlarmScheduler.EXTRA_DAY, 0);
        int minute = intent.getIntExtra(AlarmScheduler.EXTRA_MIN, 0);
        int count = intent.getIntExtra(AlarmScheduler.EXTRA_COUNT, 0);

        Med m = Store.med(c, medId);
        if (m == null) return;

        Dose dose = new Dose(m, LocalDate.ofEpochDay(day), minute);

        if (AlarmScheduler.ACTION_DOSE.equals(action)) {
            // Сразу ставим будильник на следующий приём.
            AlarmScheduler.schedule(c, m,
                    Math.max(System.currentTimeMillis(), dose.millis()) + 1000);
        } else if (!AlarmScheduler.ACTION_REPEAT.equals(action)) {
            AlarmScheduler.rescheduleAll(c);
            return;
        }

        if (!m.enabled) return;
        if (Store.intake(c, medId, day, minute) != null) return; // уже отметили

        Notifications.showDose(c, dose);

        int repeat = Store.repeatMinutes(c);
        if (repeat > 0 && count < Store.MAX_REPEATS) {
            AlarmScheduler.scheduleRepeat(c, medId, day, minute, repeat, count + 1);
        }
    }
}
