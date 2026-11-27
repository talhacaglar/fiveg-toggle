package com.clar.fivegtoggle;

import android.content.Context;
import android.content.SharedPreferences;

public final class Prefs {
    private static final String NAME = "fiveg_toggle_prefs";
    private static final String KEY_TARGET_MODE = "target_mode";
    private static final String KEY_LAST_MODE = "last_mode";
    private static final String KEY_LAST_SLOT = "last_slot";

    private Prefs() {
    }

    private static SharedPreferences sp(Context context) {
        return context.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static NetworkMode getTargetMode(Context context) {
        String val = sp(context).getString(KEY_TARGET_MODE, NetworkMode.NR_LTE.name());
        if (NetworkMode.NR_ONLY.name().equals(val)) {
            return NetworkMode.NR_ONLY;
        }
        return NetworkMode.NR_LTE;
    }

    public static void setTargetMode(Context context, NetworkMode mode) {
        if (mode == NetworkMode.NR_LTE || mode == NetworkMode.NR_ONLY) {
            sp(context).edit().putString(KEY_TARGET_MODE, mode.name()).apply();
        }
    }

    public static NetworkMode getLastMode(Context context) {
        String val = sp(context).getString(KEY_LAST_MODE, NetworkMode.UNKNOWN.name());
        try {
            return NetworkMode.valueOf(val);
        } catch (IllegalArgumentException e) {
            return NetworkMode.UNKNOWN;
        }
    }

    public static void setLastMode(Context context, NetworkMode mode) {
        sp(context).edit().putString(KEY_LAST_MODE, mode.name()).apply();
    }

    public static int getLastSlot(Context context) {
        return sp(context).getInt(KEY_LAST_SLOT, -1);
    }

    public static void setLastSlot(Context context, int slot) {
        sp(context).edit().putInt(KEY_LAST_SLOT, slot).apply();
    }
}
