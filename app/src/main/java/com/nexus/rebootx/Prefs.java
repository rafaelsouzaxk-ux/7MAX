package com.nexus.rebootx;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * NEXUS STORAGE + NEXUS THEMES + NEXUS VISUAL ENGINE params.
 * Persistência real em SharedPreferences.
 * Perfis gráficos com parâmetros reais que alteram o BgView.
 */
final class Prefs {
    // Índices dos parâmetros controláveis
    static final int GLOW = 0, SAT = 1, SHADOW = 2, PART = 3, SPEED = 4, PARALLAX = 5;
    static final String[] PARAM_NAMES = {
            "Brilho neon", "Saturação", "Sombras", "Partículas", "Velocidade", "Paralaxe"
    };

    // Perfis alinhados à identidade NEXUS + mockup
    static final String[] PROFILES = {
            "VOXEL CLASSIC",      // 0 - pixel/blocos nítidos
            "VOXEL VIVID",        // 1 - cores intensas
            "CRYSTAL DEPTH",      // 2 - profundidade + sombras
            "POCKET CINEMATIC",   // 3 - partículas + transições
            "ULTRA PERFORMANCE",  // 4 - mínimo
            "NEXUS CYBERPUNK",    // 5 - estilo cyber
            "RETROID CLASSIC",    // 6
            "CUSTOM ENGINE"       // 7
    };

    // Presets [GLOW, SAT, SHADOW, PART, SPEED, PARALLAX] 0-100
    static final int[][] PRESETS = {
            {35, 50, 25, 15, 40, 15},   // VOXEL CLASSIC
            {70, 100, 40, 45, 65, 30},  // VOXEL VIVID
            {55, 75, 85, 35, 50, 90},   // CRYSTAL DEPTH
            {85, 90, 65, 90, 55, 70},   // POCKET CINEMATIC
            {8, 40, 0, 0, 15, 0},       // ULTRA PERFORMANCE
            {90, 85, 55, 70, 75, 50},   // NEXUS CYBERPUNK
            {45, 60, 45, 30, 45, 40},   // RETROID CLASSIC
            null                        // CUSTOM
    };

    static final int CUSTOM = 7;
    private final SharedPreferences sp;

    Prefs(Context c) {
        sp = c.getSharedPreferences("nexus_reboot_x", Context.MODE_PRIVATE);
    }

    int profile() {
        int p = sp.getInt("profile", 2);
        return (p < 0 || p > CUSTOM) ? 2 : p;
    }

    void setProfile(int p) {
        sp.edit().putInt("profile", Math.max(0, Math.min(CUSTOM, p))).apply();
    }

    int custom(int i) {
        return sp.getInt("c" + i, PRESETS[2][i]);
    }

    int param(int i) {
        int p = profile();
        return p == CUSTOM ? custom(i) : PRESETS[p][i];
    }

    /** Ao mexer num slider com perfil pronto, copia para CUSTOM e aplica. */
    void setParamFromUser(int i, int v) {
        int p = profile();
        SharedPreferences.Editor e = sp.edit();
        if (p != CUSTOM) {
            for (int k = 0; k < 6; k++) e.putInt("c" + k, PRESETS[p][k]);
            e.putInt("profile", CUSTOM);
        }
        e.putInt("c" + i, Math.max(0, Math.min(100, v))).apply();
    }

    boolean gamer() { return sp.getBoolean("gamer", true); }
    void setGamer(boolean b) { sp.edit().putBoolean("gamer", b).apply(); }

    boolean reduceMotion() { return sp.getBoolean("reduce", false); }
    void setReduceMotion(boolean b) { sp.edit().putBoolean("reduce", b).apply(); }

    int cols() { return Math.max(3, Math.min(6, sp.getInt("cols", 4))); }
    void setCols(int c) { sp.edit().putInt("cols", Math.max(3, Math.min(6, c))).apply(); }

    // Qualidade gráfica global (0=baixo, 1=equilibrado, 2=alto)
    int quality() { return Math.max(0, Math.min(2, sp.getInt("quality", 1))); }
    void setQuality(int q) { sp.edit().putInt("quality", q).apply(); }

    // Tema de cena de fundo (0=cidade, 1=floresta, 2=noite, 3=futurista)
    int scene() { return Math.max(0, Math.min(3, sp.getInt("scene", 0))); }
    void setScene(int s) { sp.edit().putInt("scene", s).apply(); }

