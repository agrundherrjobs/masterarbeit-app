package app.masterarbeit.radar;

import android.content.*;

public class Wecker extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        final Context a = c.getApplicationContext(); final String was = String.valueOf(i.getAction());
        final PendingResult r = goAsync();
        new Thread(() -> {
            try {
                if (Kern.TAG_TEST.equals(was)) Kern.zeig(a, 2, "stellen", new Logik.Meldung("Es klappt", "So meldet sich die App, wenn es neue Stellen gibt.", "heute"));
                else { Kern.planen(a); if (Kern.TAG_WECKER.equals(was)) Kern.pruefen(a); }
            } finally { r.finish(); }
        }).start();
    }
}
