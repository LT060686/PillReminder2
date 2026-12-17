package app.pillreminder;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Кнопки в уведомлении. */
public class ActionReceiver extends BroadcastReceiver {
    public static final String ACTION_TAKEN = "app.pillreminder.TAKEN";
    public static final String ACTION_SKIP = "app.pillreminder.SKIP";
    public static final String ACTION_SNOOZE = "app.pillreminder.SNOOZE";

    @Override
    public void onReceive(Context c, Intent intent) {
        int medId = intent.getIntExtra(AlarmScheduler.EXTRA_MED, -1);
        long day = intent.getLongExtra(AlarmScheduler.EXTRA_DAY, 0);
        int minute = intent.getIntExtra(AlarmScheduler.EXTRA_MIN, 0);
        String a = intent.getAction();

        if (ACTION_TAKEN.equals(a)) {
            Actions.taken(c, medId, day, minute);
        } else if (ACTION_SKIP.equals(a)) {
            Actions.skipped(c, medId, day, minute);
        } else if (ACTION_SNOOZE.equals(a)) {
            Notifications.cancel(c, Dose.notifId(medId, minute));
            AlarmScheduler.scheduleRepeat(c, medId, day, minute, Store.snoozeMinutes(c), 0);
        }
    }
}
