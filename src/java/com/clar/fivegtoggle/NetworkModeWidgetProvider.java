package com.clar.fivegtoggle;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.widget.RemoteViews;
import android.widget.Toast;

public class NetworkModeWidgetProvider extends AppWidgetProvider {

    public static final String ACTION_WIDGET_TOGGLE = "com.clar.fivegtoggle.ACTION_WIDGET_TOGGLE";

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        NetworkMode mode = Prefs.getLastMode(context);
        for (int id : appWidgetIds) {
            appWidgetManager.updateAppWidget(id, buildViews(context, mode, false));
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (!ACTION_WIDGET_TOGGLE.equals(intent.getAction())) {
            return;
        }
        final Context appCtx = context.getApplicationContext();
        updateAllInternal(appCtx, Prefs.getLastMode(appCtx), true);

        final PendingResult pending = goAsync();
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            try {
                ShizukuController.StatusResult res = ShizukuController.toggleSync(appCtx);
                main.post(() -> {
                    if (res.state == ShizukuController.State.OK) {
                        updateAllInternal(appCtx, res.mode, false);
                        Toast.makeText(appCtx, res.mode.title, Toast.LENGTH_SHORT).show();
                    } else {
                        updateAllInternal(appCtx, Prefs.getLastMode(appCtx), false);
                        Toast.makeText(appCtx, res.message, Toast.LENGTH_LONG).show();
                    }
                });
            } finally {
                pending.finish();
            }
        }).start();
    }

    public static void updateAll(Context context) {
        updateAllInternal(context.getApplicationContext(), Prefs.getLastMode(context), false);
    }

    private static void updateAllInternal(Context context, NetworkMode mode, boolean busy) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(context, NetworkModeWidgetProvider.class));
        if (ids == null || ids.length == 0) return;
        RemoteViews views = buildViews(context, mode, busy);
        for (int id : ids) {
            mgr.updateAppWidget(id, views);
        }
    }

    private static RemoteViews buildViews(Context context, NetworkMode mode, boolean busy) {
        RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.widget_toggle);
        Intent intent = new Intent(context, NetworkModeWidgetProvider.class);
        intent.setAction(ACTION_WIDGET_TOGGLE);
        PendingIntent pi = PendingIntent.getBroadcast(
                context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.widget_root, pi);

        if (busy) {
            rv.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.bg_widget_off);
            rv.setTextViewText(R.id.widget_badge, "...");
            rv.setTextColor(R.id.widget_badge, Color.parseColor("#E6EDF3"));
            rv.setTextViewText(R.id.widget_label, "Geçiliyor");
            rv.setTextColor(R.id.widget_label, Color.parseColor("#94A3B8"));
        } else if (mode == NetworkMode.NR_LTE) {
            rv.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.bg_widget_on);
            rv.setTextViewText(R.id.widget_badge, "5G");
            rv.setTextColor(R.id.widget_badge, Color.parseColor("#34D399"));
            rv.setTextViewText(R.id.widget_label, "5G + 4.5G");
            rv.setTextColor(R.id.widget_label, Color.parseColor("#D1FAE5"));
        } else if (mode == NetworkMode.NR_ONLY) {
            rv.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.bg_widget_sa);
            rv.setTextViewText(R.id.widget_badge, "5G SA");
            rv.setTextColor(R.id.widget_badge, Color.parseColor("#FBBF24"));
            rv.setTextViewText(R.id.widget_label, "Sadece 5G");
            rv.setTextColor(R.id.widget_label, Color.parseColor("#FEF3C7"));
        } else {
            rv.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.bg_widget_off);
            rv.setTextViewText(R.id.widget_badge, "2G–5G");
            rv.setTextColor(R.id.widget_badge, Color.parseColor("#E6EDF3"));
            rv.setTextViewText(R.id.widget_label, "Otomatik");
            rv.setTextColor(R.id.widget_label, Color.parseColor("#94A3B8"));
        }
        return rv;
    }
}
