package com.clar.fivegtoggle;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {

    private static final int REQ_SHIZUKU = 1001;

    private static final int BLACK = Color.BLACK;
    private static final int WHITE = Color.WHITE;
    private static final int MUTED = Color.parseColor("#A3A3A3");
    private static final int DIM_BORDER = Color.parseColor("#4D4D4D");

    private TextView statusPill;
    private TextView modeTitle;
    private TextView modeSub;
    private TextView rawLine;
    private TextView toggleButton;
    private LinearLayout heroCard;
    private LinearLayout shizukuCard;
    private TextView shizukuInfo;
    private TextView shizukuActionBtn;
    private LinearLayout optNrLte;
    private LinearLayout optNrOnly;
    private TextView optNrLteTitle;
    private TextView optNrOnlyTitle;

    private NetworkMode currentMode = NetworkMode.UNKNOWN;
    private ShizukuController.State shizukuState = ShizukuController.State.SHIZUKU_NOT_RUNNING;
    private boolean busy = false;

    private final Shizuku.OnBinderReceivedListener binderListener = this::refreshStatus;
    private final Shizuku.OnBinderDeadListener deadListener = this::refreshStatus;
    private final Shizuku.OnRequestPermissionResultListener permListener = (reqCode, grantResult) -> {
        if (reqCode == REQ_SHIZUKU) {
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                refreshStatus();
            } else {
                Toast.makeText(this, "Shizuku izni reddedildi", Toast.LENGTH_SHORT).show();
                refreshStatus();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
        try {
            Shizuku.addBinderReceivedListenerSticky(binderListener);
            Shizuku.addBinderDeadListener(deadListener);
            Shizuku.addRequestPermissionResultListener(permListener);
        } catch (Throwable ignored) {
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateTargetOptionVisuals();
        refreshStatus();
    }

    @Override
    protected void onDestroy() {
        try {
            Shizuku.removeBinderReceivedListener(binderListener);
            Shizuku.removeBinderDeadListener(deadListener);
            Shizuku.removeRequestPermissionResultListener(permListener);
        } catch (Throwable ignored) {
        }
        super.onDestroy();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BLACK);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BLACK);
        root.setPadding(dp(20), dp(20), dp(20), dp(28));
        scroll.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = insets.getSystemWindowInsetTop();
            int bottom = insets.getSystemWindowInsetBottom();
            v.setPadding(dp(20), top + dp(18), dp(20), bottom + dp(28));
            return insets;
        });

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView appTitle = new TextView(this);
        appTitle.setText("5G MODU");
        appTitle.setTextColor(WHITE);
        appTitle.setTextSize(22);
        appTitle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        appTitle.setLetterSpacing(0.06f);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        header.addView(appTitle, titleLp);

        statusPill = new TextView(this);
        statusPill.setText("KONTROL");
        statusPill.setTextColor(WHITE);
        statusPill.setTextSize(11);
        statusPill.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        statusPill.setPadding(dp(10), dp(6), dp(10), dp(6));
        statusPill.setBackground(box(BLACK, WHITE, 1, 4));
        header.addView(statusPill);

        TextView refreshBtn = new TextView(this);
        refreshBtn.setText("↻");
        refreshBtn.setTextColor(WHITE);
        refreshBtn.setTextSize(18);
        refreshBtn.setGravity(Gravity.CENTER);
        refreshBtn.setBackground(box(BLACK, WHITE, 1, 4));
        LinearLayout.LayoutParams refLp = new LinearLayout.LayoutParams(dp(38), dp(36));
        refLp.leftMargin = dp(8);
        refreshBtn.setOnClickListener(v -> refreshStatus());
        header.addView(refreshBtn, refLp);

        root.addView(header);

        // Shizuku alert box
        shizukuCard = new LinearLayout(this);
        shizukuCard.setOrientation(LinearLayout.VERTICAL);
        shizukuCard.setPadding(dp(16), dp(16), dp(16), dp(16));
        shizukuCard.setBackground(box(BLACK, WHITE, 1, 4));
        shizukuCard.setVisibility(View.GONE);

        shizukuInfo = new TextView(this);
        shizukuInfo.setTextColor(WHITE);
        shizukuInfo.setTextSize(13);
        shizukuCard.addView(shizukuInfo);

        shizukuActionBtn = new TextView(this);
        shizukuActionBtn.setTextColor(BLACK);
        shizukuActionBtn.setTextSize(13);
        shizukuActionBtn.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        shizukuActionBtn.setGravity(Gravity.CENTER);
        shizukuActionBtn.setPadding(dp(14), dp(12), dp(14), dp(12));
        shizukuActionBtn.setBackground(box(WHITE, WHITE, 1, 4));
        LinearLayout.LayoutParams sBtnLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sBtnLp.topMargin = dp(12);
        shizukuActionBtn.setOnClickListener(v -> handleShizukuAction());
        shizukuCard.addView(shizukuActionBtn, sBtnLp);

        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        scLp.topMargin = dp(16);
        root.addView(shizukuCard, scLp);

        // Main status card
        heroCard = new LinearLayout(this);
        heroCard.setOrientation(LinearLayout.VERTICAL);
        heroCard.setPadding(dp(18), dp(20), dp(18), dp(18));
        heroCard.setBackground(box(BLACK, WHITE, 1, 4));

        TextView labelCurrent = new TextView(this);
        labelCurrent.setText("AKTİF MOD");
        labelCurrent.setTextColor(MUTED);
        labelCurrent.setTextSize(11);
        labelCurrent.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        labelCurrent.setLetterSpacing(0.1f);
        heroCard.addView(labelCurrent);

        modeTitle = new TextView(this);
        modeTitle.setText("Okunuyor...");
        modeTitle.setTextColor(WHITE);
        modeTitle.setTextSize(26);
        modeTitle.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams mtLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mtLp.topMargin = dp(6);
        heroCard.addView(modeTitle, mtLp);

        modeSub = new TextView(this);
        modeSub.setText("Modem sorgulanıyor");
        modeSub.setTextColor(MUTED);
        modeSub.setTextSize(13);
        LinearLayout.LayoutParams msLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        msLp.topMargin = dp(4);
        heroCard.addView(modeSub, msLp);

        rawLine = new TextView(this);
        rawLine.setTextColor(MUTED);
        rawLine.setTextSize(11);
        rawLine.setTypeface(Typeface.MONOSPACE);
        LinearLayout.LayoutParams rlLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlLp.topMargin = dp(10);
        heroCard.addView(rawLine, rlLp);

        toggleButton = new TextView(this);
        toggleButton.setText("5G MODUNU AÇ");
        toggleButton.setTextColor(BLACK);
        toggleButton.setTextSize(14);
        toggleButton.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        toggleButton.setGravity(Gravity.CENTER);
        toggleButton.setPadding(dp(16), dp(15), dp(16), dp(15));
        toggleButton.setBackground(box(WHITE, WHITE, 1, 4));
        toggleButton.setOnClickListener(v -> onToggleClicked());
        LinearLayout.LayoutParams tbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tbLp.topMargin = dp(18);
        heroCard.addView(toggleButton, tbLp);

        LinearLayout.LayoutParams hcLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hcLp.topMargin = dp(18);
        root.addView(heroCard, hcLp);

        // Target 5G mode selector
        TextView targetHeading = new TextView(this);
        targetHeading.setText("HEDEF 5G MODU");
        targetHeading.setTextColor(MUTED);
        targetHeading.setTextSize(11);
        targetHeading.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        targetHeading.setLetterSpacing(0.1f);
        LinearLayout.LayoutParams thLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        thLp.topMargin = dp(24);
        root.addView(targetHeading, thLp);

        optNrLte = buildOptionCard(
                "5G + 4.5G (Önerilen)",
                "5G NSA ve SA uyumlu. 2G/3G kapalı, VoLTE aramaları çalışır.");
        optNrLteTitle = (TextView) optNrLte.getChildAt(0);
        optNrLte.setOnClickListener(v -> selectTargetMode(NetworkMode.NR_LTE));
        LinearLayout.LayoutParams o1Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        o1Lp.topMargin = dp(10);
        root.addView(optNrLte, o1Lp);

        optNrOnly = buildOptionCard(
                "Yalnızca 5G (SA Only)",
                "Sadece saf 5G SA baz istasyonunda çeker. NSA ağda sinyal kesilir.");
        optNrOnlyTitle = (TextView) optNrOnly.getChildAt(0);
        optNrOnly.setOnClickListener(v -> selectTargetMode(NetworkMode.NR_ONLY));
        LinearLayout.LayoutParams o2Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        o2Lp.topMargin = dp(10);
        root.addView(optNrOnly, o2Lp);

        // Minimal footer note
        TextView footer = new TextView(this);
        footer.setText("Hızlı Ayarlar kutucuğu ve ana ekran widget'ı desteklenir.\nKapatıldığında 2G / 3G / 4.5G / 5G otomatik moda döner.");
        footer.setTextColor(MUTED);
        footer.setTextSize(12);
        footer.setLineSpacing(dp(3), 1f);
        footer.setPadding(dp(14), dp(12), dp(14), dp(12));
        footer.setBackground(box(BLACK, DIM_BORDER, 1, 4));
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        fLp.topMargin = dp(20);
        root.addView(footer, fLp);

        setContentView(scroll);
    }

    private LinearLayout buildOptionCard(String title, String desc) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(box(BLACK, DIM_BORDER, 1, 4));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextColor(WHITE);
        tvTitle.setTextSize(14);
        tvTitle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        card.addView(tvTitle);

        TextView tvDesc = new TextView(this);
        tvDesc.setText(desc);
        tvDesc.setTextColor(MUTED);
        tvDesc.setTextSize(12);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dLp.topMargin = dp(4);
        card.addView(tvDesc, dLp);
        return card;
    }

    private void selectTargetMode(NetworkMode mode) {
        Prefs.setTargetMode(this, mode);
        updateTargetOptionVisuals();
        if (currentMode.isFiveGLocked() && currentMode != mode && shizukuState == ShizukuController.State.OK && !busy) {
            applyMode(mode);
        } else {
            updateToggleButtonLabel();
        }
    }

    private void updateTargetOptionVisuals() {
        NetworkMode target = Prefs.getTargetMode(this);
        boolean isNrLte = (target == NetworkMode.NR_LTE);

        optNrLte.setBackground(box(BLACK, isNrLte ? WHITE : DIM_BORDER, isNrLte ? 2 : 1, 4));
        optNrLteTitle.setTextColor(isNrLte ? WHITE : MUTED);
        optNrLteTitle.setText((isNrLte ? "[×] " : "[ ] ") + "5G + 4.5G (Önerilen)");

        optNrOnly.setBackground(box(BLACK, !isNrLte ? WHITE : DIM_BORDER, !isNrLte ? 2 : 1, 4));
        optNrOnlyTitle.setTextColor(!isNrLte ? WHITE : MUTED);
        optNrOnlyTitle.setText((!isNrLte ? "[×] " : "[ ] ") + "Yalnızca 5G (SA Only)");
    }

    private void refreshStatus() {
        if (busy) return;
        setBusy(true, "OKUNUYOR...");
        ShizukuController.queryStateAsync(this, result -> {
            setBusy(false, null);
            renderResult(result);
        });
    }

    private void onToggleClicked() {
        if (busy) return;
        if (shizukuState != ShizukuController.State.OK) {
            handleShizukuAction();
            return;
        }
        NetworkMode next = currentMode.isFiveGLocked()
                ? NetworkMode.AUTO
                : Prefs.getTargetMode(this);
        applyMode(next);
    }

    private void applyMode(NetworkMode target) {
        setBusy(true, "UYGULANIYOR...");
        ShizukuController.setModeAsync(this, target, result -> {
            setBusy(false, null);
            renderResult(result);
            if (result.state == ShizukuController.State.OK) {
                Toast.makeText(this, result.mode.title + " aktif", Toast.LENGTH_SHORT).show();
            } else if (!result.message.isEmpty()) {
                Toast.makeText(this, result.message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void handleShizukuAction() {
        if (shizukuState == ShizukuController.State.NO_PERMISSION) {
            try {
                Shizuku.requestPermission(REQ_SHIZUKU);
            } catch (Throwable t) {
                Toast.makeText(this, "İzin penceresi açılamadı: " + t.getMessage(), Toast.LENGTH_LONG).show();
            }
            return;
        }
        Intent launch = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
        if (launch != null) {
            startActivity(launch);
        } else {
            Toast.makeText(this, "Shizuku yüklü değil", Toast.LENGTH_LONG).show();
        }
    }

    private void setBusy(boolean isBusy, String statusText) {
        busy = isBusy;
        toggleButton.setEnabled(!isBusy);
        toggleButton.setAlpha(isBusy ? 0.5f : 1f);
        if (isBusy && statusText != null) {
            toggleButton.setText(statusText);
        } else {
            updateToggleButtonLabel();
        }
    }

    private void renderResult(ShizukuController.StatusResult r) {
        shizukuState = r.state;
        currentMode = r.mode;

        if (r.state == ShizukuController.State.OK) {
            shizukuCard.setVisibility(View.GONE);
            statusPill.setText("SHIZUKU: OK");
            statusPill.setTextColor(WHITE);
            statusPill.setBackground(box(BLACK, WHITE, 1, 4));

            modeTitle.setText(r.mode.title);
            String simLabel = r.slot >= 0 ? ("SIM " + (r.slot + 1) + " · Slot " + r.slot) : "SIM";
            modeSub.setText("Anlık ağ: " + r.liveRadio + " · " + simLabel);
            rawLine.setText((r.rawAllowed.isEmpty() ? "-" : r.rawAllowed)
                    + (r.prefCode.isEmpty() ? "" : "  [pref=" + r.prefCode + "]"));

            heroCard.setBackground(box(BLACK, WHITE, r.mode.isFiveGLocked() ? 2 : 1, 4));
        } else if (r.state == ShizukuController.State.NO_PERMISSION) {
            statusPill.setText("İZİN YOK");
            statusPill.setTextColor(BLACK);
            statusPill.setBackground(box(WHITE, WHITE, 1, 4));

            shizukuCard.setVisibility(View.VISIBLE);
            shizukuInfo.setText("Shizuku çalışıyor ancak bu uygulamaya henüz izin verilmedi.");
            shizukuActionBtn.setText("SHIZUKU İZNİ VER");

            modeTitle.setText(r.mode != NetworkMode.UNKNOWN ? r.mode.title : "İzin Bekleniyor");
            modeSub.setText("Devam etmek için Shizuku iznini onayla.");
            rawLine.setText("");
            heroCard.setBackground(box(BLACK, DIM_BORDER, 1, 4));
        } else {
            statusPill.setText(r.state == ShizukuController.State.SHIZUKU_NOT_RUNNING ? "KAPALI" : "HATA");
            statusPill.setTextColor(MUTED);
            statusPill.setBackground(box(BLACK, DIM_BORDER, 1, 4));

            shizukuCard.setVisibility(View.VISIBLE);
            shizukuInfo.setText(r.state == ShizukuController.State.SHIZUKU_NOT_RUNNING
                    ? "Shizuku servisi çalışmıyor. Shizuku uygulamasından Kablosuz veya USB Hata Ayıklama ile başlat."
                    : r.message);
            shizukuActionBtn.setText("SHIZUKU'YU AÇ");

            modeTitle.setText(r.mode != NetworkMode.UNKNOWN ? r.mode.title : "Bağlantı Yok");
            modeSub.setText(r.message);
            rawLine.setText("");
            heroCard.setBackground(box(BLACK, DIM_BORDER, 1, 4));
        }
        updateToggleButtonLabel();
    }

    private void updateToggleButtonLabel() {
        if (shizukuState == ShizukuController.State.NO_PERMISSION) {
            toggleButton.setText("SHIZUKU İZNİ VER");
            toggleButton.setBackground(box(WHITE, WHITE, 1, 4));
            toggleButton.setTextColor(BLACK);
            return;
        }
        if (shizukuState != ShizukuController.State.OK) {
            toggleButton.setText("SHIZUKU'YU AÇ");
            toggleButton.setBackground(box(BLACK, WHITE, 1, 4));
            toggleButton.setTextColor(WHITE);
            return;
        }
        if (currentMode.isFiveGLocked()) {
            toggleButton.setText("OTOMATİK MODA DÖN (2G–5G)");
            toggleButton.setBackground(box(BLACK, WHITE, 1, 4));
            toggleButton.setTextColor(WHITE);
        } else {
            NetworkMode target = Prefs.getTargetMode(this);
            toggleButton.setText(target.shortLabel.toUpperCase(java.util.Locale.forLanguageTag("tr")) + " MODUNU AÇ");
            toggleButton.setBackground(box(WHITE, WHITE, 1, 4));
            toggleButton.setTextColor(BLACK);
        }
    }

    private GradientDrawable box(int fill, int stroke, int strokeDp, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) {
            d.setStroke(dp(strokeDp), stroke);
        }
        return d;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
