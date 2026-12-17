package app.pillreminder;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final int PAGE_TODAY = 0, PAGE_MEDS = 1, PAGE_HISTORY = 2;

    private MaterialToolbar toolbar;
    private TextView banner;
    private View pageToday, pageMeds, pageHistory;
    private LinearLayout todayBox, medsBox, historyBox;
    private ExtendedFloatingActionButton fab;
    private BottomNavigationView nav;
    private LayoutInflater inf;
    private int page = PAGE_TODAY;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            render();
            handler.postDelayed(this, 60_000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        inf = getLayoutInflater();

        toolbar = findViewById(R.id.toolbar);
        banner = findViewById(R.id.banner);
        pageToday = findViewById(R.id.page_today);
        pageMeds = findViewById(R.id.page_meds);
        pageHistory = findViewById(R.id.page_history);
        todayBox = findViewById(R.id.today_box);
        medsBox = findViewById(R.id.meds_box);
        historyBox = findViewById(R.id.history_box);
        fab = findViewById(R.id.fab);
        nav = findViewById(R.id.nav);

        toolbar.inflateMenu(R.menu.main);
        toolbar.setOnMenuItemClickListener(this::onMenu);
        fab.setOnClickListener(v -> openEditor(0));

        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_today) page = PAGE_TODAY;
            else if (id == R.id.nav_meds) page = PAGE_MEDS;
            else page = PAGE_HISTORY;
            render();
            return true;
        });

        if (savedInstanceState != null) {
            page = savedInstanceState.getInt("page", PAGE_TODAY);
        }

        Notifications.createChannels(this);
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("page", page);
    }

    @Override
    protected void onResume() {
        super.onResume();
        AlarmScheduler.rescheduleAll(this);
        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(ticker);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        render();
    }

    private void openEditor(int medId) {
        Intent i = new Intent(this, EditMedActivity.class);
        if (medId != 0) i.putExtra(EditMedActivity.EXTRA_ID, medId);
        startActivity(i);
    }

    // ===================== Отрисовка =====================

    private void render() {
        pageToday.setVisibility(page == PAGE_TODAY ? View.VISIBLE : View.GONE);
        pageMeds.setVisibility(page == PAGE_MEDS ? View.VISIBLE : View.GONE);
        pageHistory.setVisibility(page == PAGE_HISTORY ? View.VISIBLE : View.GONE);
        fab.setVisibility(page == PAGE_HISTORY ? View.GONE : View.VISIBLE);

        int navId = page == PAGE_TODAY ? R.id.nav_today
                : page == PAGE_MEDS ? R.id.nav_meds : R.id.nav_history;
        if (nav.getSelectedItemId() != navId) nav.getMenu().findItem(navId).setChecked(true);

        updateBanner();
        if (page == PAGE_TODAY) {
            toolbar.setTitle("Таблетки");
            renderToday();
        } else if (page == PAGE_MEDS) {
            toolbar.setTitle("Мои лекарства");
            renderMeds();
        } else {
            toolbar.setTitle("История");
            renderHistory();
        }
    }

    private void updateBanner() {
        if (!Notifications.enabled(this)) {
            banner.setText("⚠ Уведомления выключены — напоминания не придут. Нажмите, чтобы включить.");
            banner.setVisibility(View.VISIBLE);
            banner.setOnClickListener(v -> startActivity(
                    new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())));
        } else if (Build.VERSION.SDK_INT >= 31 && !AlarmScheduler.canScheduleExact(this)) {
            banner.setText("⚠ Нет разрешения на точные напоминания. Нажмите, чтобы разрешить.");
            banner.setVisibility(View.VISIBLE);
            banner.setOnClickListener(v -> startActivity(
                    new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:" + getPackageName()))));
        } else {
            banner.setVisibility(View.GONE);
        }
    }

    // ---------- Сегодня ----------

    private void renderToday() {
        todayBox.removeAllViews();
        LocalDate today = LocalDate.now();
        List<Med> meds = Store.meds(this);
        List<Dose> doses = Schedule.dosesFor(this, today);

        int taken = 0;
        Dose next = null;
        for (Dose d : doses) {
            if (d.taken()) taken++;
            if (next == null && d.intake == null && !d.due()) next = d;
        }

        View h = inf.inflate(R.layout.view_today_header, todayBox, false);
        ((TextView) h.findViewById(R.id.today_date)).setText(Ui.dateLong(today));
        TextView progressText = h.findViewById(R.id.today_progress_text);
        TextView hint = h.findViewById(R.id.today_hint);
        LinearProgressIndicator bar = h.findViewById(R.id.today_bar);

        if (doses.isEmpty()) {
            progressText.setText(meds.isEmpty() ? "Добро пожаловать!" : "Сегодня приёмов нет");
            bar.setVisibility(View.GONE);
            hint.setText(meds.isEmpty()
                    ? "Добавьте лекарство — и я буду напоминать вовремя."
                    : "Можно отдохнуть 🌿");
        } else {
            progressText.setText("Принято " + taken + " из " + doses.size());
            bar.setMax(doses.size());
            bar.setProgressCompat(taken, false);
            if (taken == doses.size()) {
                hint.setText("Всё принято. Отличная работа! 🎉");
            } else if (next != null) {
                hint.setText("Следующий: " + next.med.name + " в " + Ui.time(next.minute)
                        + " (" + Ui.until(next.millis()) + ")");
            } else {
                hint.setText("Остались неотмеченные приёмы");
            }
        }
        todayBox.addView(h);

        for (Med m : meds) {
            if (!m.enabled || !m.lowStock()) continue;
            View w = inf.inflate(R.layout.item_warning, todayBox, false);
            String t = "🛒 Заканчивается «" + m.name + "»: осталось " + Ui.num(m.stock) + " шт.";
            int left = m.daysLeft();
            if (left >= 0) t += " — примерно на " + left + " дн.";
            ((TextView) w.findViewById(R.id.warning_text)).setText(t);
            w.setOnClickListener(v -> askRefill(m));
            todayBox.addView(w);
        }

        if (meds.isEmpty()) {
            addEmpty(todayBox, R.drawable.ic_form_capsule,
                    "Пока нет лекарств.\nНажмите «Лекарство» внизу справа.");
            return;
        }
        if (doses.isEmpty()) return;

        String lastSection = null;
        for (Dose d : doses) {
            String sec = section(d.minute);
            if (!sec.equals(lastSection)) {
                addSection(todayBox, sec);
                lastSection = sec;
            }
            todayBox.addView(doseView(d));
        }
    }

    private String section(int minute) {
        if (minute < 5 * 60) return "🌙 Ночь";
        if (minute < 12 * 60) return "☀️ Утро";
        if (minute < 17 * 60) return "🌤 День";
        return "🌆 Вечер";
    }

    private View doseView(Dose d) {
        View v = inf.inflate(R.layout.item_dose, todayBox, false);
        Ui.styleIcon(v.findViewById(R.id.dose_icon), d.med);
        ((TextView) v.findViewById(R.id.dose_time)).setText(Ui.time(d.minute));
        ((TextView) v.findViewById(R.id.dose_name)).setText(d.med.name);

        TextView doseText = v.findViewById(R.id.dose_text);
        String dt = d.med.dose;
        if (!d.med.notes.isEmpty()) dt = dt.isEmpty() ? d.med.notes : dt + " · " + d.med.notes;
        doseText.setText(dt);
        doseText.setVisibility(dt.isEmpty() ? View.GONE : View.VISIBLE);

        TextView status = v.findViewById(R.id.dose_status);
        MaterialButton take = v.findViewById(R.id.dose_take);
        MaterialButton skip = v.findViewById(R.id.dose_skip);
        MaterialButton undo = v.findViewById(R.id.dose_undo);
        long day = d.day();
        int medId = d.med.id;

        if (d.intake == null) {
            if (d.due()) {
                status.setText("⏰ Пора принять");
                status.setTextColor(Ui.RED);
            } else {
                status.setText(Ui.cap(Ui.until(d.millis())));
                status.setTextColor(Ui.attr(this, R.attr.colorOnSurfaceVariant));
            }
            take.setOnClickListener(x -> {
                Actions.taken(this, medId, day, d.minute);
                Toast.makeText(this, "✓ " + d.med.name + " — принято", Toast.LENGTH_SHORT).show();
                render();
            });
            skip.setOnClickListener(x -> {
                Actions.skipped(this, medId, day, d.minute);
                render();
            });
            undo.setVisibility(View.GONE);
        } else {
            take.setVisibility(View.GONE);
            skip.setVisibility(View.GONE);
            if (d.intake.status == Intake.TAKEN) {
                java.time.LocalTime at = java.time.Instant.ofEpochMilli(d.intake.at)
                        .atZone(java.time.ZoneId.systemDefault()).toLocalTime();
                status.setText("✓ Принято в " + Ui.time(at.getHour() * 60 + at.getMinute()));
                status.setTextColor(Ui.GREEN);
            } else {
                status.setText("Пропущено");
                status.setTextColor(Ui.attr(this, R.attr.colorOnSurfaceVariant));
            }
            v.setAlpha(0.75f);
            undo.setOnClickListener(x -> {
                Actions.undo(this, medId, day, d.minute);
                render();
            });
        }
        return v;
    }

    // ---------- Лекарства ----------

    private void renderMeds() {
        medsBox.removeAllViews();
        List<Med> meds = Store.meds(this);
        if (meds.isEmpty()) {
            addEmpty(medsBox, R.drawable.ic_form_pill,
                    "Здесь будет список ваших лекарств.\nНажмите «Лекарство», чтобы добавить.");
            return;
        }
        addSection(medsBox, "Всего: " + meds.size());
        LocalDate today = LocalDate.now();

        for (Med m : meds) {
            View v = inf.inflate(R.layout.item_med, medsBox, false);
            Ui.styleIcon(v.findViewById(R.id.med_icon), m);
            ((TextView) v.findViewById(R.id.med_name)).setText(m.name);

            TextView dose = v.findViewById(R.id.med_dose);
            dose.setText(m.dose);
            dose.setVisibility(m.dose.isEmpty() ? View.GONE : View.VISIBLE);

            ((TextView) v.findViewById(R.id.med_schedule)).setText(
                    "⏰ " + Ui.timesText(m) + "\n📅 " + Ui.cap(Ui.daysText(m.days))
                            + " · " + Ui.timesPerDay(m.times.size()));

            TextView course = v.findViewById(R.id.med_course);
            String c = "";
            if (m.startDay > today.toEpochDay()) {
                c = "Начало " + Ui.date(LocalDate.ofEpochDay(m.startDay));
            }
            if (m.endDay > 0) {
                if (m.endDay < today.toEpochDay()) {
                    c = "Курс завершён " + Ui.date(LocalDate.ofEpochDay(m.endDay));
                } else {
                    long left = m.endDay - today.toEpochDay() + 1;
                    c += (c.isEmpty() ? "" : " · ") + "Курс до "
                            + Ui.date(LocalDate.ofEpochDay(m.endDay)) + " (ещё " + left + " дн.)";
                }
            }
            course.setText(c);
            course.setVisibility(c.isEmpty() ? View.GONE : View.VISIBLE);

            TextView stock = v.findViewById(R.id.med_stock);
            MaterialButton refill = v.findViewById(R.id.med_refill);
            if (m.trackStock) {
                String s = "📦 Осталось " + Ui.num(m.stock) + " шт.";
                int left = m.daysLeft();
                if (left >= 0) s += " (~" + left + " дн.)";
                stock.setText(s);
                stock.setTextColor(m.lowStock() ? Ui.RED : Ui.attr(this, R.attr.colorOnSurfaceVariant));
                refill.setOnClickListener(x -> askRefill(m));
            } else {
                stock.setVisibility(View.GONE);
                refill.setVisibility(View.GONE);
            }

            MaterialSwitch sw = v.findViewById(R.id.med_switch);
            sw.setChecked(m.enabled);
            sw.setOnCheckedChangeListener((b, checked) -> {
                m.enabled = checked;
                Store.saveMed(this, m);
                AlarmScheduler.schedule(this, m);
                Toast.makeText(this, checked ? "Напоминания включены" : "Напоминания выключены",
                        Toast.LENGTH_SHORT).show();
                handler.post(this::render);
            });
            v.setAlpha(m.enabled ? 1f : 0.6f);
            v.setOnClickListener(x -> openEditor(m.id));
            medsBox.addView(v);
        }
    }

    private void askRefill(Med m) {
        TextInputLayout til = new TextInputLayout(this);
        til.setHint("Сколько добавить, шт.");
        TextInputEditText et = new TextInputEditText(til.getContext());
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        til.addView(et);
        FrameLayout box = new FrameLayout(this);
        int p = Ui.dp(this, 24);
        box.setPadding(p, Ui.dp(this, 8), p, 0);
        box.addView(til);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Пополнить «" + m.name + "»")
                .setMessage("Сейчас: " + Ui.num(m.stock) + " шт.")
                .setView(box)
                .setPositiveButton("Добавить", (dlg, w) -> {
                    double add = parse(String.valueOf(et.getText()));
                    if (add > 0) {
                        Actions.refill(this, m, add);
                        Toast.makeText(this, "Теперь " + Ui.num(m.stock) + " шт.",
                                Toast.LENGTH_SHORT).show();
                        render();
                    }
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private static double parse(String s) {
        try {
            return Double.parseDouble(s.trim().replace(',', '.'));
        } catch (Exception e) {
            return 0;
        }
    }

    // ---------- История ----------

    private void renderHistory() {
        historyBox.removeAllViews();
        if (Store.meds(this).isEmpty()) {
            addEmpty(historyBox, R.drawable.ic_history,
                    "Здесь появится статистика, когда вы начнёте отмечать приёмы.");
            return;
        }

        View stats = inf.inflate(R.layout.view_history_stats, historyBox, false);
        int a7 = Schedule.adherence(this, 7);
        int a30 = Schedule.adherence(this, 30);
        ((TextView) stats.findViewById(R.id.stat7)).setText(a7 < 0 ? "—" : a7 + "%");
        ((TextView) stats.findViewById(R.id.stat30)).setText(a30 < 0 ? "—" : a30 + "%");
        ((TextView) stats.findViewById(R.id.streak)).setText(String.valueOf(Schedule.streak(this)));
        historyBox.addView(stats);

        historyBox.addView(buildCalendar());

        addSection(historyBox, "Журнал за 2 недели");
        LocalDate today = LocalDate.now();
        boolean any = false;
        for (int i = 0; i < 14; i++) {
            LocalDate d = today.minusDays(i);
            List<Dose> doses = Schedule.dosesFor(this, d);
            boolean header = false;
            for (Dose x : doses) {
                if (x.intake == null && !x.due()) continue;
                if (!header) {
                    String title = i == 0 ? "Сегодня" : i == 1 ? "Вчера" : Ui.dateLong(d);
                    TextView t = new TextView(this);
                    t.setText(title);
                    t.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleSmall);
                    t.setPadding(Ui.dp(this, 4), Ui.dp(this, 12), 0, Ui.dp(this, 2));
                    historyBox.addView(t);
                    header = true;
                    any = true;
                }
                historyBox.addView(logRow(x));
            }
        }
        if (!any) {
            TextView t = new TextView(this);
            t.setText("Пока нет записей.");
            t.setTextColor(Ui.attr(this, R.attr.colorOnSurfaceVariant));
            t.setPadding(Ui.dp(this, 4), 0, 0, 0);
            historyBox.addView(t);
        }
    }

    private View logRow(Dose d) {
        View v = inf.inflate(R.layout.item_log, historyBox, false);
        v.findViewById(R.id.log_dot).setBackground(Ui.circle(Ui.color(d.med)));
        ((TextView) v.findViewById(R.id.log_time)).setText(Ui.time(d.minute));
        ((TextView) v.findViewById(R.id.log_name)).setText(d.med.name);
        TextView r = v.findViewById(R.id.log_result);
        if (d.taken()) {
            java.time.LocalTime at = java.time.Instant.ofEpochMilli(d.intake.at)
                    .atZone(java.time.ZoneId.systemDefault()).toLocalTime();
            r.setText("✓ " + Ui.time(at.getHour() * 60 + at.getMinute()));
            r.setTextColor(Ui.GREEN);
        } else if (d.intake != null) {
            r.setText("пропущено");
            r.setTextColor(Ui.AMBER);
        } else {
            r.setText("не отмечено");
            r.setTextColor(Ui.RED);
        }
        return v;
    }

    private View buildCalendar() {
        View card = inf.inflate(R.layout.view_calendar, historyBox, false);
        GridLayout grid = card.findViewById(R.id.cal_grid);
        LocalDate today = LocalDate.now();
        LocalDate start = today.with(DayOfWeek.MONDAY).minusWeeks(4);
        long earliest = Store.earliestStart(this);
        int faint = Ui.attr(this, R.attr.colorOnSurfaceVariant);
        int empty = Ui.attr(this, R.attr.colorSurfaceVariant);

        for (String name : Ui.DAY_SHORT) {
            TextView t = new TextView(this);
            t.setText(name);
            t.setGravity(Gravity.CENTER);
            t.setTextSize(12);
            t.setTextColor(faint);
            grid.addView(t, cellParams(28));
        }

        for (int i = 0; i < 35; i++) {
            LocalDate d = start.plusDays(i);
            FrameLayout cell = new FrameLayout(this);
            TextView t = new TextView(this);
            t.setText(String.valueOf(d.getDayOfMonth()));
            t.setGravity(Gravity.CENTER);
            t.setTextSize(13);
            int size = Ui.dp(this, 34);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(size, size, Gravity.CENTER);

            if (d.isAfter(today)) {
                t.setTextColor(faint);
                t.setAlpha(0.4f);
            } else {
                int[] s = d.toEpochDay() < earliest ? new int[]{0, 0} : Schedule.dayStat(this, d);
                int col;
                if (s[0] == 0) {
                    col = empty;
                    t.setTextColor(faint);
                } else {
                    if (s[1] == s[0]) col = Ui.GREEN;
                    else if (s[1] > 0) col = Ui.AMBER;
                    else col = Ui.RED;
                    t.setTextColor(0xFFFFFFFF);
                }
                GradientDrawable bg = Ui.circle(col);
                if (d.equals(today)) {
                    bg.setStroke(Ui.dp(this, 2), Ui.attr(this, R.attr.colorOnSurface));
                }
                t.setBackground(bg);
            }
            cell.addView(t, lp);
            grid.addView(cell, cellParams(42));
        }

        LinearLayout legend = card.findViewById(R.id.cal_legend);
        addLegend(legend, Ui.GREEN, "всё");
        addLegend(legend, Ui.AMBER, "частично");
        addLegend(legend, Ui.RED, "пропуск");
        return card;
    }

    private GridLayout.LayoutParams cellParams(int heightDp) {
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED),
                GridLayout.spec(GridLayout.UNDEFINED, 1f));
        lp.width = 0;
        lp.height = Ui.dp(this, heightDp);
        return lp;
    }

    private void addLegend(LinearLayout row, int color, String text) {
        View dot = new View(this);
        int s = Ui.dp(this, 10);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(s, s);
        lp.setMarginStart(Ui.dp(this, 12));
        lp.setMarginEnd(Ui.dp(this, 6));
        dot.setBackground(Ui.circle(color));
        row.addView(dot, lp);
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(12);
        t.setTextColor(Ui.attr(this, R.attr.colorOnSurfaceVariant));
        row.addView(t);
    }

    // ---------- Общие элементы ----------

    private void addSection(ViewGroup box, String text) {
        TextView t = (TextView) inf.inflate(R.layout.item_section, box, false);
        t.setText(text);
        box.addView(t);
    }

    private void addEmpty(ViewGroup box, int icon, String text) {
        View v = inf.inflate(R.layout.item_empty, box, false);
        ImageView iv = v.findViewById(R.id.empty_icon);
        iv.setImageResource(icon);
        iv.setImageTintList(ColorStateList.valueOf(Ui.attr(this, R.attr.colorPrimary)));
        iv.setBackground(Ui.circle(Ui.attr(this, R.attr.colorPrimaryContainer)));
        ((TextView) v.findViewById(R.id.empty_text)).setText(text);
        box.addView(v);
    }

    // ===================== Меню / настройки =====================

    private boolean onMenu(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.menu_repeat) {
            int[] values = {0, 5, 10, 15, 30};
            String[] labels = {"Не повторять", "Каждые 5 минут", "Каждые 10 минут",
                    "Каждые 15 минут", "Каждые 30 минут"};
            int cur = indexOf(values, Store.repeatMinutes(this));
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Если не отметили «Принял»")
                    .setSingleChoiceItems(labels, cur, (d, which) -> {
                        Store.setRepeatMinutes(this, values[which]);
                        d.dismiss();
                    })
                    .setNegativeButton("Отмена", null)
                    .show();
            return true;
        }
        if (id == R.id.menu_snooze) {
            int[] values = {5, 10, 15, 30, 60};
            String[] labels = {"5 минут", "10 минут", "15 минут", "30 минут", "1 час"};
            int cur = indexOf(values, Store.snoozeMinutes(this));
            new MaterialAlertDialogBuilder(this)
                    .setTitle("«Отложить» в уведомлении")
                    .setSingleChoiceItems(labels, cur, (d, which) -> {
                        Store.setSnoozeMinutes(this, values[which]);
                        d.dismiss();
                    })
                    .setNegativeButton("Отмена", null)
                    .show();
            return true;
        }
        if (id == R.id.menu_test) {
            Notifications.showTest(this);
            if (!Notifications.enabled(this)) {
                Toast.makeText(this, "Уведомления выключены в настройках телефона",
                        Toast.LENGTH_LONG).show();
            }
            return true;
        }
        if (id == R.id.menu_battery) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle("Чтобы напоминания не терялись")
                    .setMessage("Некоторые телефоны (Xiaomi, Huawei, Honor, Samsung, Realme) "
                            + "«усыпляют» приложения ради экономии батареи.\n\n"
                            + "Откройте настройки приложения → Батарея → выберите "
                            + "«Без ограничений».\nНа Xiaomi также включите «Автозапуск».")
                    .setPositiveButton("Открыть настройки", (d, w) -> startActivity(
                            new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:" + getPackageName()))))
                    .setNegativeButton("Закрыть", null)
                    .show();
            return true;
        }
        return false;
    }

    private static int indexOf(int[] arr, int v) {
        for (int i = 0; i < arr.length; i++) if (arr[i] == v) return i;
        return -1;
    }
}
