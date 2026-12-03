package com.nexus.rebootx;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.BroadcastReceiver;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * NEXUS REBOOT X — ANDROID POCKET MINI v1.1
 * Interface redesenhada próxima ao mockup cyber-cartoon:
 * cobalto / ciano / lima, painéis arredondados, navegação inferior,
 * hero, painel rápido, biblioteca, temas, monitor e configurações.
 */
public class MainActivity extends Activity {

    static final int BG     = 0xFF04101F;
    static final int PANEL  = 0xE80A1E36;
    static final int CYAN   = 0xFF00E5FF;
    static final int LIME   = 0xFF7CFF00;
    static final int BLUE   = 0xFF1A6BFF;
    static final int TEXT   = 0xFFF0FBFF;
    static final int DIM    = 0xFF7AA8C4;

    static final class AppEntry {
        String pkg, label;
        Drawable icon;
        ComponentName cn;
        boolean autoGame;
    }

    private Prefs prefs;
    private BgView bg;
    private TextView clock, status;
    private final TextView[] tabIcons = new TextView[6];
    private EditText search;
    private GridView grid;
    private LinearLayout favRow, recRow, contentArea, appsCol;
    private ScrollView monitorScroll, themesScroll, settingsScroll, homeScroll;
    private TextView monitorText;
    private final List<AppEntry> all = new ArrayList<>(), shown = new ArrayList<>();
    private BaseAdapter adapter;
    private int tab = 0;
    private int filterMode = 0;
    private final Handler h = new Handler(Looper.getMainLooper());
    private float dens;
    private BroadcastReceiver pkgReceiver;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (clock != null)
                clock.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date()));
            if (status != null) {
                int b = SystemMonitor.batteryPct(MainActivity.this);
                status.setText((b >= 0 ? b + "%" : "--%") + "  " +
                        SystemMonitor.net(MainActivity.this).toUpperCase(Locale.getDefault()));
            }
            if (tab == 4 && monitorText != null)
                monitorText.setText(SystemMonitor.report(MainActivity.this, bg, prefs));
            h.postDelayed(this, 1000);
        }
    };

    int dp(int v) { return (int) (v * dens + 0.5f); }

    TextView tv(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        t.setTypeface(Typeface.MONOSPACE, bold ? Typeface.BOLD : Typeface.NORMAL);
        return t;
    }

    GradientDrawable box(int fill, int stroke, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill); g.setCornerRadius(dp(radiusDp));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    GradientDrawable neonBox(int fill, int stroke, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill); g.setCornerRadius(dp(radiusDp));
        g.setStroke(dp(2), stroke);
        return g;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        dens = getResources().getDisplayMetrics().density;
        prefs = new Prefs(this);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        bg = new BgView(this, prefs);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), dp(6), dp(12), dp(4));
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        // TOP
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        clock = tv("--:--", 22, CYAN, true);
        TextView brand = tv("NEXUS REBOOT X", 11, LIME, true);
        brand.setGravity(Gravity.CENTER);
        status = tv("--%", 11, TEXT, true);
        status.setGravity(Gravity.END);
        top.addView(clock, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(brand, new LinearLayout.LayoutParams(0, -2, 1.6f));
        top.addView(status, new LinearLayout.LayoutParams(0, -2, 1));
        col.addView(top);

        contentArea = new LinearLayout(this);
        contentArea.setOrientation(LinearLayout.VERTICAL);
        col.addView(contentArea, new LinearLayout.LayoutParams(-1, 0, 1));

        buildHome();
        buildApps();
        buildThemes();
        buildMonitor();
        buildSettings();

        // BOTTOM NAV
        LinearLayout bottom = new LinearLayout(this);
        bottom.setBackground(box(0xF0061528, CYAN, 18));
        bottom.setPadding(dp(2), dp(6), dp(2), dp(6));
        String[] labels = {"Início", "Jogos", "Apps", "Temas", "Desemp.", "Config"};
        String[] icons  = {"⌂", "▶", "▦", "◈", "◉", "⚙"};
        for (int i = 0; i < 6; i++) {
            final int idx = i;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            TextView ic = tv(icons[i], 15, DIM, true);
            ic.setGravity(Gravity.CENTER);
            TextView lb = tv(labels[i], 9, DIM, false);
            lb.setGravity(Gravity.CENTER);
            item.addView(ic); item.addView(lb);
            item.setOnClickListener(v -> setTab(idx));
            tabIcons[i] = ic;
            bottom.addView(item, new LinearLayout.LayoutParams(0, -2, 1));
        }
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.topMargin = dp(4);
        col.addView(bottom, bp);

        setContentView(root);
        applyColumns();
        setTab(0);
        loadApps();
        h.post(tick);

        pkgReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) { loadApps(); }
        };
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(pkgReceiver, f);
    }

    private void buildHome() {
        homeScroll = new ScrollView(this);
        LinearLayout home = new LinearLayout(this);
        home.setOrientation(LinearLayout.VERTICAL);

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setBackground(neonBox(PANEL, CYAN, 16));
        hero.setPadding(dp(14), dp(12), dp(14), dp(12));
        hero.addView(tv("NEXUS ELITE  ·  PLAY · CUSTOMIZE · EVOLVE", 9, LIME, true));
        hero.addView(tv("SEU CELULAR,\nMAIS PODEROSO!", 16, TEXT, true));
        hero.addView(tv("Explore um novo mundo de possibilidades com o NEXUS", 11, DIM, false));
        TextView explore = tv("  EXPLORAR ▶  ", 13, 0xFF04101F, true);
        explore.setBackground(box(LIME, 0, 10));
        explore.setPadding(dp(10), dp(8), dp(10), dp(8));
        explore.setOnClickListener(v -> setTab(1));
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(-2, -2);
        ep.topMargin = dp(8);
        hero.addView(explore, ep);
        home.addView(hero);

        TextView qTitle = tv("PAINEL RÁPIDO", 10, CYAN, true);
        LinearLayout.LayoutParams qt = new LinearLayout.LayoutParams(-1, -2);
        qt.topMargin = dp(10);
        home.addView(qTitle, qt);

        LinearLayout quick = new LinearLayout(this);
        quick.setBackground(box(PANEL, BLUE, 14));
        quick.setPadding(dp(6), dp(8), dp(6), dp(8));
        String[] qL = {"Wi-Fi", "BT", "Brilho", "Som", "Jogo", "Cfg"};
        String[] qI = {"⌁", "ⓑ", "☀", "♪", "▶", "⚙"};
        final String[] acts = {"wifi", "bt", "bright", "sound", "game", "cfg"};
        for (int i = 0; i < 6; i++) {
            final String act = acts[i];
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setBackground(box(0x3300E5FF, CYAN, 10));
            cell.setPadding(dp(2), dp(6), dp(2), dp(6));
            TextView ic = tv(qI[i], 15, LIME, true);
            ic.setGravity(Gravity.CENTER);
            TextView lb = tv(qL[i], 9, TEXT, false);
            lb.setGravity(Gravity.CENTER);
            cell.addView(ic); cell.addView(lb);
            cell.setOnClickListener(v -> quickAction(act));
            quick.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
        }
        home.addView(quick);

        LinearLayout favBox = new LinearLayout(this);
        favBox.setOrientation(LinearLayout.VERTICAL);
        favBox.setPadding(0, dp(8), 0, 0);
        favRow = new LinearLayout(this);
        recRow = new LinearLayout(this);
        favBox.addView(tv("FAVORITOS", 10, LIME, true));
        favBox.addView(scrollRow(favRow));
        favBox.addView(tv("RECENTES", 10, CYAN, true));
        favBox.addView(scrollRow(recRow));
        home.addView(favBox);

        homeScroll.addView(home);
    }

    private void quickAction(String act) {
        try {
            switch (act) {
                case "wifi": startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS)); break;
                case "bt": startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); break;
                case "bright": startActivity(new Intent(Settings.ACTION_DISPLAY_SETTINGS)); break;
                case "sound": startActivity(new Intent(Settings.ACTION_SOUND_SETTINGS)); break;
                case "game": setTab(1); break;
                case "cfg": setTab(5); break;
            }
        } catch (Exception e) {
            Toast.makeText(this, "Não disponível", Toast.LENGTH_SHORT).show();
        }
    }

    private void buildApps() {
        appsCol = new LinearLayout(this);
        appsCol.setOrientation(LinearLayout.VERTICAL);
        search = new EditText(this);
        search.setHint("buscar...");
        search.setHintTextColor(DIM); search.setTextColor(TEXT);
        search.setSingleLine(true); search.setTextSize(13);
        search.setTypeface(Typeface.MONOSPACE);
        search.setBackground(box(PANEL, CYAN, 12));
        search.setPadding(dp(12), dp(8), dp(12), dp(8));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b2, int c) {}
            public void onTextChanged(CharSequence s, int a, int b2, int c) { refreshList(); }
            public void afterTextChanged(Editable e) {}
        });
        appsCol.addView(search);

        grid = new GridView(this);
        grid.setVerticalSpacing(dp(8));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setSelector(box(0x3300E5FF, CYAN, 12));
        grid.setDrawSelectorOnTop(true);
        grid.setVerticalScrollBarEnabled(false);
        adapter = new BaseAdapter() {
            public int getCount() { return shown.size(); }
            public Object getItem(int i) { return shown.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View cv, ViewGroup parent) { return cell(shown.get(i)); }
        };
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, i, id) -> launch(shown.get(i)));
        grid.setOnItemLongClickListener((p, v, i, id) -> { options(shown.get(i)); return true; });
        appsCol.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    private void buildThemes() {
        themesScroll = new ScrollView(this);
        LinearLayout th = new LinearLayout(this);
        th.setOrientation(LinearLayout.VERTICAL);
        th.setPadding(dp(4), dp(4), dp(4), dp(12));

        th.addView(tv("PERFIS GRÁFICOS (SHADERS)", 11, LIME, true));
        th.addView(tv("Cada perfil altera parâmetros reais do motor", 10, DIM, false));

        for (int i = 0; i < Prefs.PROFILES.length; i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(this);
            row.setBackground(box(PANEL, 0, 12));
            row.setPadding(dp(12), dp(10), dp(12), dp(10));
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView radio = tv(prefs.profile() == i ? "◉" : "○", 16, prefs.profile() == i ? LIME : DIM, true);
            TextView name = tv(Prefs.PROFILES[i], 13, TEXT, true);
            row.addView(radio);
            LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(0, -2, 1);
            np.leftMargin = dp(10);
            row.addView(name, np);
            row.setOnClickListener(v -> {
                prefs.setProfile(idx);
                bg.refresh();
                setTab(3); // rebuild visual
                Toast.makeText(this, "Perfil: " + Prefs.PROFILES[idx], Toast.LENGTH_SHORT).show();
            });
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
            rp.topMargin = dp(6);
            th.addView(row, rp);
        }

        th.addView(tv("CENA DE FUNDO", 11, CYAN, true));
        String[] scenes = {"Cidade", "Floresta", "Noite", "Futuro"};
        LinearLayout sceneRow = new LinearLayout(this);
        for (int i = 0; i < 4; i++) {
            final int s = i;
            TextView btn = tv(scenes[i], 11, TEXT, false);
            btn.setBackground(box(prefs.scene() == i ? 0x4400E5FF : PANEL, CYAN, 10));
            btn.setPadding(dp(8), dp(8), dp(8), dp(8));
            btn.setGravity(Gravity.CENTER);
            btn.setOnClickListener(v -> {
                prefs.setScene(s);
                bg.refresh();
                setTab(3);
            });
            sceneRow.addView(btn, new LinearLayout.LayoutParams(0, -2, 1));
        }
        LinearLayout.LayoutParams srp = new LinearLayout.LayoutParams(-1, -2);
        srp.topMargin = dp(6);
        th.addView(sceneRow, srp);

        th.addView(tv("QUALIDADE", 11, CYAN, true));
        String[] quals = {"Baixo", "Equilibrado", "Alto"};
        LinearLayout qRow = new LinearLayout(this);
        for (int i = 0; i < 3; i++) {
            final int q = i;
            TextView btn = tv(quals[i], 12, TEXT, true);
            btn.setBackground(box(prefs.quality() == i ? 0x447CFF00 : PANEL, LIME, 10));
            btn.setPadding(dp(10), dp(10), dp(10), dp(10));
            btn.setGravity(Gravity.CENTER);
            btn.setOnClickListener(v -> {
                prefs.setQuality(q);
                bg.refresh();
                setTab(3);
            });
            qRow.addView(btn, new LinearLayout.LayoutParams(0, -2, 1));
        }
        th.addView(qRow, srp);

        th.addView(tv("AJUSTES FINOS", 11, LIME, true));
        for (int i = 0; i < 6; i++) {
            final int pi = i;
            LinearLayout sl = new LinearLayout(this);
            sl.setOrientation(LinearLayout.VERTICAL);
            sl.setPadding(0, dp(4), 0, dp(2));
            final TextView label = tv(Prefs.PARAM_NAMES[i] + ": " + prefs.param(i), 11, DIM, false);
            SeekBar sb = new SeekBar(this);
            sb.setMax(100);
            sb.setProgress(prefs.param(i));
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar s, int v, boolean fromUser) {
                    if (fromUser) {
                        prefs.setParamFromUser(pi, v);
                        label.setText(Prefs.PARAM_NAMES[pi] + ": " + v);
                        bg.refresh();
                    }
                }
                public void onStartTrackingTouch(SeekBar s) {}
                public void onStopTrackingTouch(SeekBar s) {}
            });
            sl.addView(label); sl.addView(sb);
            th.addView(sl);
        }

        LinearLayout actions = new LinearLayout(this);
        actions.setPadding(0, dp(10), 0, 0);
        TextView exp = tv("EXPORTAR", 12, CYAN, true);
        exp.setBackground(box(PANEL, CYAN, 10));
        exp.setPadding(dp(12), dp(10), dp(12), dp(10));
        exp.setGravity(Gravity.CENTER);
        exp.setOnClickListener(v -> {
            String j = prefs.exportJson();
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("nexus_theme", j));
            Toast.makeText(this, "Tema copiado", Toast.LENGTH_LONG).show();
        });
        TextView rst = tv("RESTAURAR", 12, LIME, true);
        rst.setBackground(box(PANEL, LIME, 10));
        rst.setPadding(dp(12), dp(10), dp(12), dp(10));
        rst.setGravity(Gravity.CENTER);
        rst.setOnClickListener(v -> {
            prefs.resetVisual();
            bg.refresh();
            setTab(3);
            Toast.makeText(this, "Restaurado", Toast.LENGTH_SHORT).show();
        });
        actions.addView(exp, new LinearLayout.LayoutParams(0, -2, 1));
        actions.addView(rst, new LinearLayout.LayoutParams(0, -2, 1));
        th.addView(actions);

        themesScroll.addView(th);
    }

    private void buildMonitor() {
        monitorScroll = new ScrollView(this);
        monitorText = tv("", 12, TEXT, false);
        monitorText.setPadding(dp(12), dp(12), dp(12), dp(12));
        monitorText.setBackground(box(PANEL, CYAN, 16));
        monitorScroll.addView(monitorText);
    }

    private void buildSettings() {
        settingsScroll = new ScrollView(this);
        LinearLayout st = new LinearLayout(this);
        st.setOrientation(LinearLayout.VERTICAL);
        st.setPadding(dp(6), dp(6), dp(6), dp(16));

        st.addView(tv("CONFIGURAÇÕES NEXUS", 13, LIME, true));

        addToggle(st, "Modo Gamer (motor gráfico)", prefs.gamer(), v -> {
            prefs.setGamer(!prefs.gamer());
            bg.refresh();
            ((TextView) v).setText(prefs.gamer() ? "◉  Modo Gamer (motor gráfico)" : "○  Modo Gamer (motor gráfico)");
        });
        addToggle(st, "Reduzir animações", prefs.reduceMotion(), v -> {
            prefs.setReduceMotion(!prefs.reduceMotion());
            bg.refresh();
            ((TextView) v).setText(prefs.reduceMotion() ? "◉  Reduzir animações" : "○  Reduzir animações");
        });

        st.addView(tv("COLUNAS: " + prefs.cols(), 12, DIM, false));
        SeekBar cols = new SeekBar(this);
        cols.setMax(3);
        cols.setProgress(prefs.cols() - 3);
        cols.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int v, boolean fromUser) {
                if (fromUser) {
                    prefs.setCols(v + 3);
                    applyColumns();
                    if (adapter != null) adapter.notifyDataSetChanged();
                }
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        st.addView(cols);

        st.addView(tv("ATALHOS DO SISTEMA", 12, CYAN, true));
        addBtn(st, "Definir como Launcher padrão", () -> {
            try { startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)); }
            catch (Exception e) { Toast.makeText(this, "Configurações > Apps > Launcher", Toast.LENGTH_LONG).show(); }
        });
        addBtn(st, "Rede / Wi-Fi", () -> startActivity(new Intent(Settings.ACTION_WIRELESS_SETTINGS)));
        addBtn(st, "Bateria", () -> startActivity(new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)));
        addBtn(st, "Apps instalados", () -> startActivity(new Intent(Settings.ACTION_APPLICATION_SETTINGS)));
        addBtn(st, "Sobre o aparelho", () -> startActivity(new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)));
        addBtn(st, "Opções de desenvolvedor", () -> {
            try { startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)); }
            catch (Exception e) { Toast.makeText(this, "Ative as opções de desenvolvedor", Toast.LENGTH_SHORT).show(); }
        });

        st.addView(tv("DADOS", 12, CYAN, true));
        addBtn(st, "Exportar tema (clipboard)", () -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("nexus", prefs.exportJson()));
            Toast.makeText(this, "JSON copiado", Toast.LENGTH_SHORT).show();
        });
        addBtn(st, "Restaurar visual", () -> {
            prefs.resetVisual(); bg.refresh();
            Toast.makeText(this, "Restaurado", Toast.LENGTH_SHORT).show();
        });
        addBtn(st, "Limpar favoritos / jogos / ocultos", () -> {
            prefs.clear("favs"); prefs.clear("games"); prefs.clear("hidden");
            loadApps(); Toast.makeText(this, "Limpo", Toast.LENGTH_SHORT).show();
        });

        st.addView(tv("NEXUS REBOOT X  v1.1.0-nexus\nLauncher gamer · motor voxel · zero root", 10, DIM, false));
        settingsScroll.addView(st);
    }

    private void addToggle(LinearLayout parent, String label, boolean on, View.OnClickListener click) {
        TextView t = tv((on ? "◉  " : "○  ") + label, 13, TEXT, false);
        t.setBackground(box(PANEL, 0, 10));
        t.setPadding(dp(12), dp(12), dp(12), dp(12));
        t.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(6);
        parent.addView(t, lp);
    }

    private void addBtn(LinearLayout parent, String label, Runnable action) {
        TextView t = tv(label, 12, CYAN, true);
        t.setBackground(box(PANEL, CYAN, 10));
        t.setPadding(dp(12), dp(11), dp(12), dp(11));
        t.setGravity(Gravity.CENTER);
        t.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(6);
        parent.addView(t, lp);
    }

    private void setTab(int idx) {
        tab = idx;
        for (int i = 0; i < 6; i++)
            if (tabIcons[i] != null) tabIcons[i].setTextColor(i == idx ? LIME : DIM);
        contentArea.removeAllViews();
        switch (idx) {
            case 0:
                contentArea.addView(homeScroll, new LinearLayout.LayoutParams(-1, -1));
                refreshFavRec();
                break;
            case 1:
                contentArea.addView(appsCol, new LinearLayout.LayoutParams(-1, -1));
                search.setHint("buscar jogos...");
                filterMode = 1; refreshList();
                break;
            case 2:
                contentArea.addView(appsCol, new LinearLayout.LayoutParams(-1, -1));
                search.setHint("buscar apps...");
                filterMode = 0; refreshList();
                break;
            case 3:
                buildThemes(); // refresh selection state
                contentArea.addView(themesScroll, new LinearLayout.LayoutParams(-1, -1));
                break;
            case 4:
                contentArea.addView(monitorScroll, new LinearLayout.LayoutParams(-1, -1));
                monitorText.setText(SystemMonitor.report(this, bg, prefs));
                break;
            case 5:
                contentArea.addView(settingsScroll, new LinearLayout.LayoutParams(-1, -1));
                break;
        }
    }

    private void loadApps() {
        all.clear();
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN, null);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list = pm.queryIntentActivities(main, 0);
        for (ResolveInfo ri : list) {
            if (ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            if (prefs.in("hidden", pkg)) continue;
            AppEntry e = new AppEntry();
            e.pkg = pkg;
            e.label = ri.loadLabel(pm).toString();
            e.icon = ri.loadIcon(pm);
            e.cn = new ComponentName(pkg, ri.activityInfo.name);
            String low = e.label.toLowerCase(Locale.ROOT);
            e.autoGame = low.contains("game") || low.contains("jogo") || low.contains("play")
                    || low.contains("minecraft") || low.contains("roblox") || low.contains("free fire")
                    || low.contains("stumble") || low.contains("gta") || low.contains("emul")
                    || prefs.in("games", pkg);
            all.add(e);
        }
        Collections.sort(all, new Comparator<AppEntry>() {
            public int compare(AppEntry a, AppEntry b) { return a.label.compareToIgnoreCase(b.label); }
        });
        refreshList();
        refreshFavRec();
    }

    private void refreshList() {
        shown.clear();
        String q = search != null ? search.getText().toString().trim().toLowerCase(Locale.ROOT) : "";
        for (AppEntry e : all) {
            if (filterMode == 1 && !e.autoGame && !prefs.in("games", e.pkg)) continue;
            if (!q.isEmpty() && !e.label.toLowerCase(Locale.ROOT).contains(q)
                    && !e.pkg.toLowerCase(Locale.ROOT).contains(q)) continue;
            shown.add(e);
        }
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    private void refreshFavRec() {
        if (favRow == null) return;
        favRow.removeAllViews();
        recRow.removeAllViews();
        for (AppEntry e : all) if (prefs.in("favs", e.pkg)) favRow.addView(miniIcon(e));
        for (String pkg : prefs.recents()) {
            for (AppEntry e : all) {
                if (e.pkg.equals(pkg)) { recRow.addView(miniIcon(e)); break; }
            }
        }
    }

    private View miniIcon(final AppEntry e) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setPadding(dp(6), dp(4), dp(6), dp(4));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(e.icon);
        int s = dp(40);
        iv.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        TextView t = tv(e.label.length() > 8 ? e.label.substring(0, 7) + "…" : e.label, 8, TEXT, false);
        t.setGravity(Gravity.CENTER);
        l.addView(iv); l.addView(t);
        l.setOnClickListener(v -> launch(e));
        l.setOnLongClickListener(v -> { options(e); return true; });
        return l;
    }

    private View cell(final AppEntry e) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        l.setPadding(dp(2), dp(6), dp(2), dp(4));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(e.icon);
        int px = iconPx();
        iv.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        iv.setPadding(dp(4), dp(4), dp(4), dp(4));
        if (prefs.in("favs", e.pkg)) iv.setBackground(box(0x337CFF00, LIME, 12));
        TextView t = tv(e.label.length() > 10 ? e.label.substring(0, 9) + "…" : e.label, 10, TEXT, false);
        t.setGravity(Gravity.CENTER);
        l.addView(iv); l.addView(t);
        return l;
    }

    private int iconPx() {
        int w = getResources().getDisplayMetrics().widthPixels;
        boolean land = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        int cols = prefs.cols() + (land ? 2 : 0);
        return Math.min(dp(64), (int) (w / (float) cols * 0.52f));
    }

    private void applyColumns() {
        boolean land = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        if (grid != null) grid.setNumColumns(prefs.cols() + (land ? 2 : 0));
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        applyColumns();
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    private void launch(AppEntry e) {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_LAUNCHER);
            i.setComponent(e.cn);
            i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(i);
            prefs.pushRecent(e.pkg);
            refreshFavRec();
        } catch (Exception ex) {
            Toast.makeText(this, "Não foi possível abrir", Toast.LENGTH_SHORT).show();
        }
    }

    private void options(final AppEntry e) {
        boolean isFav = prefs.in("favs", e.pkg);
        boolean isGame = prefs.in("games", e.pkg) || e.autoGame;
        String[] items = {
                isFav ? "Remover dos favoritos" : "Adicionar aos favoritos",
                isGame ? "Desmarcar como jogo" : "Marcar como jogo",
                "Ocultar este app",
                "Informações do app"
        };
        new AlertDialog.Builder(this)
                .setTitle(e.label)
                .setItems(items, (d, which) -> {
                    switch (which) {
                        case 0: prefs.toggle("favs", e.pkg); refreshFavRec(); adapter.notifyDataSetChanged(); break;
                        case 1: prefs.toggle("games", e.pkg); refreshList(); break;
                        case 2: prefs.toggle("hidden", e.pkg); loadApps(); break;
                        case 3:
                            try {
                                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                                i.setData(Uri.parse("package:" + e.pkg));
                                startActivity(i);
                            } catch (Exception ignored) {}
                            break;
                    }
                }).show();
    }

    private View scrollRow(LinearLayout row) {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        row.setPadding(0, dp(4), 0, dp(6));
        hs.addView(row);
        return hs;
    }

    @Override protected void onDestroy() {
        h.removeCallbacks(tick);
        try { unregisterReceiver(pkgReceiver); } catch (Exception ignored) {}
        super.onDestroy();
    }

    @Override protected void onResume() {
        super.onResume();
        if (bg != null) bg.refresh();
    }
}