    Set<String> set(String k) {
        return new HashSet<>(sp.getStringSet(k, new HashSet<String>()));
    }

    boolean in(String k, String v) { return set(k).contains(v); }

    void toggle(String k, String v) {
        Set<String> s = set(k);
        if (!s.remove(v)) s.add(v);
        sp.edit().putStringSet(k, s).apply();
    }

    void clear(String k) { sp.edit().remove(k).apply(); }

    List<String> recents() {
        List<String> out = new ArrayList<>();
        String s = sp.getString("recent", "");
        if (!s.isEmpty()) for (String x : s.split(",")) if (!x.isEmpty()) out.add(x);
        return out;
    }

    void pushRecent(String pkg) {
        List<String> r = recents();
        r.remove(pkg);
        r.add(0, pkg);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(12, r.size()); i++) {
            if (i > 0) sb.append(',');
            sb.append(r.get(i));
        }
        sp.edit().putString("recent", sb.toString()).apply();
    }

    String exportJson() {
        try {
            JSONObject o = new JSONObject();
            o.put("nexus", 2);
            o.put("profile", profile());
            JSONArray a = new JSONArray();
            for (int i = 0; i < 6; i++) a.put(custom(i));
            o.put("custom", a);
            o.put("cols", cols());
            o.put("gamer", gamer());
            o.put("reduce", reduceMotion());
            o.put("quality", quality());
            o.put("scene", scene());
            o.put("favs", new JSONArray(set("favs")));
            o.put("games", new JSONArray(set("games")));
            o.put("hidden", new JSONArray(set("hidden")));
            return o.toString(2);
        } catch (Exception e) {
            return "{}";
        }
    }

    /** Valida e aplica. Retorna false se inválido (não altera nada). */
    boolean importJson(String s) {
        try {
            JSONObject o = new JSONObject(s);
            int ver = o.optInt("nexus", 0);
            if (ver < 1 || ver > 2) return false;
            int p = o.getInt("profile");
            int cols = o.getInt("cols");
            JSONArray a = o.getJSONArray("custom");
            if (p < 0 || p > CUSTOM || cols < 3 || cols > 6 || a.length() != 6) return false;
            int[] c = new int[6];
            for (int i = 0; i < 6; i++) {
                c[i] = a.getInt(i);
                if (c[i] < 0 || c[i] > 100) return false;
            }
            boolean g = o.optBoolean("gamer", true);
            boolean r = o.optBoolean("reduce", false);
            int q = o.optInt("quality", 1);
            int sc = o.optInt("scene", 0);

            SharedPreferences.Editor e = sp.edit();
            for (int i = 0; i < 6; i++) e.putInt("c" + i, c[i]);
            e.putInt("profile", p)
             .putInt("cols", cols)
             .putBoolean("gamer", g)
             .putBoolean("reduce", r)
             .putInt("quality", Math.max(0, Math.min(2, q)))
             .putInt("scene", Math.max(0, Math.min(3, sc)));

            if (o.has("favs")) {
                Set<String> fav = new HashSet<>();
                JSONArray fa = o.getJSONArray("favs");
                for (int i = 0; i < fa.length(); i++) fav.add(fa.getString(i));
                e.putStringSet("favs", fav);
            }
            if (o.has("games")) {
                Set<String> gm = new HashSet<>();
                JSONArray ga = o.getJSONArray("games");
                for (int i = 0; i < ga.length(); i++) gm.add(ga.getString(i));
                e.putStringSet("games", gm);
            }
            if (o.has("hidden")) {
                Set<String> hd = new HashSet<>();
                JSONArray ha = o.getJSONArray("hidden");
                for (int i = 0; i < ha.length(); i++) hd.add(ha.getString(i));
                e.putStringSet("hidden", hd);
            }
            e.apply();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Restaura visual; mantém favoritos, jogos e ocultos. */
    void resetVisual() {
        SharedPreferences.Editor e = sp.edit()
                .remove("profile")
                .remove("gamer")
                .remove("reduce")
                .remove("cols")
                .remove("quality")
                .remove("scene");
        for (int i = 0; i < 6; i++) e.remove("c" + i);
        e.apply();
    }

    void resetAll() {
        sp.edit().clear().apply();
    }
}
