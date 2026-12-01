package com.sangeetyantra.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

public class WidgetHelper {
    public static final String PREFS = "sy_widget_state";
    public static final String ACTION_TOGGLE_RADIO = "com.sangeetyantra.ACTION_TOGGLE_RADIO";
    public static final String ACTION_PREV_RADIO = "com.sangeetyantra.ACTION_PREV_RADIO";
    public static final String ACTION_NEXT_RADIO = "com.sangeetyantra.ACTION_NEXT_RADIO";
    public static final String ACTION_TOGGLE_ALARM = "com.sangeetyantra.ACTION_TOGGLE_ALARM";
    public static final String ACTION_TOGGLE_NP = "com.sangeetyantra.ACTION_TOGGLE_NP";
    public static final String ACTION_PREV_NP = "com.sangeetyantra.ACTION_PREV_NP";
    public static final String ACTION_NEXT_NP = "com.sangeetyantra.ACTION_NEXT_NP";

    public static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static void saveFromJson(Context ctx, String json) {
        try {
            JSONObject o = new JSONObject(json);
            SharedPreferences.Editor ed = prefs(ctx).edit()
                    .putString("radioId", o.optString("radioId", "rk"))
                    .putString("radioName", o.optString("radioName", "Radio Kantipur"))
                    .putString("radioFreq", o.optString("radioFreq", "96.1 MHz"))
                    .putString("radioUrl", o.optString("radioUrl", "https://radio-broadcast.ekantipur.com/stream"))
                    .putBoolean("radioPlaying", o.optBoolean("radioPlaying", false))
                    .putString("nowPlayingTitle", o.optString("nowPlayingTitle", "Sangeet Yantra"))
                    .putString("nowPlayingSub", o.optString("nowPlayingSub", "Tap to play"))
                    .putBoolean("isPlaying", o.optBoolean("isPlaying", false))
                    .putString("alarmId", o.optString("alarmId", "alm-1"))
                    .putString("alarmTime", o.optString("alarmTime", "06:00"))
                    .putString("alarmLabel", o.optString("alarmLabel", "Morning News"))
                    .putBoolean("alarmEnabled", o.optBoolean("alarmEnabled", true))
                    .putString("sleepText", o.optString("sleepText", ""));
            if (o.has("radioList")) ed.putString("radioList", o.getJSONArray("radioList").toString());
            if (o.has("alarmsList")) ed.putString("alarmsList", o.getJSONArray("alarmsList").toString());
            ed.apply();
            updateAllWidgets(ctx);
        } catch (Exception ignored) {}
    }

