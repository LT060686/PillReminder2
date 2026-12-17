package app.pillreminder;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.widget.ImageView;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Цвета, иконки и форматирование. */
public final class Ui {
    public static final Locale RU = new Locale("ru", "RU");

    public static final int[] COLORS = {
            0xFF2E7D6B, 0xFF1E88E5, 0xFF8E24AA, 0xFFD81B60,
            0xFFE53935, 0xFFFB8C00, 0xFFF9A825, 0xFF43A047
    };

    public static final String[] FORMS = {"Таблетка", "Капсула", "Капли", "Сироп", "Укол", "Другое"};
    public static final int[] FORM_ICONS = {
            R.drawable.ic_form_pill, R.drawable.ic_form_capsule, R.drawable.ic_form_drops,
            R.drawable.ic_form_syrup, R.drawable.ic_form_injection, R.drawable.ic_form_other
    };

    public static final String[] DAY_SHORT = {"Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс"};

    public static final int GREEN = 0xFF2E9E5B;
    public static final int AMBER = 0xFFF2A900;
    public static final int RED = 0xFFE5484D;

    private Ui() {}

    public static int color(Med m) {
        return COLORS[Math.floorMod(m.color, COLORS.length)];
    }

    public static int icon(Med m) {
        return FORM_ICONS[Math.max(0, Math.min(FORM_ICONS.length - 1, m.form))];
    }

    /** Иконка формы лекарства в цветном кружке. */
    public static void styleIcon(ImageView iv, Med m) {
        int col = color(m);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor((col & 0x00FFFFFF) | 0x33000000);
        iv.setBackground(bg);
        iv.setImageResource(icon(m));
        iv.setImageTintList(ColorStateList.valueOf(col));
    }

    public static GradientDrawable circle(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    public static String time(int minute) {
        return String.format(Locale.US, "%02d:%02d", minute / 60, minute % 60);
    }

    public static String num(double v) {
        if (Math.abs(v - Math.rint(v)) < 0.001) return String.valueOf((long) Math.rint(v));
        return String.format(Locale.US, "%.1f", v).replace('.', ',');
    }

    public static String date(LocalDate d) {
        return d.format(DateTimeFormatter.ofPattern("d MMMM", RU));
    }

    public static String dateLong(LocalDate d) {
        return cap(d.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", RU)));
    }

    public static String dateShort(LocalDate d) {
        return d.format(DateTimeFormatter.ofPattern("dd.MM.yyyy", RU));
    }

    public static String cap(String s) {
        if (s == null || s.isEmpty()) return s;
        return s.substring(0, 1).toUpperCase(RU) + s.substring(1);
    }

    public static String daysText(int days) {
        days &= Med.ALL_DAYS;
        if (days == Med.ALL_DAYS) return "каждый день";
        if (days == Med.WEEKDAYS) return "по будням";
        if (days == Med.WEEKEND) return "по выходным";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 7; i++) {
            if ((days & (1 << i)) != 0) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(DAY_SHORT[i]);
            }
        }
        return sb.toString();
    }

    public static String timesText(Med m) {
        StringBuilder sb = new StringBuilder();
        for (int t : m.sortedTimes()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(time(t));
        }
        return sb.toString();
    }

    public static String timesPerDay(int n) {
        if (n % 10 == 1 && n % 100 != 11) return n + " раз в день";
        if (n % 10 >= 2 && n % 10 <= 4 && (n % 100 < 10 || n % 100 >= 20)) return n + " раза в день";
        return n + " раз в день";
    }

    public static String until(long millis) {
        long min = Math.max(0, (millis - System.currentTimeMillis()) / 60_000) + 1;
        if (min < 60) return "через " + min + " мин";
        long h = min / 60, m = min % 60;
        return m == 0 ? "через " + h + " ч" : "через " + h + " ч " + m + " мин";
    }

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static int attr(Context c, int attr) {
        TypedValue tv = new TypedValue();
        c.getTheme().resolveAttribute(attr, tv, true);
        return tv.data;
    }
}
