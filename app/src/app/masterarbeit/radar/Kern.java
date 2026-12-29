package app.masterarbeit.radar;

import android.app.*;
import android.app.job.*;
import android.content.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.json.*;

/** Dateien, Netz, Benachrichtigungen und Zeitplan. */
final class Kern {
    static final String TAG_WECKER = "app.masterarbeit.radar.WECKER", TAG_TEST = "app.masterarbeit.radar.TEST";
    private static final Object DATEI = new Object(), PRUEFUNG = new Object();

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("radar", 0); }
    static String lies(InputStream in, int max) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[16384]; int n;
        while ((n = in.read(b)) > 0) { o.write(b, 0, n); if (o.size() > max) throw new IOException("zu gross"); }
        return new String(o.toByteArray(), StandardCharsets.UTF_8);
    }
    static String asset(Context c, String name) {
        try (InputStream in = c.getAssets().open(name)) { return lies(in, 4 << 20); } catch (IOException e) { return ""; }
    }
    static String datei(Context c, String name, String start) {
        synchronized (DATEI) {
            File f = new File(c.getFilesDir(), name);
            if (f.exists()) try (InputStream in = new FileInputStream(f)) { return lies(in, 8 << 20); } catch (IOException e) { /* unten: Startstand */ }
            return asset(c, start);
        }
    }
    static boolean schreib(Context c, String name, String s) {
        synchronized (DATEI) {
            try {
                Path z = new File(c.getFilesDir(), name).toPath(), t = new File(c.getFilesDir(), name + ".neu").toPath();
                Files.write(t, s.getBytes(StandardCharsets.UTF_8));
                Files.move(t, z, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                return true;
            } catch (IOException e) { return false; }
        }
    }
    static String eigen(Context c) { return datei(c, "eigen.json", "eigen.json"); }
    static String liste(Context c) {
        // Nach einem App-Update kann die mitgelieferte Liste neuer sein als die gespeicherte.
        String a = datei(c, "liste.json", "liste.json"), b = asset(c, "liste.json");
        return Logik.letzterTag(Logik.obj(b)).compareTo(Logik.letzterTag(Logik.obj(a))) > 0 ? b : a;
    }
    static String adresse(Context c) { return asset(c, "adresse.txt").trim(); }

    static boolean laden(Context c) {
        String u = adresse(c); if (u.isEmpty()) return true;
        HttpURLConnection h = null;
        try {
            h = (HttpURLConnection) new URL(u + "?t=" + System.currentTimeMillis() / 60000).openConnection();
            h.setConnectTimeout(8000); h.setReadTimeout(8000); h.setUseCaches(false);
            if (h.getResponseCode() != 200) throw new IOException("HTTP " + h.getResponseCode());
            String s; try (InputStream in = h.getInputStream()) { s = lies(in, 4 << 20); }
            if (!Logik.gueltig(s) || !schreib(c, "liste.json", s)) throw new IOException("ungueltig");
            prefs(c).edit().putLong("last", System.currentTimeMillis()).putBoolean("fehler", false).apply();
            return true;
        } catch (Exception e) { prefs(c).edit().putBoolean("fehler", true).apply(); return false; }
        finally { if (h != null) h.disconnect(); }
    }

    /** Der ganze Durchlauf: laden, vergleichen, melden. false = später noch einmal versuchen. */
    static boolean pruefen(Context c) {
        synchronized (PRUEFUNG) {
            boolean ok = laden(c);
            if (!erlaubt(c)) return ok; // nichts als gemeldet abhaken, was niemand sehen konnte
            JSONObject liste = Logik.obj(liste(c)); SharedPreferences p = prefs(c);
            String tag = Logik.letzterTag(liste), bekannt = p.getString("tag", tag);
            Logik.Meldung m = Logik.neueStellen(liste, bekannt);
            if (m != null) zeig(c, 1, "stellen", m);
            SharedPreferences.Editor e = p.edit().putString("tag", tag.compareTo(bekannt) > 0 ? tag : bekannt);
            ZonedDateTime jetzt = ZonedDateTime.now();
            if (jetzt.getHour() >= 9) { // Termine nicht mitten in der Nacht
                Set<String> alt = p.getStringSet("gemeldet", Collections.emptySet()), neu = new HashSet<>();
                for (Map.Entry<String, Logik.Meldung> x : Logik.faellig(Logik.obj(eigen(c)), liste, jetzt.toLocalDate().toString()).entrySet()) {
                    if (!alt.contains(x.getKey())) zeig(c, 100 + (x.getKey().hashCode() & 0xffffff), "termine", x.getValue());
                    neu.add(x.getKey());
                }
                e.putStringSet("gemeldet", neu);
            }
            e.apply();
            return ok;
        }
    }

    static boolean erlaubt(Context c) { return c.getSystemService(NotificationManager.class).areNotificationsEnabled(); }
    static void kanaele(Context c) {
        NotificationManager n = c.getSystemService(NotificationManager.class);
        n.createNotificationChannel(new NotificationChannel("stellen", "Neue Stellen", NotificationManager.IMPORTANCE_HIGH));
        n.createNotificationChannel(new NotificationChannel("termine", "Termine und Nachfragen", NotificationManager.IMPORTANCE_HIGH));
    }
    static void zeig(Context c, int nr, String kanal, Logik.Meldung m) {
        kanaele(c);
        Intent i = new Intent(c, MainActivity.class).putExtra("ziel", m.ziel).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, nr, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        c.getSystemService(NotificationManager.class).notify(nr, new Notification.Builder(c, kanal).setSmallIcon(R.drawable.ic_note).setColor(0xff4a5194)
            .setContentTitle(m.titel).setContentText(m.text.split("\n")[0]).setStyle(new Notification.BigTextStyle().bigText(m.text)).setContentIntent(pi).setAutoCancel(true).build());
    }

    static PendingIntent wecker(Context c, String was) {
        return PendingIntent.getBroadcast(c, was.hashCode(), new Intent(c, Wecker.class).setAction(was), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    static void stell(Context c, long wann, String was) {
        AlarmManager a = c.getSystemService(AlarmManager.class);
        try { a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, wann, wecker(c, was)); }
        catch (SecurityException e) { a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, wann, wecker(c, was)); }
    }
    static void planen(Context c) {
        kanaele(c);
        if (!prefs(c).contains("tag")) prefs(c).edit().putString("tag", Logik.letzterTag(Logik.obj(asset(c, "liste.json")))).commit();
        stell(c, Logik.naechsterWecker(System.currentTimeMillis()), TAG_WECKER);
        JobScheduler j = c.getSystemService(JobScheduler.class);
        if (j.getPendingJob(1) == null) j.schedule(new JobInfo.Builder(1, new ComponentName(c, Abruf.class)).setPeriodic(3600_000L).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build());
    }
}
