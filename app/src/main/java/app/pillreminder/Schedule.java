package app.pillreminder;

import android.content.Context;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Расчёт приёмов на день, следующего приёма и статистики. */
public final class Schedule {
    private Schedule() {}

    public static List<Dose> dosesFor(Context c, LocalDate date) {
        List<Dose> out = new ArrayList<>();
        long day = date.toEpochDay();
        for (Med m : Store.meds(c)) {
            if (!m.scheduledOn(date)) continue;
            for (int t : m.sortedTimes()) {
                Dose d = new Dose(m, date, t);
                d.intake = Store.intake(c, m.id, day, t);
                out.add(d);
            }
        }
        out.sort((a, b) -> a.minute != b.minute
                ? Integer.compare(a.minute, b.minute)
                : a.med.name.compareToIgnoreCase(b.med.name));
        return out;
    }

    /** Ближайший приём этого лекарства позже момента after. */
    public static Dose next(Med m, long after) {
        LocalDate today = LocalDate.now();
        List<Integer> times = m.sortedTimes();
        for (int i = -1; i < 400; i++) {
            LocalDate d = today.plusDays(i);
            if (!m.scheduledOn(d)) continue;
            for (int t : times) {
                Dose x = new Dose(m, d, t);
                if (x.millis() > after) return x;
            }
        }
        return null;
    }

    /** {сколько приёмов уже должно было быть, сколько из них принято}. */
    public static int[] dayStat(Context c, LocalDate date) {
        int due = 0, taken = 0;
        for (Dose d : dosesFor(c, date)) {
            if (d.intake == null && !d.due()) continue;
            due++;
            if (d.taken()) taken++;
        }
        return new int[]{due, taken};
    }

    /** Процент принятых за последние N дней (включая сегодня), -1 если данных нет. */
    public static int adherence(Context c, int days) {
        int due = 0, taken = 0;
        LocalDate today = LocalDate.now();
        for (int i = 0; i < days; i++) {
            int[] s = dayStat(c, today.minusDays(i));
            due += s[0];
            taken += s[1];
        }
        if (due == 0) return -1;
        return Math.round(taken * 100f / due);
    }

    /** Сколько дней подряд все приёмы приняты. */
    public static int streak(Context c) {
        long earliest = Store.earliestStart(c);
        LocalDate today = LocalDate.now();
        int streak = 0;
        int[] s = dayStat(c, today);
        if (s[0] > 0 && s[0] == s[1]) streak++;
        for (int i = 1; i < 400; i++) {
            LocalDate d = today.minusDays(i);
            if (d.toEpochDay() < earliest) break;
            s = dayStat(c, d);
            if (s[0] == 0) continue;
            if (s[0] == s[1]) streak++;
            else break;
        }
        return streak;
    }
}
