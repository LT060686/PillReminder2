package app.pillreminder;

import android.content.Context;

/** Отметки приёма — общие для экрана и для кнопок в уведомлении. */
public final class Actions {
    private Actions() {}

    public static void taken(Context c, int medId, long day, int minute) {
        Med m = Store.med(c, medId);
        finish(c, medId, minute);
        if (m == null) return;
        Intake prev = Store.intake(c, medId, day, minute);
        if (prev != null && prev.status == Intake.TAKEN) return;

        Store.putIntake(c, new Intake(medId, day, minute, Intake.TAKEN,
                System.currentTimeMillis()));
        if (m.trackStock) {
            m.stock = Math.max(0, m.stock - m.perDose);
            Store.saveMed(c, m);
            if (m.lowStock()) Notifications.showLowStock(c, m);
        }
    }

    public static void skipped(Context c, int medId, long day, int minute) {
        Med m = Store.med(c, medId);
        finish(c, medId, minute);
        if (m == null) return;
        Intake prev = Store.intake(c, medId, day, minute);
        if (prev != null && prev.status == Intake.TAKEN && m.trackStock) {
            m.stock += m.perDose;
            Store.saveMed(c, m);
        }
        Store.putIntake(c, new Intake(medId, day, minute, Intake.SKIPPED,
                System.currentTimeMillis()));
    }

    public static void undo(Context c, int medId, long day, int minute) {
        Med m = Store.med(c, medId);
        Intake prev = Store.intake(c, medId, day, minute);
        if (prev == null) return;
        Store.removeIntake(c, medId, day, minute);
        if (m != null && prev.status == Intake.TAKEN && m.trackStock) {
            m.stock += m.perDose;
            Store.saveMed(c, m);
        }
    }

    public static void refill(Context c, Med m, double amount) {
        m.stock = Math.max(0, m.stock + amount);
        Store.saveMed(c, m);
        Notifications.cancel(c, Notifications.lowStockId(m.id));
    }

    private static void finish(Context c, int medId, int minute) {
        AlarmScheduler.cancelRepeat(c, medId);
        Notifications.cancel(c, Dose.notifId(medId, minute));
    }
}
