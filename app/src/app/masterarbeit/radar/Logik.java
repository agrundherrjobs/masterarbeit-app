package app.masterarbeit.radar;

import java.time.*;
import java.util.*;
import org.json.*;

/** Reine Logik ohne Android: was ist neu, was steht an, wann klingelt es. */
final class Logik {
    static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    static final class Meldung {
        final String titel, text, ziel;
        Meldung(String a, String b, String c) { titel = a; text = b; ziel = c; }
    }
    static JSONObject obj(String s) {
        try { return new JSONObject(s); } catch (Exception e) { return new JSONObject(); }
    }
    static JSONObject teil(JSONObject o, String k) {
        JSONObject x = o.optJSONObject(k); return x == null ? new JSONObject() : x;
    }
    static boolean gueltig(String s) {
        JSONObject o = obj(s); return o.optJSONObject("stellen") != null && o.optJSONObject("tage") != null;
    }
    static boolean istTag(String s) { return s != null && s.matches("\\d{4}-\\d\\d-\\d\\d"); }
    static String letzterTag(JSONObject liste) {
        String max = "";
        for (Iterator<String> i = teil(liste, "tage").keys(); i.hasNext();) { String k = i.next(); if (istTag(k) && k.compareTo(max) > 0) max = k; }
        return max;
    }
    /** null, wenn seit dem Tag "bekannt" nichts Neues dabei ist. */
    static Meldung neueStellen(JSONObject liste, String bekannt) {
        JSONObject tage = teil(liste, "tage"), stellen = teil(liste, "stellen");
        List<String> neu = new ArrayList<>(), k = new ArrayList<>();
        for (Iterator<String> i = tage.keys(); i.hasNext();) k.add(i.next());
        Collections.sort(k, Collections.reverseOrder());
        for (String t : k) {
            if (!istTag(t) || t.compareTo(bekannt) <= 0) continue;
            JSONArray a = teil(tage, t).optJSONArray("stellen");
            for (int j = 0; a != null && j < a.length(); j++) { String id = a.optString(j); if (stellen.optJSONObject(id) != null && !neu.contains(id)) neu.add(id); }
        }
        if (neu.isEmpty()) return null;
        StringBuilder b = new StringBuilder();
        for (String id : neu) {
            JSONObject s = teil(stellen, id);
            if (b.length() > 0) b.append('\n');
            b.append(s.optString("firma")).append(": ").append(s.optString("titel"));
        }
        return new Meldung(neu.size() == 1 ? "Eine neue Stelle für dich" : neu.size() + " neue Stellen für dich", b.toString(), neu.size() == 1 ? "job-" + neu.get(0) : "heute");
    }
    /** Fällige Termine und Nachfragen. Schlüssel enthält das Datum: verschobene Termine melden sich neu. */
    static Map<String, Meldung> faellig(JSONObject eigen, JSONObject liste, String heute) {
        Map<String, Meldung> r = new LinkedHashMap<>();
        JSONObject t = teil(eigen, "termine");
        for (Iterator<String> i = t.keys(); i.hasNext();) {
            String id = i.next(); JSONObject x = teil(t, id); String d = x.optString("datum");
            if (istTag(d) && d.compareTo(heute) <= 0 && !x.optBoolean("erledigt")) r.put("t:" + id + ":" + d, new Meldung(d.equals(heute) ? "Heute dran" : "Noch offen", x.optString("text"), "bewerbungen"));
        }
        JSONObject s = teil(eigen, "status");
        for (Iterator<String> i = s.keys(); i.hasNext();) {
            String id = i.next(); JSONObject x = teil(s, id); String d = x.optString("nachfragenAm");
            if (!istTag(d) || d.compareTo(heute) > 0 || !Arrays.asList("interessant", "beworben", "gespraech").contains(x.optString("status"))) continue;
            JSONObject j = teil(eigen, "stellen").optJSONObject(id); if (j == null) j = teil(liste, "stellen").optJSONObject(id);
            if (j != null) r.put("n:" + id + ":" + d, new Meldung("Zeit zum Nachfragen", "Frag bei " + j.optString("firma") + " kurz nach.", "job-" + id));
        }
        return r;
    }
    /** Nächstes Mal 10:10 Uhr in Berlin, also nach der täglichen Suche. */
    static long naechsterWecker(long jetzt) {
        ZonedDateTime n = Instant.ofEpochMilli(jetzt).atZone(BERLIN), z = n.toLocalDate().atTime(10, 10).atZone(BERLIN);
        if (!z.isAfter(n)) z = n.toLocalDate().plusDays(1).atTime(10, 10).atZone(BERLIN);
        return z.toInstant().toEpochMilli();
    }
}
