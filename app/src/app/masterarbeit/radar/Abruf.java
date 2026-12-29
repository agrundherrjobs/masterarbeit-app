package app.masterarbeit.radar;

import android.app.job.*;

public class Abruf extends JobService {
    @Override public boolean onStartJob(JobParameters p) {
        new Thread(() -> { Kern.pruefen(getApplicationContext()); jobFinished(p, false); }).start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters p) { return false; }
}