    public static PendingIntent openAppIntent(Context ctx, String view, int reqCode) {
        Intent i = new Intent(ctx, MainActivity.class);
        i.putExtra("navigateView", view);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(ctx, reqCode, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static PendingIntent broadcastAction(Context ctx, String action, int reqCode) {
        Intent i = new Intent(ctx, WidgetActionReceiver.class);
        i.setAction(action);
        return PendingIntent.getBroadcast(ctx, reqCode, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void updateAllWidgets(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        SharedPreferences p = prefs(ctx);

        ComponentName cnRadio = new ComponentName(ctx, RadioWidgetProvider.class);
        int[] radioIds = mgr.getAppWidgetIds(cnRadio);
        if (radioIds != null && radioIds.length > 0) {
            boolean rPlay = p.getBoolean("radioPlaying", false);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_radio);
            rv.setTextViewText(R.id.w_radio_status, rPlay ? "RADIO • LIVE" : "RADIO • IDLE");
            rv.setTextViewText(R.id.w_radio_name, p.getString("radioName", "Radio Kantipur"));
            rv.setTextViewText(R.id.w_radio_freq, p.getString("radioFreq", "96.1 MHz"));
            rv.setImageViewResource(R.id.w_radio_play_btn, rPlay ? R.drawable.ic_w_pause : R.drawable.ic_w_play);
            rv.setOnClickPendingIntent(R.id.w_radio_root, openAppIntent(ctx, "radio", 10));
            rv.setOnClickPendingIntent(R.id.w_radio_play_btn, broadcastAction(ctx, ACTION_TOGGLE_RADIO, 11));
            rv.setOnClickPendingIntent(R.id.w_radio_prev_btn, broadcastAction(ctx, ACTION_PREV_RADIO, 12));
            rv.setOnClickPendingIntent(R.id.w_radio_next_btn, broadcastAction(ctx, ACTION_NEXT_RADIO, 13));
            mgr.updateAppWidget(radioIds, rv);
        }

        ComponentName cnAlarm = new ComponentName(ctx, AlarmWidgetProvider.class);
        int[] alarmIds = mgr.getAppWidgetIds(cnAlarm);
        if (alarmIds != null && alarmIds.length > 0) {
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_alarm);
            rv.setOnClickPendingIntent(R.id.w_alarm_root, openAppIntent(ctx, "timer", 20));
            try {
                JSONArray arr = new JSONArray(p.getString("alarmsList", "[]"));
                if (arr.length() == 0) {
                    JSONObject fallback = new JSONObject();
                    fallback.put("id", p.getString("alarmId", "alm-1"));
                    fallback.put("time", p.getString("alarmTime", "06:00"));
                    fallback.put("label", p.getString("alarmLabel", "Morning News"));
                    fallback.put("enabled", p.getBoolean("alarmEnabled", true));
                    arr.put(fallback);
                }
                int[] rowIds = { R.id.w_alarm_row_0, R.id.w_alarm_row_1, R.id.w_alarm_row_2 };
                int[] timeIds = { R.id.w_alarm_time_0, R.id.w_alarm_time_1, R.id.w_alarm_time_2 };
                int[] labelIds = { R.id.w_alarm_label_0, R.id.w_alarm_label_1, R.id.w_alarm_label_2 };
                int[] toggleIds = { R.id.w_alarm_toggle_0, R.id.w_alarm_toggle_1, R.id.w_alarm_toggle_2 };
                rv.setTextViewText(R.id.w_alarm_header, "ALARMS (" + arr.length() + ")");
                rv.setTextViewText(R.id.w_alarm_more, arr.length() > 3 ? "+" + (arr.length() - 3) + " more" : "");
                for (int i = 0; i < 3; i++) {
                    if (i < arr.length()) {
                        JSONObject a = arr.getJSONObject(i);
                        boolean on = a.optBoolean("enabled", true);
                        rv.setViewVisibility(rowIds[i], View.VISIBLE);
                        rv.setTextViewText(timeIds[i], a.optString("time", "06:00"));
                        rv.setTextViewText(labelIds[i], a.optString("label", "Alarm"));
                        rv.setTextViewText(toggleIds[i], on ? "ON" : "OFF");
                        rv.setInt(toggleIds[i], "setBackgroundResource", on ? R.drawable.widget_pill_on : R.drawable.widget_pill_off);
                        Intent act = new Intent(ctx, WidgetActionReceiver.class);
                        act.setAction(ACTION_TOGGLE_ALARM);
                        act.putExtra("alarmIndex", i);
                        act.putExtra("alarmId", a.optString("id", ""));
                        PendingIntent pi = PendingIntent.getBroadcast(ctx, 21 + i, act,
                                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                        rv.setOnClickPendingIntent(toggleIds[i], pi);
                    } else {
                        rv.setViewVisibility(rowIds[i], View.GONE);
                    }
                }
            } catch (Exception ignored) {}
            mgr.updateAppWidget(alarmIds, rv);
        }

        ComponentName cnNp = new ComponentName(ctx, NowPlayingWidgetProvider.class);
        int[] npIds = mgr.getAppWidgetIds(cnNp);
        if (npIds != null && npIds.length > 0) {
            boolean npPlay = p.getBoolean("isPlaying", false);
            String sleep = p.getString("sleepText", "");
            String sub = p.getString("nowPlayingSub", "Tap to play");
            if (!sleep.isEmpty()) sub = sub + " • Sleep " + sleep;
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_nowplaying);
            rv.setTextViewText(R.id.w_np_title, p.getString("nowPlayingTitle", "Sangeet Yantra"));
            rv.setTextViewText(R.id.w_np_sub, sub);
            rv.setImageViewResource(R.id.w_np_play_btn, npPlay ? R.drawable.ic_w_pause : R.drawable.ic_w_play);
            rv.setOnClickPendingIntent(R.id.w_np_root, openAppIntent(ctx, "radio", 30));
            rv.setOnClickPendingIntent(R.id.w_np_play_btn, broadcastAction(ctx, ACTION_TOGGLE_NP, 31));
            rv.setOnClickPendingIntent(R.id.w_np_prev_btn, broadcastAction(ctx, ACTION_PREV_NP, 32));
            rv.setOnClickPendingIntent(R.id.w_np_next_btn, broadcastAction(ctx, ACTION_NEXT_NP, 33));
            mgr.updateAppWidget(npIds, rv);
        }

        ComponentName cnSc = new ComponentName(ctx, ShortcutsWidgetProvider.class);
        int[] scIds = mgr.getAppWidgetIds(cnSc);
        if (scIds != null && scIds.length > 0) {
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_shortcuts);
            rv.setOnClickPendingIntent(R.id.w_sc_radio, openAppIntent(ctx, "radio", 40));
            rv.setOnClickPendingIntent(R.id.w_sc_timer, openAppIntent(ctx, "timer", 41));
            rv.setOnClickPendingIntent(R.id.w_sc_rec, openAppIntent(ctx, "recording", 42));
            rv.setOnClickPendingIntent(R.id.w_sc_yt, openAppIntent(ctx, "youtube", 43));
            mgr.updateAppWidget(scIds, rv);
        }
    }

    public static boolean pinWidget(Context ctx, String kind) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false;
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        if (!mgr.isRequestPinAppWidgetSupported()) return false;
        Class<?> cls = RadioWidgetProvider.class;
        if ("alarm".equals(kind)) cls = AlarmWidgetProvider.class;
        else if ("nowplaying".equals(kind)) cls = NowPlayingWidgetProvider.class;
        else if ("shortcuts".equals(kind)) cls = ShortcutsWidgetProvider.class;
        return mgr.requestPinAppWidget(new ComponentName(ctx, cls), null, null);
    }
}
