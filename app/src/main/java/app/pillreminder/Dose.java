package app.pillreminder;

import java.time.LocalDate;
import java.time.ZoneId;

/** Конкретный приём: лекарство + дата + время. */
public class Dose {
    public final Med med;
    public final LocalDate date;
    public final int minute;
    public Intake intake;

    public Dose(Med med, LocalDate date, int minute) {
        this.med = med;
        this.date = date;
        this.minute = minute;
    }

    public long day() {
        return date.toEpochDay();
    }

    public long millis() {
        return date.atTime(minute / 60, minute % 60)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    public boolean due() {
        return millis() <= System.currentTimeMillis();
    }

    public boolean taken() {
        return intake != null && intake.status == Intake.TAKEN;
    }

    public int notifId() {
        return notifId(med.id, minute);
    }

    public static int notifId(int medId, int minute) {
        return medId * 2000 + minute;
    }
}
