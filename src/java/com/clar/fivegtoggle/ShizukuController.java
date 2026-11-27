package com.clar.fivegtoggle;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.service.quicksettings.TileService;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import rikka.shizuku.Shizuku;

public final class ShizukuController {

    public enum State {
        OK,
        SHIZUKU_NOT_RUNNING,
        NO_PERMISSION,
        ERROR
    }

    public static final class StatusResult {
        public final State state;
        public final int slot;
        public final NetworkMode mode;
        public final String rawAllowed;
        public final String prefCode;
        public final String liveRadio;
        public final String message;

        public StatusResult(State state, int slot, NetworkMode mode, String rawAllowed,
                            String prefCode, String liveRadio, String message) {
            this.state = state;
            this.slot = slot;
            this.mode = mode;
            this.rawAllowed = rawAllowed;
            this.prefCode = prefCode;
            this.liveRadio = liveRadio;
            this.message = message;
        }
    }

    public interface Callback {
        void onResult(StatusResult result);
    }

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Object LOCK = new Object();

    private static volatile INetworkModeService service;
    private static volatile CountDownLatch bindLatch;
    private static volatile boolean deadListenerAdded = false;

    private static final Shizuku.OnBinderDeadListener DEAD_LISTENER = () -> {
        synchronized (LOCK) {
            service = null;
        }
    };

