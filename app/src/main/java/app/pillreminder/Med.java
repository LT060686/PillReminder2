package app.pillreminder;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Лекарство и его расписание. */
public class Med {
    public static final int ALL_DAYS = 127;   // бит 0 = Пн ... бит 6 = Вс
    public static final int WEEKDAYS = 31;
    public static final int WEEKEND = 96;

    public int id;
    public String name = "";
    public String dose = "";
    public int form = 0;
    public int color = 0;
    /** Время приёма в минутах от начала суток. */
    public List<Integer> times = new ArrayList<>();
    public int days = ALL_DAYS;
    /** Дата начала и окончания курса (epochDay). 0 у окончания — без срока. */
    public long startDay;
    public long endDay = 0;
    public boolean enabled = true;

    public boolean trackStock = false;
    public double stock = 0;
    public double perDose = 1;
    public double lowThreshold = 5;

    public String notes = "";

    public static Med newDefault() {
        Med m = new Med();
        m.startDay = LocalDate.now().toEpochDay();
        m.times.add(9 * 60);
        return m;
    }

    public boolean scheduledOn(LocalDate d) {
        if (!enabled || times.isEmpty()) return false;
        long e = d.toEpochDay();
        if (e < startDay) return false;
        if (endDay > 0 && e > endDay) return false;
        int bit = 1 << (d.getDayOfWeek().getValue() - 1);
        return (days & bit) != 0;
    }

    public boolean lowStock() {
        return trackStock && stock <= lowThreshold;
    }

    public List<Integer> sortedTimes() {
        List<Integer> t = new ArrayList<>(times);
        Collections.sort(t);
        return t;
    }

    /** Примерно на сколько дней хватит запаса, -1 если неизвестно. */
    public int daysLeft() {
        if (!trackStock || perDose <= 0 || times.isEmpty()) return -1;
        int activeDays = Integer.bitCount(days & ALL_DAYS);
        if (activeDays == 0) return -1;
        double perDay = times.size() * perDose * activeDays / 7.0;
        return (int) Math.floor(stock / perDay);
    }

    public Med copy() {
        try {
            return fromJson(toJson());
        } catch (JSONException e) {
            return this;
        }
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("name", name);
        o.put("dose", dose);
        o.put("form", form);
        o.put("color", color);
        JSONArray t = new JSONArray();
        for (int x : times) t.put(x);
        o.put("times", t);
        o.put("days", days);
        o.put("startDay", startDay);
        o.put("endDay", endDay);
        o.put("enabled", enabled);
        o.put("trackStock", trackStock);
        o.put("stock", stock);
        o.put("perDose", perDose);
        o.put("lowThreshold", lowThreshold);
        o.put("notes", notes);
        return o;
    }

    public static Med fromJson(JSONObject o) {
        Med m = new Med();
        m.id = o.optInt("id");
        m.name = o.optString("name", "");
        m.dose = o.optString("dose", "");
        m.form = o.optInt("form", 0);
        m.color = o.optInt("color", 0);
        JSONArray t = o.optJSONArray("times");
        if (t != null) for (int i = 0; i < t.length(); i++) m.times.add(t.optInt(i));
        m.days = o.optInt("days", ALL_DAYS);
        m.startDay = o.optLong("startDay", LocalDate.now().toEpochDay());
        m.endDay = o.optLong("endDay", 0);
        m.enabled = o.optBoolean("enabled", true);
        m.trackStock = o.optBoolean("trackStock", false);
        m.stock = o.optDouble("stock", 0);
        m.perDose = o.optDouble("perDose", 1);
        m.lowThreshold = o.optDouble("lowThreshold", 5);
        m.notes = o.optString("notes", "");
        return m;
    }
}
