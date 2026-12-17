package app.pillreminder;

import org.json.JSONException;
import org.json.JSONObject;

/** Отметка о приёме: принято или пропущено. */
public class Intake {
    public static final int TAKEN = 1;
    public static final int SKIPPED = 2;

    public int medId;
    public long day;      // epochDay
    public int minute;    // запланированное время
    public int status;
    public long at;       // когда отметили (мс)

    public Intake() {}

    public Intake(int medId, long day, int minute, int status, long at) {
        this.medId = medId;
        this.day = day;
        this.minute = minute;
        this.status = status;
        this.at = at;
    }

    public String key() {
        return key(medId, day, minute);
    }

    public static String key(int medId, long day, int minute) {
        return medId + ":" + day + ":" + minute;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("m", medId);
        o.put("d", day);
        o.put("t", minute);
        o.put("s", status);
        o.put("a", at);
        return o;
    }

    public static Intake fromJson(JSONObject o) {
        return new Intake(o.optInt("m"), o.optLong("d"), o.optInt("t"),
                o.optInt("s", TAKEN), o.optLong("a"));
    }
}