    private static final ServiceConnection SERVICE_CONN = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            synchronized (LOCK) {
                if (binder != null && binder.pingBinder()) {
                    service = INetworkModeService.Stub.asInterface(binder);
                }
                if (bindLatch != null) {
                    bindLatch.countDown();
                }
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            synchronized (LOCK) {
                service = null;
            }
        }
    };

    private ShizukuController() {
    }

    public static void queryStateAsync(Context context, Callback callback) {
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            StatusResult result = queryStateSync(appCtx);
            MAIN.post(() -> callback.onResult(result));
        });
    }

    public static void setModeAsync(Context context, NetworkMode target, Callback callback) {
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            StatusResult result = setModeSync(appCtx, target);
            MAIN.post(() -> callback.onResult(result));
        });
    }

    public static void toggleAsync(Context context, Callback callback) {
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            StatusResult result = toggleSync(appCtx);
            MAIN.post(() -> callback.onResult(result));
        });
    }

    public static StatusResult queryStateSync(Context appCtx) {
        StatusResult pre = ensureServiceReady(appCtx);
        if (pre != null) return pre;
        return readLiveStatus(appCtx, null);
    }

    public static StatusResult setModeSync(Context appCtx, NetworkMode target) {
        if (target == null || target.bitmask.isEmpty()) {
            return new StatusResult(State.ERROR, -1, NetworkMode.UNKNOWN, "", "", "", "Geçersiz hedef mod");
        }
        StatusResult pre = ensureServiceReady(appCtx);
        if (pre != null) return pre;

        try {
            INetworkModeService svc = service;
            int slot = svc.detectActiveSlot();
            if (slot < 0) {
                return new StatusResult(State.ERROR, -1, NetworkMode.UNKNOWN, "", "", "", "Aktif SIM kart bulunamadı");
            }
            String res = svc.setAllowedNetworkTypes(slot, target.bitmask);
            if (!"OK".equals(res)) {
                return new StatusResult(State.ERROR, slot, NetworkMode.UNKNOWN, "", "", "", "Modem reddetti: " + res);
            }
            try {
                Thread.sleep(600);
            } catch (InterruptedException ignored) {
            }
            StatusResult after = readLiveStatus(appCtx, target.title + " aktif edildi");
            notifySurfaces(appCtx);
            return after;
        } catch (Throwable t) {
            resetService();
            return new StatusResult(State.ERROR, -1, NetworkMode.UNKNOWN, "", "", "", "Hata: " + t.getMessage());
        }
    }

    public static StatusResult toggleSync(Context appCtx) {
        StatusResult current = queryStateSync(appCtx);
        if (current.state != State.OK) {
            return current;
        }
        NetworkMode next = current.mode.isFiveGLocked()
                ? NetworkMode.AUTO
                : Prefs.getTargetMode(appCtx);
        return setModeSync(appCtx, next);
    }

    private static StatusResult readLiveStatus(Context appCtx, String successMessage) {
        try {
            INetworkModeService svc = service;
            int slot = svc.detectActiveSlot();
            if (slot < 0) {
                return new StatusResult(State.ERROR, -1, NetworkMode.UNKNOWN, "", "", "", "Aktif SIM kart bulunamadı");
            }
            String rawInfo = svc.getStatusInfo(slot);
            String[] lines = rawInfo.split("\n", -1);
            String allowed = lines.length > 1 ? lines[1] : "";
            String pref = lines.length > 2 ? lines[2] : "";
            String netProp = lines.length > 3 ? lines[3] : "";
            String disp = lines.length > 4 ? lines[4] : "";

            NetworkMode mode = NetworkMode.parseAllowedString(allowed);
            String liveRadio = formatLiveRadio(slot, netProp, disp);

            Prefs.setLastSlot(appCtx, slot);
            if (mode != NetworkMode.UNKNOWN) {
                Prefs.setLastMode(appCtx, mode);
            }
            return new StatusResult(State.OK, slot, mode, allowed, pref, liveRadio, successMessage != null ? successMessage : "");
        } catch (Throwable t) {
            resetService();
            return new StatusResult(State.ERROR, -1, NetworkMode.UNKNOWN, "", "", "", "Durum okunamadı: " + t.getMessage());
        }
    }

    private static StatusResult ensureServiceReady(Context appCtx) {
        if (!deadListenerAdded) {
            deadListenerAdded = true;
            try {
                Shizuku.addBinderDeadListener(DEAD_LISTENER);
            } catch (Throwable ignored) {
            }
        }

        if (!waitForShizukuBinder(2200)) {
            return new StatusResult(State.SHIZUKU_NOT_RUNNING, Prefs.getLastSlot(appCtx),
                    Prefs.getLastMode(appCtx), "", "", "", "Shizuku servisi çalışmıyor");
        }

        try {
            if (Shizuku.isPreV11()) {
                return new StatusResult(State.ERROR, -1, NetworkMode.UNKNOWN, "", "", "", "Shizuku sürümü çok eski");
            }
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                return new StatusResult(State.NO_PERMISSION, Prefs.getLastSlot(appCtx),
                        Prefs.getLastMode(appCtx), "", "", "", "Shizuku izni gerekli");
            }
        } catch (Throwable t) {
            return new StatusResult(State.SHIZUKU_NOT_RUNNING, Prefs.getLastSlot(appCtx),
                    Prefs.getLastMode(appCtx), "", "", "", "Shizuku bağlantı hatası");
        }

        INetworkModeService existing = service;
        if (existing != null && existing.asBinder().isBinderAlive()) {
            return null;
        }

        CountDownLatch latch = new CountDownLatch(1);
        synchronized (LOCK) {
            bindLatch = latch;
        }

        Shizuku.UserServiceArgs args = new Shizuku.UserServiceArgs(
                new ComponentName(appCtx.getPackageName(), NetworkModeUserService.class.getName()))
                .daemon(false)
                .processNameSuffix("shizuku_modem")
                .debuggable(false)
                .version(1);

        try {
            Shizuku.bindUserService(args, SERVICE_CONN);
            latch.await(4500, TimeUnit.MILLISECONDS);
        } catch (Throwable t) {
            return new StatusResult(State.ERROR, -1, NetworkMode.UNKNOWN, "", "", "", "Servis bağlanamadı: " + t.getMessage());
        }

        INetworkModeService bound = service;
        if (bound == null || !bound.asBinder().isBinderAlive()) {
            return new StatusResult(State.ERROR, -1, NetworkMode.UNKNOWN, "", "", "", "Shizuku servisi yanıt vermedi");
        }
        return null;
    }

    private static boolean waitForShizukuBinder(long timeoutMs) {
        try {
            if (Shizuku.pingBinder()) {
                return true;
            }
        } catch (Throwable ignored) {
        }
        CountDownLatch latch = new CountDownLatch(1);
        Shizuku.OnBinderReceivedListener listener = latch::countDown;
        try {
            Shizuku.addBinderReceivedListenerSticky(listener);
            latch.await(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (Throwable ignored) {
        } finally {
            try {
                Shizuku.removeBinderReceivedListener(listener);
            } catch (Throwable ignored) {
            }
        }
        try {
            return Shizuku.pingBinder();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void resetService() {
        synchronized (LOCK) {
            service = null;
        }
    }

    private static String formatLiveRadio(int slot, String netProp, String disp) {
        String overrideNet = extractMatch(disp, "overrideNetwork=([A-Z0-9_]+)");
        String baseNet = extractMatch(disp, "network=([A-Z0-9_]+)");

        if ("NR_NSA".equals(overrideNet) || "NR_NSA_MMWAVE".equals(overrideNet)) {
            return "5G NSA (LTE çapalı)";
        }
        if ("NR_ADVANCED".equals(overrideNet)) {
            return "5G+ (NR Advanced)";
        }
        if ("NR".equals(baseNet)) {
            return "5G SA";
        }
        if ("LTE_CA".equals(overrideNet) || "LTE_ADV_PRO".equals(overrideNet)) {
            return "4.5G (LTE+)";
        }
        if ("LTE".equals(baseNet)) {
            return "4.5G (LTE)";
        }
        if (baseNet != null && !baseNet.isEmpty() && !"UNKNOWN".equals(baseNet)) {
            return baseNet;
        }
        if (netProp != null && !netProp.isEmpty()) {
            String[] parts = netProp.split(",");
            if (slot >= 0 && slot < parts.length && !parts[slot].trim().isEmpty()) {
                String p = parts[slot].trim();
                return "Unknown".equalsIgnoreCase(p) ? "Aranıyor / Sinyal Yok" : p;
            }
        }
        return "Aranıyor";
    }

    private static String extractMatch(String text, String regex) {
        if (text == null || text.isEmpty()) return null;
        Matcher m = Pattern.compile(regex).matcher(text);
        return m.find() ? m.group(1) : null;
    }

    public static void notifySurfaces(Context appCtx) {
        NetworkModeWidgetProvider.updateAll(appCtx);
        try {
            TileService.requestListeningState(appCtx, new ComponentName(appCtx, NetworkModeTileService.class));
        } catch (Throwable ignored) {
        }
    }
}
