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
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {

    private static final int REQ_SHIZUKU = 1001;

    private static final int BG_DARK = Color.parseColor("#0B0F14");
    private static final int CARD_BG = Color.parseColor("#131A23");
    private static final int CARD_BORDER = Color.parseColor("#223041");
    private static final int TEXT_PRIMARY = Color.parseColor("#EDF2F7");
    private static final int TEXT_SECONDARY = Color.parseColor("#94A3B8");
    private static final int ACCENT_GREEN = Color.parseColor("#10B981");
    private static final int ACCENT_GREEN_DARK = Color.parseColor("#0A3327");
    private static final int ACCENT_AMBER = Color.parseColor("#F59E0B");
    private static final int ACCENT_AMBER_DARK = Color.parseColor("#362508");
    private static final int ACCENT_RED = Color.parseColor("#EF4444");
    private static final int ACCENT_RED_DARK = Color.parseColor("#361518");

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
        scroll.setBackgroundColor(BG_DARK);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(20), dp(20), dp(28));
        scroll.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = insets.getSystemWindowInsetTop();
            int bottom = insets.getSystemWindowInsetBottom();
            v.setPadding(dp(20), top + dp(18), dp(20), bottom + dp(28));
            return insets;
        });

        // Header row
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView appTitle = new TextView(this);
        appTitle.setText("5G Modu");
        appTitle.setTextColor(TEXT_PRIMARY);
        appTitle.setTextSize(26);
        appTitle.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        header.addView(appTitle, titleLp);

        statusPill = new TextView(this);
        statusPill.setText("Kontrol ediliyor...");
        statusPill.setTextSize(12);
        statusPill.setTypeface(Typeface.DEFAULT_BOLD);
        statusPill.setPadding(dp(12), dp(6), dp(12), dp(6));
        header.addView(statusPill);

        TextView refreshBtn = new TextView(this);
        refreshBtn.setText("↻");
        refreshBtn.setTextColor(TEXT_PRIMARY);
        refreshBtn.setTextSize(20);
        refreshBtn.setGravity(Gravity.CENTER);
        refreshBtn.setBackground(rounded(CARD_BG, CARD_BORDER, 1, 14));
        LinearLayout.LayoutParams refLp = new LinearLayout.LayoutParams(dp(40), dp(40));
        refLp.leftMargin = dp(8);
        refreshBtn.setOnClickListener(v -> refreshStatus());
        header.addView(refreshBtn, refLp);

        root.addView(header);

        // Shizuku alert card (visible only when needed)
        shizukuCard = new LinearLayout(this);
        shizukuCard.setOrientation(LinearLayout.VERTICAL);
        shizukuCard.setPadding(dp(16), dp(16), dp(16), dp(16));
        shizukuCard.setBackground(rounded(ACCENT_RED_DARK, ACCENT_RED, 1, 18));
        shizukuCard.setVisibility(View.GONE);

        shizukuInfo = new TextView(this);
        shizukuInfo.setTextColor(TEXT_PRIMARY);
        shizukuInfo.setTextSize(14);
        shizukuCard.addView(shizukuInfo);

        shizukuActionBtn = new TextView(this);
        shizukuActionBtn.setTextColor(Color.WHITE);
        shizukuActionBtn.setTextSize(14);
        shizukuActionBtn.setTypeface(Typeface.DEFAULT_BOLD);
        shizukuActionBtn.setGravity(Gravity.CENTER);
        shizukuActionBtn.setPadding(dp(16), dp(12), dp(16), dp(12));
        shizukuActionBtn.setBackground(rounded(ACCENT_RED, ACCENT_RED, 0, 12));
        LinearLayout.LayoutParams sBtnLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sBtnLp.topMargin = dp(12);
        shizukuActionBtn.setOnClickListener(v -> handleShizukuAction());
        shizukuCard.addView(shizukuActionBtn, sBtnLp);

        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        scLp.topMargin = dp(16);
        root.addView(shizukuCard, scLp);

        // Hero card
        heroCard = new LinearLayout(this);
        heroCard.setOrientation(LinearLayout.VERTICAL);
        heroCard.setPadding(dp(20), dp(22), dp(20), dp(20));
        heroCard.setBackground(rounded(CARD_BG, CARD_BORDER, 1, 22));

        TextView labelCurrent = new TextView(this);
        labelCurrent.setText("AKTİF ŞEBEKE MODU");
        labelCurrent.setTextColor(TEXT_SECONDARY);
        labelCurrent.setTextSize(11);
        labelCurrent.setLetterSpacing(0.08f);
        labelCurrent.setTypeface(Typeface.DEFAULT_BOLD);
        heroCard.addView(labelCurrent);

        modeTitle = new TextView(this);
        modeTitle.setText("Okunuyor...");
        modeTitle.setTextColor(TEXT_PRIMARY);
        modeTitle.setTextSize(28);
        modeTitle.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams mtLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mtLp.topMargin = dp(6);
        heroCard.addView(modeTitle, mtLp);

        modeSub = new TextView(this);
        modeSub.setText("Modem durumu sorgulanıyor");
        modeSub.setTextColor(TEXT_SECONDARY);
        modeSub.setTextSize(14);
        LinearLayout.LayoutParams msLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        msLp.topMargin = dp(4);
        heroCard.addView(modeSub, msLp);

        rawLine = new TextView(this);
        rawLine.setTextColor(Color.parseColor("#64748B"));
        rawLine.setTextSize(11);
        rawLine.setTypeface(Typeface.MONOSPACE);
        LinearLayout.LayoutParams rlLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlLp.topMargin = dp(10);
        heroCard.addView(rawLine, rlLp);

        toggleButton = new TextView(this);
        toggleButton.setText("5G Modunu Aç");
        toggleButton.setTextColor(Color.WHITE);
        toggleButton.setTextSize(16);
        toggleButton.setTypeface(Typeface.DEFAULT_BOLD);
        toggleButton.setGravity(Gravity.CENTER);
        toggleButton.setPadding(dp(18), dp(16), dp(18), dp(16));
        toggleButton.setBackground(rounded(ACCENT_GREEN, ACCENT_GREEN, 0, 16));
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
        targetHeading.setText("AÇILDIĞINDA KULLANILACAK 5G MODU");
        targetHeading.setTextColor(TEXT_SECONDARY);
        targetHeading.setTextSize(11);
        targetHeading.setLetterSpacing(0.08f);
        targetHeading.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams thLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        thLp.topMargin = dp(24);
        thLp.leftMargin = dp(4);
        root.addView(targetHeading, thLp);

        optNrLte = buildOptionCard(
                "5G + 4.5G (Önerilen)",
                "5G NSA ve SA uyumlu. 2G/3G'ye düşmeyi engeller, sesli aramalar (VoLTE) sorunsuz çalışır.",
                true);
        optNrLteTitle = (TextView) optNrLte.getChildAt(0);
        optNrLte.setOnClickListener(v -> selectTargetMode(NetworkMode.NR_LTE));
        LinearLayout.LayoutParams o1Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        o1Lp.topMargin = dp(10);
        root.addView(optNrLte, o1Lp);

        optNrOnly = buildOptionCard(
                "Yalnızca 5G (SA Only)",
                "Sadece saf 5G SA kapsaması olan baz istasyonunda çeker. 5G NSA olan yerde sinyal tamamen gider.",
                false);
        optNrOnlyTitle = (TextView) optNrOnly.getChildAt(0);
        optNrOnly.setOnClickListener(v -> selectTargetMode(NetworkMode.NR_ONLY));
        LinearLayout.LayoutParams o2Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        o2Lp.topMargin = dp(10);
        root.addView(optNrOnly, o2Lp);

        // Quick access tip card
        LinearLayout tipCard = new LinearLayout(this);
        tipCard.setOrientation(LinearLayout.VERTICAL);
        tipCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        tipCard.setBackground(rounded(CARD_BG, CARD_BORDER, 1, 16));

        TextView tipTitle = new TextView(this);
        tipTitle.setText("Tek Tuş Kısayolları");
        tipTitle.setTextColor(TEXT_PRIMARY);
        tipTitle.setTextSize(14);
        tipTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tipCard.addView(tipTitle);

        TextView tipBody = new TextView(this);
        tipBody.setText("• Bildirim paneli (Hızlı Ayarlar) düzenle bölümünden \"5G Modu\" kutucuğunu ekleyebilirsin.\n"
                + "• Ana ekrana \"5G Modu\" widget'ı ekleyerek uygulamayı açmadan tek dokunuşla açıp kapatabilirsin.\n"
                + "• Kapatınca telefon orijinal 2G / 3G / 4.5G / 5G otomatik moduna döner.");
        tipBody.setTextColor(TEXT_SECONDARY);
        tipBody.setTextSize(13);
        tipBody.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams tipBodyLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tipBodyLp.topMargin = dp(6);
        tipCard.addView(tipBody, tipBodyLp);

        LinearLayout.LayoutParams tcLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tcLp.topMargin = dp(18);
        root.addView(tipCard, tcLp);

        setContentView(scroll);
    }

    private LinearLayout buildOptionCard(String title, String desc, boolean recommended) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(rounded(CARD_BG, CARD_BORDER, 1, 16));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextColor(TEXT_PRIMARY);
        tvTitle.setTextSize(15);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(tvTitle);

        TextView tvDesc = new TextView(this);
        tvDesc.setText(desc);
        tvDesc.setTextColor(TEXT_SECONDARY);
        tvDesc.setTextSize(13);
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
        optNrLte.setBackground(rounded(isNrLte ? ACCENT_GREEN_DARK : CARD_BG,
                isNrLte ? ACCENT_GREEN : CARD_BORDER, isNrLte ? 2 : 1, 16));
        optNrLteTitle.setText((isNrLte ? "● " : "○ ") + "5G + 4.5G (Önerilen)");

        optNrOnly.setBackground(rounded(!isNrLte ? ACCENT_AMBER_DARK : CARD_BG,
                !isNrLte ? ACCENT_AMBER : CARD_BORDER, !isNrLte ? 2 : 1, 16));
        optNrOnlyTitle.setText((!isNrLte ? "● " : "○ ") + "Yalnızca 5G (SA Only)");
    }

    private void refreshStatus() {
        if (busy) return;
        setBusy(true, "Okunuyor...");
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
        setBusy(true, target.title + " uygulanıyor...");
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
        toggleButton.setAlpha(isBusy ? 0.6f : 1f);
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
            statusPill.setText("Shizuku Aktif");
            statusPill.setTextColor(Color.parseColor("#6EE7B7"));
            statusPill.setBackground(rounded(ACCENT_GREEN_DARK, ACCENT_GREEN, 1, 999));

            modeTitle.setText(r.mode.title);
            String simLabel = r.slot >= 0 ? ("SIM " + (r.slot + 1) + " (Slot " + r.slot + ")") : "SIM";
            modeSub.setText("Anlık ağ: " + r.liveRadio + " · " + simLabel);
            rawLine.setText("Modem: " + (r.rawAllowed.isEmpty() ? "-" : r.rawAllowed)
                    + (r.prefCode.isEmpty() ? "" : "  [pref=" + r.prefCode + "]"));

            if (r.mode == NetworkMode.NR_LTE) {
                heroCard.setBackground(rounded(ACCENT_GREEN_DARK, ACCENT_GREEN, 2, 22));
            } else if (r.mode == NetworkMode.NR_ONLY) {
                heroCard.setBackground(rounded(ACCENT_AMBER_DARK, ACCENT_AMBER, 2, 22));
            } else {
                heroCard.setBackground(rounded(CARD_BG, CARD_BORDER, 1, 22));
            }
        } else if (r.state == ShizukuController.State.NO_PERMISSION) {
            statusPill.setText("İzin Gerekli");
            statusPill.setTextColor(Color.parseColor("#FDE68A"));
            statusPill.setBackground(rounded(ACCENT_AMBER_DARK, ACCENT_AMBER, 1, 999));

            shizukuCard.setVisibility(View.VISIBLE);
            shizukuCard.setBackground(rounded(ACCENT_AMBER_DARK, ACCENT_AMBER, 1, 18));
            shizukuInfo.setText("Shizuku çalışıyor ama bu uygulamaya henüz izin verilmedi.");
            shizukuActionBtn.setText("Shizuku İzni Ver");
            shizukuActionBtn.setBackground(rounded(ACCENT_AMBER, ACCENT_AMBER, 0, 12));
            shizukuActionBtn.setTextColor(Color.parseColor("#111827"));

            modeTitle.setText(r.mode != NetworkMode.UNKNOWN ? r.mode.title : "İzin Bekleniyor");
            modeSub.setText("Devam etmek için yukarıdan Shizuku iznini onayla.");
            rawLine.setText("");
            heroCard.setBackground(rounded(CARD_BG, CARD_BORDER, 1, 22));
        } else {
            statusPill.setText(r.state == ShizukuController.State.SHIZUKU_NOT_RUNNING ? "Shizuku Kapalı" : "Hata");
            statusPill.setTextColor(Color.parseColor("#FCA5A5"));
            statusPill.setBackground(rounded(ACCENT_RED_DARK, ACCENT_RED, 1, 999));

            shizukuCard.setVisibility(View.VISIBLE);
            shizukuCard.setBackground(rounded(ACCENT_RED_DARK, ACCENT_RED, 1, 18));
            shizukuInfo.setText(r.state == ShizukuController.State.SHIZUKU_NOT_RUNNING
                    ? "Shizuku servisi şu an çalışmıyor. Telefon yeniden başladıysa Shizuku uygulamasından Kablosuz Hata Ayıklama ile başlat."
                    : r.message);
            shizukuActionBtn.setText("Shizuku'yu Aç");
            shizukuActionBtn.setBackground(rounded(ACCENT_RED, ACCENT_RED, 0, 12));
            shizukuActionBtn.setTextColor(Color.WHITE);

            modeTitle.setText(r.mode != NetworkMode.UNKNOWN ? r.mode.title : "Bağlantı Yok");
            modeSub.setText(r.message);
            rawLine.setText("");
            heroCard.setBackground(rounded(CARD_BG, CARD_BORDER, 1, 22));
        }
        updateToggleButtonLabel();
    }

    private void updateToggleButtonLabel() {
        if (shizukuState == ShizukuController.State.NO_PERMISSION) {
            toggleButton.setText("Shizuku İzni Ver");
            toggleButton.setBackground(rounded(ACCENT_AMBER, ACCENT_AMBER, 0, 16));
            toggleButton.setTextColor(Color.parseColor("#111827"));
            return;
        }
        if (shizukuState != ShizukuController.State.OK) {
            toggleButton.setText("Shizuku'yu Aç");
            toggleButton.setBackground(rounded(CARD_BORDER, CARD_BORDER, 0, 16));
            toggleButton.setTextColor(TEXT_PRIMARY);
            return;
        }
        if (currentMode.isFiveGLocked()) {
            toggleButton.setText("Otomatik Moda Dön (2G / 3G / 4.5G / 5G)");
            toggleButton.setBackground(rounded(Color.parseColor("#1E293B"), Color.parseColor("#475569"), 1, 16));
            toggleButton.setTextColor(TEXT_PRIMARY);
        } else {
            NetworkMode target = Prefs.getTargetMode(this);
            toggleButton.setText(target.title + " Modunu Aç");
            int bg = target == NetworkMode.NR_ONLY ? ACCENT_AMBER : ACCENT_GREEN;
            toggleButton.setBackground(rounded(bg, bg, 0, 16));
            toggleButton.setTextColor(target == NetworkMode.NR_ONLY ? Color.parseColor("#111827") : Color.WHITE);
        }
    }

    private GradientDrawable rounded(int fill, int stroke, int strokeDp, int radiusDp) {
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
