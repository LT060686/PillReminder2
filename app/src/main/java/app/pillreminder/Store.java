package app.pillreminder;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Все данные приложения: лекарства, журнал приёмов, настройки. */
public final class Store {
    private static final String PREFS = "pills_v2";
    private static final String KEY_MEDS = "meds";
    private static final String KEY_LOG = "log";
    private static final String KEY_NEXT_ID = "next_id";
    private static final String KEY_REPEAT = "repeat_min";
    private static final String KEY_SNOOZE = "snooze_min";

    public static final int MAX_REPEATS = 6;

    private static List<Med> meds;
    private static Map<String, Intake> log;

    private Store() {}

    private static SharedPreferences p(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static void ensure(Context c) {
        if (meds != null) return;
        meds = new ArrayList<>();
        log = new HashMap<>();
        try {
            JSONArray a = new JSONArray(p(c).getString(KEY_MEDS, "[]"));
            for (int i = 0; i < a.length(); i++) meds.add(Med.fromJson(a.getJSONObject(i)));
        } catch (JSONException ignored) {
        }
        try {
            JSONArray a = new JSONArray(p(c).getString(KEY_LOG, "[]"));
            for (int i = 0; i < a.length(); i++) {
                Intake in = Intake.fromJson(a.getJSONObject(i));
                log.put(in.key(), in);
            }
        } catch (JSONException ignored) {
        }
    }

    private static void persistMeds(Context c) {
        JSONArray a = new JSONArray();
        for (Med m : meds) {
            try {
                a.put(m.toJson());
            } catch (JSONException ignored) {
            }
        }
        p(c).edit().putString(KEY_MEDS, a.toString()).commit();
    }

    private static void persistLog(Context c) {
        long minDay = LocalDate.now().toEpochDay() - 400;
        JSONArray a = new JSONArray();
        Iterator<Map.Entry<String, Intake>> it = log.entrySet().iterator();
        while (it.hasNext()) {
            Intake in = it.next().getValue();
            if (in.day < minDay) {
                it.remove();
                continue;
            }
            try {
                a.put(in.toJson());
            } catch (JSONException ignored) {
            }
        }
        p(c).edit().putString(KEY_LOG, a.toString()).commit();
    }

    // ---------- Лекарства ----------

    public static synchronized List<Med> meds(Context c) {
        ensure(c);
        List<Med> list = new ArrayList<>(meds);
        list.sort((x, y) -> x.name.compareToIgnoreCase(y.name));
        return list;
    }

    public static synchronized Med med(Context c, int id) {
        ensure(c);
        for (Med m : meds) if (m.id == id) return m;
        return null;
    }

    public static synchronized void saveMed(Context c, Med m) {
        ensure(c);
        if (m.id == 0) {
            int n = p(c).getInt(KEY_NEXT_ID, 1);
            p(c).edit().putInt(KEY_NEXT_ID, n + 1).commit();
            m.id = n;
        }
        for (int i = 0; i < meds.size(); i++) {
            if (meds.get(i).id == m.id) {
                meds.set(i, m);
                persistMeds(c);
                return;
            }
        }
        meds.add(m);
        persistMeds(c);
    }

    public static synchronized void deleteMed(Context c, int id) {
        ensure(c);
        meds.removeIf(m -> m.id == id);
        log.values().removeIf(in -> in.medId == id);
        persistMeds(c);
        persistLog(c);
    }

    public static synchronized long earliestStart(Context c) {
        ensure(c);
        long min = Long.MAX_VALUE;
        for (Med m : meds) min = Math.min(min, m.startDay);
        return min;
    }

    // ---------- Журнал ----------

    public static synchronized Intake intake(Context c, int medId, long day, int minute) {
        ensure(c);
        return log.get(Intake.key(medId, day, minute));
    }

    public static synchronized void putIntake(Context c, Intake in) {
        ensure(c);
        log.put(in.key(), in);
        persistLog(c);
    }

    public static synchronized void removeIntake(Context c, int medId, long day, int minute) {
        ensure(c);
        log.remove(Intake.key(medId, day, minute));
        persistLog(c);
    }

    // ---------- Настройки ----------

    /** Через сколько минут повторять, если не отметили приём. 0 — не повторять. */
    public static int repeatMinutes(Context c) {
        return p(c).getInt(KEY_REPEAT, 10);
    }

    public static void setRepeatMinutes(Context c, int v) {
        p(c).edit().putInt(KEY_REPEAT, v).apply();
    }

    public static int snoozeMinutes(Context c) {
        return p(c).getInt(KEY_SNOOZE, 15);
    }

    public static void setSnoozeMinutes(Context c, int v) {
        p(c).edit().putInt(KEY_SNOOZE, v).apply();
    }
}
