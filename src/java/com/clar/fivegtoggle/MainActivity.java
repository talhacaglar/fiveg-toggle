package com.clar.fivegtoggle;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {

    private static final int REQ_SHIZUKU = 1001;

    private static final int BLACK = Color.BLACK;
    private static final int SURFACE = Color.parseColor("#0A0A0A");
    private static final int SURFACE_SEL = Color.parseColor("#121212");
    private static final int WHITE = Color.WHITE;
    private static final int MUTED = Color.parseColor("#9A9A9A");
    private static final int DIM_TEXT = Color.parseColor("#444444");
    private static final int SUBTLE_BORDER = Color.parseColor("#2B2B2B");
    private static final int RIPPLE = Color.parseColor("#33FFFFFF");
    private static final int RIPPLE_DARK = Color.parseColor("#22000000");

    private TextView statusPill;
    private RadioDialView dialView;
    private TextView[] bandCells = new TextView[4];
    private TextView valRadio;
    private TextView valSim;
    private TextView rawLine;
    private TextView toggleButton;
    private LinearLayout shizukuCard;
    private TextView shizukuInfo;
    private TextView shizukuActionBtn;
    private LinearLayout optNrLte;
    private LinearLayout optNrOnly;
    private TextView optNrLteTitle;
    private TextView optNrOnlyTitle;
    private TextView optNrLteDesc;
    private TextView optNrOnlyDesc;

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
        root.setPadding(dp(18), dp(18), dp(18), dp(24));
        scroll.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = insets.getSystemWindowInsetTop();
            int bottom = insets.getSystemWindowInsetBottom();
            v.setPadding(dp(18), top + dp(14), dp(18), bottom + dp(24));
            return insets;
        });

        // 1. Top bar
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleWrap = new LinearLayout(this);
        titleWrap.setOrientation(LinearLayout.VERTICAL);
        TextView appTitle = new TextView(this);
        appTitle.setText("5G MODU");
        appTitle.setTextColor(WHITE);
        appTitle.setTextSize(20);
        appTitle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        appTitle.setLetterSpacing(0.08f);
        titleWrap.addView(appTitle);

        TextView appSub = new TextView(this);
        appSub.setText("RF BAND KONTROLÜ");
        appSub.setTextColor(MUTED);
        appSub.setTextSize(10);
        appSub.setTypeface(Typeface.MONOSPACE);
        appSub.setLetterSpacing(0.14f);
        titleWrap.addView(appSub);

        header.addView(titleWrap, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        statusPill = new TextView(this);
        statusPill.setText("● BEKLİYOR");
        statusPill.setTextColor(WHITE);
        statusPill.setTextSize(10);
        statusPill.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        statusPill.setLetterSpacing(0.06f);
        statusPill.setPadding(dp(10), dp(7), dp(10), dp(7));
        statusPill.setBackground(box(BLACK, SUBTLE_BORDER, 1, 8));
        header.addView(statusPill);

        TextView refreshBtn = new TextView(this);
        refreshBtn.setText("↻");
        refreshBtn.setTextColor(WHITE);
        refreshBtn.setTextSize(18);
        refreshBtn.setGravity(Gravity.CENTER);
        refreshBtn.setBackground(rippleBox(BLACK, WHITE, 1, 8, RIPPLE));
        LinearLayout.LayoutParams refLp = new LinearLayout.LayoutParams(dp(38), dp(36));
        refLp.leftMargin = dp(8);
        refreshBtn.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            refreshStatus();
        });
        header.addView(refreshBtn, refLp);

        root.addView(header);

        // 2. Shizuku alert banner (only visible when needed)
        shizukuCard = new LinearLayout(this);
        shizukuCard.setOrientation(LinearLayout.VERTICAL);
        shizukuCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        shizukuCard.setBackground(box(SURFACE, WHITE, 1.5f, 12));
        shizukuCard.setVisibility(View.GONE);

        shizukuInfo = new TextView(this);
        shizukuInfo.setTextColor(WHITE);
        shizukuInfo.setTextSize(13);
        shizukuInfo.setLineSpacing(dp(2), 1f);
        shizukuCard.addView(shizukuInfo);

        shizukuActionBtn = new TextView(this);
        shizukuActionBtn.setTextColor(BLACK);
        shizukuActionBtn.setTextSize(12);
        shizukuActionBtn.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        shizukuActionBtn.setLetterSpacing(0.08f);
        shizukuActionBtn.setGravity(Gravity.CENTER);
        shizukuActionBtn.setPadding(dp(14), dp(12), dp(14), dp(12));
        shizukuActionBtn.setBackground(rippleBox(WHITE, WHITE, 1, 8, RIPPLE_DARK));
        LinearLayout.LayoutParams sBtnLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sBtnLp.topMargin = dp(12);
        shizukuActionBtn.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK);
            handleShizukuAction();
        });
        shizukuCard.addView(shizukuActionBtn, sBtnLp);

        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        scLp.topMargin = dp(14);
        root.addView(shizukuCard, scLp);

        // 3. Main RF Instrument Frame (Dial + Band Matrix + Action)
        LinearLayout heroFrame = new LinearLayout(this);
        heroFrame.setOrientation(LinearLayout.VERTICAL);
        heroFrame.setGravity(Gravity.CENTER_HORIZONTAL);
        heroFrame.setPadding(dp(16), dp(20), dp(16), dp(16));
        heroFrame.setBackground(box(SURFACE, WHITE, 1.5f, 14));

        dialView = new RadioDialView(this);
        dialView.setContentDescription("5G modunu aç veya kapat");
        dialView.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK);
            onToggleClicked();
        });
        heroFrame.addView(dialView, new LinearLayout.LayoutParams(dp(204), dp(204)));

        // Band matrix label
        TextView bandHeading = new TextView(this);
        bandHeading.setText("İZİN VERİLEN ŞEBEKE BANTLARI");
        bandHeading.setTextColor(MUTED);
        bandHeading.setTextSize(10);
        bandHeading.setTypeface(Typeface.MONOSPACE);
        bandHeading.setLetterSpacing(0.14f);
        LinearLayout.LayoutParams bhLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bhLp.topMargin = dp(16);
        heroFrame.addView(bandHeading, bhLp);

        // 4-Band Matrix: 2G | 3G | 4.5G | 5G
        LinearLayout bandRow = new LinearLayout(this);
        bandRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] bandNames = {"2G", "3G", "4.5G", "5G"};
        for (int i = 0; i < 4; i++) {
            TextView cell = new TextView(this);
            cell.setText(bandNames[i]);
            cell.setGravity(Gravity.CENTER);
            cell.setTextSize(13);
            cell.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            cell.setPadding(0, dp(10), 0, dp(10));
            cell.setBackground(box(BLACK, SUBTLE_BORDER, 1, 8));
            cell.setTextColor(DIM_TEXT);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) cLp.leftMargin = dp(8);
            bandRow.addView(cell, cLp);
            bandCells[i] = cell;
        }
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        brLp.topMargin = dp(10);
        heroFrame.addView(bandRow, brLp);

        // Primary toggle CTA
        toggleButton = new TextView(this);
        toggleButton.setText("5G + 4.5G MODUNU AÇ");
        toggleButton.setTextColor(BLACK);
        toggleButton.setTextSize(13);
        toggleButton.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        toggleButton.setLetterSpacing(0.08f);
        toggleButton.setGravity(Gravity.CENTER);
        toggleButton.setPadding(dp(16), dp(14), dp(16), dp(14));
        toggleButton.setBackground(rippleBox(WHITE, WHITE, 1, 10, RIPPLE_DARK));
        toggleButton.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK);
            onToggleClicked();
        });
        LinearLayout.LayoutParams tbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tbLp.topMargin = dp(16);
        heroFrame.addView(toggleButton, tbLp);

        LinearLayout.LayoutParams hfLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hfLp.topMargin = dp(16);
        root.addView(heroFrame, hfLp);

        // 4. 2-Column Live Telemetry Strip
        LinearLayout telemetry = new LinearLayout(this);
        telemetry.setOrientation(LinearLayout.HORIZONTAL);
        telemetry.setBackground(box(BLACK, WHITE, 1, 12));
        telemetry.setPadding(dp(14), dp(12), dp(14), dp(12));

        LinearLayout colLeft = buildTelemetryCol("ANLIK BAĞLANTI");
        valRadio = (TextView) colLeft.getChildAt(1);
        telemetry.addView(colLeft, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        View vDiv = new View(this);
        vDiv.setBackgroundColor(SUBTLE_BORDER);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(dp(1), LinearLayout.LayoutParams.MATCH_PARENT);
        divLp.leftMargin = dp(12);
        divLp.rightMargin = dp(12);
        telemetry.addView(vDiv, divLp);

        LinearLayout colRight = buildTelemetryCol("AKTİF HAT");
        valSim = (TextView) colRight.getChildAt(1);
        telemetry.addView(colRight, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout.LayoutParams telLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        telLp.topMargin = dp(12);
        root.addView(telemetry, telLp);

        // 5. Side-by-side Target 5G Mode Selector
        TextView targetHeading = new TextView(this);
        targetHeading.setText("HEDEF 5G MODU");
        targetHeading.setTextColor(MUTED);
        targetHeading.setTextSize(10);
        targetHeading.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        targetHeading.setLetterSpacing(0.14f);
        LinearLayout.LayoutParams thLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        thLp.topMargin = dp(18);
        thLp.leftMargin = dp(2);
        root.addView(targetHeading, thLp);

        LinearLayout optRow = new LinearLayout(this);
        optRow.setOrientation(LinearLayout.HORIZONTAL);

        optNrLte = buildModeCard("5G + 4.5G", "Önerilen · NSA/SA\n2G/3G kapalı, VoLTE");
        optNrLteTitle = (TextView) optNrLte.getChildAt(0);
        optNrLteDesc = (TextView) optNrLte.getChildAt(1);
        optNrLte.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            selectTargetMode(NetworkMode.NR_LTE);
        });
        optRow.addView(optNrLte, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        optNrOnly = buildModeCard("SADECE 5G", "Yalnız 5G SA\nNSA ağda sinyal kesilir");
        optNrOnlyTitle = (TextView) optNrOnly.getChildAt(0);
        optNrOnlyDesc = (TextView) optNrOnly.getChildAt(1);
        optNrOnly.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            selectTargetMode(NetworkMode.NR_ONLY);
        });
        LinearLayout.LayoutParams o2Lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        o2Lp.leftMargin = dp(10);
        optRow.addView(optNrOnly, o2Lp);

        LinearLayout.LayoutParams orLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        orLp.topMargin = dp(8);
        root.addView(optRow, orLp);

        // 6. Compact technical readout & shortcuts footer
        rawLine = new TextView(this);
        rawLine.setText("MODEM: —");
        rawLine.setTextColor(MUTED);
        rawLine.setTextSize(10);
        rawLine.setTypeface(Typeface.MONOSPACE);
        rawLine.setPadding(dp(12), dp(10), dp(12), dp(10));
        rawLine.setBackground(box(BLACK, SUBTLE_BORDER, 1, 10));
        LinearLayout.LayoutParams rlLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlLp.topMargin = dp(12);
        root.addView(rawLine, rlLp);

        TextView shortcutNote = new TextView(this);
        shortcutNote.setText("Hızlı Ayarlar kutucuğu · Ana ekran widget'ı");
        shortcutNote.setTextColor(Color.parseColor("#666666"));
        shortcutNote.setTextSize(11);
        shortcutNote.setTypeface(Typeface.MONOSPACE);
        shortcutNote.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams snLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        snLp.topMargin = dp(14);
        root.addView(shortcutNote, snLp);

        setContentView(scroll);
    }

    private LinearLayout buildTelemetryCol(String label) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        TextView tvLabel = new TextView(this);
        tvLabel.setText(label);
        tvLabel.setTextColor(MUTED);
        tvLabel.setTextSize(9);
        tvLabel.setTypeface(Typeface.MONOSPACE);
        tvLabel.setLetterSpacing(0.12f);
        col.addView(tvLabel);

        TextView tvVal = new TextView(this);
        tvVal.setText("—");
        tvVal.setTextColor(WHITE);
        tvVal.setTextSize(13);
        tvVal.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        LinearLayout.LayoutParams vLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        vLp.topMargin = dp(4);
        col.addView(tvVal, vLp);

        return col;
    }

    private LinearLayout buildModeCard(String title, String desc) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        card.setBackground(rippleBox(BLACK, SUBTLE_BORDER, 1, 12, RIPPLE));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextColor(WHITE);
        tvTitle.setTextSize(13);
        tvTitle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        card.addView(tvTitle);

        TextView tvDesc = new TextView(this);
        tvDesc.setText(desc);
        tvDesc.setTextColor(MUTED);
        tvDesc.setTextSize(11);
        tvDesc.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dLp.topMargin = dp(6);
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

        optNrLte.setBackground(rippleBox(isNrLte ? SURFACE_SEL : BLACK,
                isNrLte ? WHITE : SUBTLE_BORDER, isNrLte ? 1.8f : 1f, 12, RIPPLE));
        optNrLteTitle.setTextColor(isNrLte ? WHITE : MUTED);
        optNrLteTitle.setText((isNrLte ? "■ " : "□ ") + "5G + 4.5G");
        optNrLteDesc.setTextColor(isNrLte ? Color.parseColor("#CCCCCC") : Color.parseColor("#666666"));

        optNrOnly.setBackground(rippleBox(!isNrLte ? SURFACE_SEL : BLACK,
                !isNrLte ? WHITE : SUBTLE_BORDER, !isNrLte ? 1.8f : 1f, 12, RIPPLE));
        optNrOnlyTitle.setTextColor(!isNrLte ? WHITE : MUTED);
        optNrOnlyTitle.setText((!isNrLte ? "■ " : "□ ") + "SADECE 5G");
        optNrOnlyDesc.setTextColor(!isNrLte ? Color.parseColor("#CCCCCC") : Color.parseColor("#666666"));
    }

    private void updateBandMatrix(NetworkMode mode, boolean connected) {
        boolean[] active = new boolean[4]; // 2G, 3G, 4.5G, 5G
        if (connected) {
            if (mode == NetworkMode.AUTO) {
                active[0] = active[1] = active[2] = active[3] = true;
            } else if (mode == NetworkMode.NR_LTE) {
                active[2] = active[3] = true;
            } else if (mode == NetworkMode.NR_ONLY) {
                active[3] = true;
            }
        }
        for (int i = 0; i < 4; i++) {
            TextView cell = bandCells[i];
            if (active[i]) {
                cell.setBackground(box(WHITE, WHITE, 1, 8));
                cell.setTextColor(BLACK);
            } else {
                cell.setBackground(box(BLACK, SUBTLE_BORDER, 1, 8));
                cell.setTextColor(DIM_TEXT);
            }
        }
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
        dialView.setState(currentMode, shizukuState == ShizukuController.State.OK, isBusy);
        toggleButton.setEnabled(!isBusy);
        toggleButton.setAlpha(isBusy ? 0.55f : 1f);
        if (isBusy && statusText != null) {
            toggleButton.setText(statusText);
        } else {
            updateToggleButtonLabel();
        }
    }

    private void renderResult(ShizukuController.StatusResult r) {
        shizukuState = r.state;
        currentMode = r.mode;
        boolean ok = (r.state == ShizukuController.State.OK);

        dialView.setState(r.mode, ok, false);
        updateBandMatrix(r.mode, ok);

        if (ok) {
            shizukuCard.setVisibility(View.GONE);
            statusPill.setText("● SHIZUKU");
            statusPill.setTextColor(WHITE);
            statusPill.setBackground(box(BLACK, WHITE, 1, 8));

            valRadio.setText(r.liveRadio.isEmpty() ? "—" : r.liveRadio);
            valSim.setText(r.slot >= 0 ? ("SIM " + (r.slot + 1) + " · S" + r.slot) : "—");
            rawLine.setText("MODEM: " + (r.rawAllowed.isEmpty() ? "—" : r.rawAllowed)
                    + (r.prefCode.isEmpty() ? "" : "  [" + r.prefCode + "]"));
        } else if (r.state == ShizukuController.State.NO_PERMISSION) {
            statusPill.setText("○ İZİN YOK");
            statusPill.setTextColor(BLACK);
            statusPill.setBackground(box(WHITE, WHITE, 1, 8));

            shizukuCard.setVisibility(View.VISIBLE);
            shizukuInfo.setText("Shizuku çalışıyor ama bu uygulamaya henüz izin verilmedi.");
            shizukuActionBtn.setText("SHIZUKU İZNİ VER");

            valRadio.setText("İzin gerekli");
            valSim.setText("—");
            rawLine.setText("MODEM: Shizuku izni bekleniyor");
        } else {
            statusPill.setText(r.state == ShizukuController.State.SHIZUKU_NOT_RUNNING ? "○ KAPALI" : "! HATA");
            statusPill.setTextColor(MUTED);
            statusPill.setBackground(box(BLACK, SUBTLE_BORDER, 1, 8));

            shizukuCard.setVisibility(View.VISIBLE);
            shizukuInfo.setText(r.state == ShizukuController.State.SHIZUKU_NOT_RUNNING
                    ? "Shizuku servisi çalışmıyor. Kablosuz veya USB Hata Ayıklama ile başlat."
                    : r.message);
            shizukuActionBtn.setText("SHIZUKU'YU AÇ");

            valRadio.setText("Bağlantı yok");
            valSim.setText("—");
            rawLine.setText("MODEM: " + r.message);
        }
        updateToggleButtonLabel();
    }

    private void updateToggleButtonLabel() {
        if (shizukuState == ShizukuController.State.NO_PERMISSION) {
            toggleButton.setText("SHIZUKU İZNİ VER");
            toggleButton.setBackground(rippleBox(WHITE, WHITE, 1, 10, RIPPLE_DARK));
            toggleButton.setTextColor(BLACK);
            return;
        }
        if (shizukuState != ShizukuController.State.OK) {
            toggleButton.setText("SHIZUKU'YU AÇ");
            toggleButton.setBackground(rippleBox(BLACK, WHITE, 1.2f, 10, RIPPLE));
            toggleButton.setTextColor(WHITE);
            return;
        }
        if (currentMode.isFiveGLocked()) {
            toggleButton.setText("OTOMATİK MODA DÖN (2G–5G)");
            toggleButton.setBackground(rippleBox(BLACK, WHITE, 1.4f, 10, RIPPLE));
            toggleButton.setTextColor(WHITE);
        } else {
            NetworkMode target = Prefs.getTargetMode(this);
            toggleButton.setText(target.shortLabel.toUpperCase(Locale.forLanguageTag("tr")) + " MODUNU AÇ");
            toggleButton.setBackground(rippleBox(WHITE, WHITE, 1, 10, RIPPLE_DARK));
            toggleButton.setTextColor(BLACK);
        }
    }

    private GradientDrawable box(int fill, int stroke, float strokeDp, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0f) {
            d.setStroke(Math.max(1, Math.round(strokeDp * getResources().getDisplayMetrics().density)), stroke);
        }
        return d;
    }

    private Drawable rippleBox(int fill, int stroke, float strokeDp, int radiusDp, int rippleColor) {
        GradientDrawable content = box(fill, stroke, strokeDp, radiusDp);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, null);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
