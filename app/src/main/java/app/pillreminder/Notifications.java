package app.pillreminder;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.RingtoneManager;

public final class Notifications {
    public static final String CH_DOSE = "doses";
    public static final String CH_STOCK = "stock";

    private Notifications() {}

    public static void createChannels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);

        NotificationChannel dose = new NotificationChannel(CH_DOSE,
                "Время приёма", NotificationManager.IMPORTANCE_HIGH);
        dose.setDescription("Напоминания о приёме лекарств");
        dose.enableVibration(true);
        dose.setVibrationPattern(new long[]{0, 500, 250, 500});
        dose.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT).build());
        nm.createNotificationChannel(dose);

        NotificationChannel stock = new NotificationChannel(CH_STOCK,
                "Заканчиваются лекарства", NotificationManager.IMPORTANCE_DEFAULT);
        stock.setDescription("Когда пора купить новую упаковку");
        nm.createNotificationChannel(stock);
    }

    public static void showDose(Context c, Dose d) {
        createChannels(c);
        Med m = d.med;
        int id = d.notifId();

        StringBuilder text = new StringBuilder(Ui.time(d.minute));
        if (!m.dose.isEmpty()) text.append(" · ").append(m.dose);
        StringBuilder big = new StringBuilder(text);
        if (!m.notes.isEmpty()) big.append("\n").append(m.notes);
        if (m.trackStock) big.append("\nОсталось: ").append(Ui.num(m.stock)).append(" шт.");

        Icon icon = Icon.createWithResource(c, R.drawable.ic_check);
        int snooze = Store.snoozeMinutes(c);

        Notification n = new Notification.Builder(c, CH_DOSE)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(Ui.color(m))
                .setContentTitle("💊 Пора принять: " + m.name)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(big))
                .setCategory(Notification.CATEGORY_REMINDER)
                .setContentIntent(openApp(c, id))
                .setAutoCancel(true)
                .addAction(new Notification.Action.Builder(icon, "✓ Принял",
                        action(c, ActionReceiver.ACTION_TAKEN, d, id * 4 + 1)).build())
                .addAction(new Notification.Action.Builder(icon, "Пропустить",
                        action(c, ActionReceiver.ACTION_SKIP, d, id * 4 + 2)).build())
                .addAction(new Notification.Action.Builder(icon, "Через " + snooze + " мин",
                        action(c, ActionReceiver.ACTION_SNOOZE, d, id * 4 + 3)).build())
                .build();

        c.getSystemService(NotificationManager.class).notify(id, n);
    }

    public static int lowStockId(int medId) {
        return 1_000_000 + medId;
    }

    public static void showLowStock(Context c, Med m) {
        createChannels(c);
        String text = "Осталось " + Ui.num(m.stock) + " шт.";
        int left = m.daysLeft();
        if (left >= 0) text += " — примерно на " + left + " дн.";
        Notification n = new Notification.Builder(c, CH_STOCK)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(Ui.color(m))
                .setContentTitle("Заканчивается: " + m.name)
                .setContentText(text)
                .setContentIntent(openApp(c, lowStockId(m.id)))
                .setAutoCancel(true)
                .build();
        c.getSystemService(NotificationManager.class).notify(lowStockId(m.id), n);
    }

    public static void showTest(Context c) {
        createChannels(c);
        Notification n = new Notification.Builder(c, CH_DOSE)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(0xFF2E7D6B)
                .setContentTitle("💊 Проверка уведомлений")
                .setContentText("Всё работает — так будут выглядеть напоминания.")
                .setContentIntent(openApp(c, 999_999))
                .setAutoCancel(true)
                .build();
        c.getSystemService(NotificationManager.class).notify(999_999, n);
    }

    public static void cancel(Context c, int id) {
        c.getSystemService(NotificationManager.class).cancel(id);
    }

    public static boolean enabled(Context c) {
        return c.getSystemService(NotificationManager.class).areNotificationsEnabled();
    }

    private static PendingIntent openApp(Context c, int code) {
        Intent i = new Intent(c, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(c, code, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent action(Context c, String action, Dose d, int code) {
        Intent i = new Intent(c, ActionReceiver.class)
                .setAction(action)
                .putExtra(AlarmScheduler.EXTRA_MED, d.med.id)
                .putExtra(AlarmScheduler.EXTRA_DAY, d.day())
                .putExtra(AlarmScheduler.EXTRA_MIN, d.minute);
        return PendingIntent.getBroadcast(c, code, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
