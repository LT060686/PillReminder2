package app.pillreminder;

import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class EditMedActivity extends AppCompatActivity {
    public static final String EXTRA_ID = "med_id";

    private Med m;
    private boolean isNew;

    private TextInputLayout nameLayout;
    private TextInputEditText name, dose, stock, perDose, low, notes;
    private ChipGroup formGroup, timesGroup, daysGroup;
    private LinearLayout colorRow, stockBox;
    private MaterialSwitch stockSwitch;
    private MaterialButton startBtn, endBtn, endClear;
    private final List<Integer> times = new ArrayList<>();
    private final Chip[] dayChips = new Chip[7];
    private final Chip[] formChips = new Chip[Ui.FORMS.length];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit);

        int id = getIntent().getIntExtra(EXTRA_ID, 0);
        Med src = id == 0 ? null : Store.med(this, id);
        isNew = src == null;
        m = isNew ? Med.newDefault() : src.copy();
        times.addAll(m.times);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(isNew ? "Новое лекарство" : "Изменить");
        toolbar.setNavigationOnClickListener(v -> finish());
        if (!isNew) {
            toolbar.inflateMenu(R.menu.edit);
            toolbar.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == R.id.menu_delete) confirmDelete();
                return true;
            });
        }

        nameLayout = findViewById(R.id.name_layout);
        name = findViewById(R.id.name);
        dose = findViewById(R.id.dose);
        stock = findViewById(R.id.stock);
        perDose = findViewById(R.id.per_dose);
        low = findViewById(R.id.low);
        notes = findViewById(R.id.notes);
        formGroup = findViewById(R.id.form_group);
        timesGroup = findViewById(R.id.times_group);
        daysGroup = findViewById(R.id.days_group);
        colorRow = findViewById(R.id.color_row);
        stockBox = findViewById(R.id.stock_box);
        stockSwitch = findViewById(R.id.stock_switch);
        startBtn = findViewById(R.id.start_date);
        endBtn = findViewById(R.id.end_date);
        endClear = findViewById(R.id.end_clear);

        name.setText(m.name);
        dose.setText(m.dose);
        notes.setText(m.notes);
        stock.setText(m.trackStock ? Ui.num(m.stock) : "");
        perDose.setText(Ui.num(m.perDose));
        low.setText(Ui.num(m.lowThreshold));

        buildForms();
        buildColors();
        renderTimes();
        buildDays();
        renderDates();

        stockSwitch.setChecked(m.trackStock);
        stockBox.setVisibility(m.trackStock ? View.VISIBLE : View.GONE);
        stockSwitch.setOnCheckedChangeListener((b, on) ->
                stockBox.setVisibility(on ? View.VISIBLE : View.GONE));

        findViewById(R.id.add_time).setOnClickListener(v -> pickTime(-1));
        findViewById(R.id.preset1).setOnClickListener(v -> setTimes(9 * 60));
        findViewById(R.id.preset2).setOnClickListener(v -> setTimes(9 * 60, 21 * 60));
        findViewById(R.id.preset3).setOnClickListener(v -> setTimes(8 * 60, 14 * 60, 20 * 60));

        findViewById(R.id.days_all).setOnClickListener(v -> setDays(Med.ALL_DAYS));
        findViewById(R.id.days_work).setOnClickListener(v -> setDays(Med.WEEKDAYS));
        findViewById(R.id.days_alt).setOnClickListener(v -> setDays(1 | 4 | 16));

        startBtn.setOnClickListener(v -> pickDate(true));
        endBtn.setOnClickListener(v -> pickDate(false));
        endClear.setOnClickListener(v -> {
            m.endDay = 0;
            renderDates();
        });

        findViewById(R.id.save).setOnClickListener(v -> save());
    }

    // ---------- Форма ----------

    private void buildForms() {
        for (int i = 0; i < Ui.FORMS.length; i++) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.chip_choice, formGroup, false);
            chip.setId(View.generateViewId());
            chip.setText(Ui.FORMS[i]);
            chip.setChipIconResource(Ui.FORM_ICONS[i]);
            chip.setChipIconVisible(true);
            chip.setCheckedIconVisible(false);
            final int idx = i;
            chip.setOnClickListener(v -> {
                m.form = idx;
                tintFormChips();
            });
            formChips[i] = chip;
            formGroup.addView(chip);
        }
        formChips[Math.max(0, Math.min(Ui.FORMS.length - 1, m.form))].setChecked(true);
        tintFormChips();
    }

    private void tintFormChips() {
        ColorStateList cs = ColorStateList.valueOf(Ui.color(m));
        for (Chip c : formChips) c.setChipIconTint(cs);
    }

    // ---------- Цвет ----------

    private void buildColors() {
        colorRow.removeAllViews();
        int size = Ui.dp(this, 34);
        int margin = Ui.dp(this, 5);
        for (int i = 0; i < Ui.COLORS.length; i++) {
            View dot = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(margin, margin, margin, margin);
            GradientDrawable d = Ui.circle(Ui.COLORS[i]);
            if (i == m.color) {
                d.setStroke(Ui.dp(this, 4), Ui.attr(this, R.attr.colorOnSurface));
            }
            dot.setBackground(d);
            final int idx = i;
            dot.setOnClickListener(v -> {
                m.color = idx;
                buildColors();
                tintFormChips();
            });
            colorRow.addView(dot, lp);
        }
    }

    // ---------- Время ----------

    private void setTimes(Integer... t) {
        times.clear();
        times.addAll(Arrays.asList(t));
        renderTimes();
    }

    private void renderTimes() {
        Collections.sort(times);
        timesGroup.removeAllViews();
        for (int i = 0; i < times.size(); i++) {
            final int idx = i;
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.chip_time, timesGroup, false);
            chip.setText(Ui.time(times.get(i)));
            chip.setOnClickListener(v -> pickTime(idx));
            chip.setOnCloseIconClickListener(v -> {
                times.remove(idx);
                renderTimes();
            });
            timesGroup.addView(chip);
        }
    }

    private void pickTime(int index) {
        int cur = index >= 0 ? times.get(index)
                : times.isEmpty() ? 9 * 60 : Math.min(23 * 60, times.get(times.size() - 1) + 4 * 60);
        MaterialTimePicker picker = new MaterialTimePicker.Builder()
                .setTimeFormat(TimeFormat.CLOCK_24H)
                .setHour(cur / 60)
                .setMinute(cur % 60)
                .setTitleText("Время приёма")
                .build();
        picker.addOnPositiveButtonClickListener(v -> {
            int t = picker.getHour() * 60 + picker.getMinute();
            if (index >= 0) times.remove(index);
            if (!times.contains(t)) times.add(t);
            renderTimes();
        });
        picker.show(getSupportFragmentManager(), "time");
    }

    // ---------- Дни ----------

    private void buildDays() {
        for (int i = 0; i < 7; i++) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.chip_choice, daysGroup, false);
            chip.setId(View.generateViewId());
            chip.setText(Ui.DAY_SHORT[i]);
            chip.setCheckedIconVisible(false);
            dayChips[i] = chip;
            daysGroup.addView(chip);
        }
        setDays(m.days);
    }

    private void setDays(int bits) {
        for (int i = 0; i < 7; i++) dayChips[i].setChecked((bits & (1 << i)) != 0);
    }

    private int days() {
        int bits = 0;
        for (int i = 0; i < 7; i++) if (dayChips[i].isChecked()) bits |= 1 << i;
        return bits;
    }

    // ---------- Даты ----------

    private void renderDates() {
        startBtn.setText("С " + Ui.dateShort(LocalDate.ofEpochDay(m.startDay)));
        endBtn.setText(m.endDay > 0 ? "По " + Ui.dateShort(LocalDate.ofEpochDay(m.endDay))
                : "Без срока");
        endClear.setVisibility(m.endDay > 0 ? View.VISIBLE : View.GONE);
    }

    private void pickDate(boolean start) {
        long cur = start ? m.startDay
                : (m.endDay > 0 ? m.endDay : LocalDate.now().plusDays(13).toEpochDay());
        long utc = LocalDate.ofEpochDay(cur).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(start ? "Начало курса" : "Последний день курса")
                .setSelection(utc)
                .build();
        picker.addOnPositiveButtonClickListener(sel -> {
            if (sel == null) return;
            long day = Instant.ofEpochMilli(sel).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay();
            if (start) m.startDay = day;
            else m.endDay = day;
            renderDates();
        });
        picker.show(getSupportFragmentManager(), "date");
    }

    // ---------- Сохранение ----------

    private static String text(TextInputEditText e) {
        return e.getText() == null ? "" : e.getText().toString().trim();
    }

    private static double num(TextInputEditText e, double def) {
        try {
            String s = text(e).replace(',', '.');
            return s.isEmpty() ? def : Double.parseDouble(s);
        } catch (NumberFormatException ex) {
            return def;
        }
    }

    private void save() {
        String n = text(name);
        if (n.isEmpty()) {
            nameLayout.setError("Введите название");
            name.requestFocus();
            return;
        }
        nameLayout.setError(null);
        if (times.isEmpty()) {
            toast("Добавьте хотя бы одно время приёма");
            return;
        }
        int d = days();
        if (d == 0) {
            toast("Выберите хотя бы один день недели");
            return;
        }
        if (m.endDay > 0 && m.endDay < m.startDay) {
            toast("Окончание курса раньше начала");
            return;
        }

        boolean scheduleChanged = !new ArrayList<>(times).equals(m.sortedTimes()) || d != m.days;

        m.name = n;
        m.dose = text(dose);
        m.notes = text(notes);
        m.times = new ArrayList<>(times);
        m.days = d;
        m.trackStock = stockSwitch.isChecked();
        if (m.trackStock) {
            m.stock = Math.max(0, num(stock, 0));
            m.perDose = Math.max(0, num(perDose, 1));
            m.lowThreshold = Math.max(0, num(low, 5));
        }

        Store.saveMed(this, m);
        if (scheduleChanged) AlarmScheduler.cancelRepeat(this, m.id);
        AlarmScheduler.schedule(this, m);

        Dose next = Schedule.next(m, System.currentTimeMillis());
        if (next != null) {
            String when = next.date.equals(LocalDate.now()) ? "сегодня"
                    : next.date.equals(LocalDate.now().plusDays(1)) ? "завтра"
                    : Ui.date(next.date);
            toast("Сохранено. Ближайшее напоминание " + when + " в " + Ui.time(next.minute));
        } else {
            toast("Сохранено");
        }
        finish();
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Удалить «" + m.name + "»?")
                .setMessage("Напоминания и история по этому лекарству будут удалены.")
                .setPositiveButton("Удалить", (dlg, w) -> {
                    AlarmScheduler.cancelAll(this, m.id);
                    for (int t : m.times) Notifications.cancel(this, Dose.notifId(m.id, t));
                    Store.deleteMed(this, m.id);
                    finish();
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }
}
