package com.imtrinity94.palmrest;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Names, email addresses and phone numbers typed into boxes that ask for them. Only if the user switched this on, and only on the phone. */
final class Facts {
    static final int EMAIL = 1, PHONE = 2, NAME = 3, FIRST = 4, LAST = 5;
    static final String[] LABEL = {"", "Email", "Phone", "Name", "First name", "Last name"};
    static final int OFTEN = 2;                 // offered once it was used this many times, so a typing mistake is not
    private static final int KEEP = 40;

    static final class Fact { int kind, count; long last; String value; }

    private final SharedPreferences p;
    private List<Fact> all;

    Facts(Context c) { p = c.getSharedPreferences("details", Context.MODE_PRIVATE); load(); }

    /** The settings page can change the list too, so read it again before it is used. */
    void load() {
        all = new ArrayList<Fact>();
        for (String s : p.getString("all", "").split("\n")) {
            String[] a = s.split("\t", 4);
            if (a.length < 4) continue;
            try {
                Fact f = new Fact();
                f.kind = Integer.parseInt(a[0]); f.count = Integer.parseInt(a[1]); f.last = Long.parseLong(a[2]); f.value = a[3];
                if (f.kind >= EMAIL && f.kind <= LAST) all.add(f);
            } catch (NumberFormatException ignored) { }
        }
        Collections.sort(all, new Comparator<Fact>() { public int compare(Fact a, Fact b) {
            return a.count != b.count ? b.count - a.count : Long.compare(b.last, a.last);
        } });
    }

    private void save() {
        StringBuilder b = new StringBuilder();
        for (Fact f : all) b.append(f.kind).append('\t').append(f.count).append('\t').append(f.last).append('\t').append(f.value).append('\n');
        p.edit().putString("all", b.toString()).apply();
    }

    List<Fact> all() { return all; }

    void used(int kind, String value) {
        value = value.trim();
        if (!valid(kind, value)) return;
        load();
        Fact f = null;
        for (Fact x : all) if (x.kind == kind && x.value.equalsIgnoreCase(value)) f = x;
        if (f == null) {
            if (all.size() >= KEEP) {           // the one not used for the longest time makes room
                Fact old = all.get(0);
                for (Fact x : all) if (x.last < old.last) old = x;
                all.remove(old);
            }
            f = new Fact(); f.kind = kind; all.add(f);
        }
        f.value = value; f.count++; f.last = System.currentTimeMillis();
        save(); load();
    }

    void remove(Fact gone) {
        load();
        for (Fact x : new ArrayList<Fact>(all)) if (x.kind == gone.kind && x.value.equals(gone.value)) all.remove(x);
        save();
    }

    void clear() { all.clear(); p.edit().clear().apply(); }

    /** What fits this box and starts with what is in it already, most used first. */
    List<String> find(int kind, String typed, int max) {
        List<String> l = new ArrayList<String>();
        for (Fact f : all) if (f.kind == kind && f.count >= OFTEN && l.size() < max && f.value.length() > typed.length()
                && f.value.regionMatches(true, 0, typed, 0, typed.length())) l.add(f.value);
        return l;
    }

    private static final Pattern
            NEVER = Pattern.compile("pass(word|code|port)|\\bpin\\b|\\botp\\b|code|card|cvv|cvc|account|iban|secret|security|search|mother|father|maiden|aadhaar|\\bpan\\b|\\bssn\\b|\\btax"),
            MAIL_BOX = Pattern.compile("e-?mail"),
            PHONE_BOX = Pattern.compile("phone|mobile|whatsapp|\\btel\\b|contact n"),
            FIRST_BOX = Pattern.compile("(first|given).?name"), LAST_BOX = Pattern.compile("(last|family).?name|surname"),
            NAME_BOX = Pattern.compile("(full|your).?name|^\\s*name\\b"),
            OTHER_NAME = Pattern.compile("user|login|nick|file|folder|company|business|display|product|project|\\bpet\\b|city|bank|school|network|device|group|event|list"),
            MAIL = Pattern.compile("[^\\s@,;<>]+@[^\\s@,;<>]+\\.[A-Za-z]{2,}"), WORDS = Pattern.compile("[\\p{L}\\p{M}.'\u2019-]+( [\\p{L}\\p{M}.'\u2019-]+){0,4}");

    /** What a box asks for, or 0. It goes by what the app says about the box, so an unmarked box is left alone. */
    static int kind(EditorInfo e, int type) {
        if (e == null) return 0;
        String app = e.packageName == null ? "" : e.packageName;
        String s = ((e.hintText == null ? "" : e.hintText) + " " + (e.label == null ? "" : e.label) + " " + (e.fieldName == null ? "" : e.fieldName))
                .trim().toLowerCase(Locale.ENGLISH);
        if (NEVER.matcher(s).find()) return 0;
        int cls = type & InputType.TYPE_MASK_CLASS, v = type & InputType.TYPE_MASK_VARIATION;
        boolean text = cls == InputType.TYPE_CLASS_TEXT;
        if (app.contains("contacts") || app.contains("dialer") || app.contains("incallui") || app.contains("mail") || app.endsWith(".gm") || app.contains("outlook")) return 0;    // these hold other people's details
        if (text && (v == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS || v == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS)) return EMAIL;
        if ((cls == InputType.TYPE_CLASS_PHONE || cls == InputType.TYPE_CLASS_NUMBER || text) && PHONE_BOX.matcher(s).find() && !MAIL_BOX.matcher(s).find()) return PHONE;
        if (!text || (type & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0) return 0;
        if (v != InputType.TYPE_TEXT_VARIATION_NORMAL && v != InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT && v != InputType.TYPE_TEXT_VARIATION_PERSON_NAME) return 0;
        if (MAIL_BOX.matcher(s).find()) return EMAIL;
        if (FIRST_BOX.matcher(s).find()) return FIRST;
        if (LAST_BOX.matcher(s).find()) return LAST;
        if (OTHER_NAME.matcher(s).find()) return 0;
        return v == InputType.TYPE_TEXT_VARIATION_PERSON_NAME || NAME_BOX.matcher(s).find() ? NAME : 0;
    }

    static boolean valid(int kind, String s) {
        if (kind == EMAIL) return s.length() <= 80 && MAIL.matcher(s).matches();
        if (kind == PHONE) {
            // Without a plus, 12 digits or more are rather an ID or a card.
            int n = s.replaceAll("[^0-9]", "").length();
            return s.matches("\\+?[0-9 ()./-]+") && n >= 8 && n <= (s.startsWith("+") ? 15 : 11);
        }
        return s.length() >= 2 && s.length() <= 40 && WORDS.matcher(s).matches();
    }
}
