package com.sangeetyantra.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

public class WidgetActionReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        String action = intent.getAction();
        SharedPreferences p = WidgetHelper.prefs(context);

        if (WidgetHelper.ACTION_TOGGLE_ALARM.equals(action)) {
            String alarmId = intent.getStringExtra("alarmId");
            int idx = intent.getIntExtra("alarmIndex", 0);
            boolean next = !p.getBoolean("alarmEnabled", true);
            try {
                JSONArray arr = new JSONArray(p.getString("alarmsList", "[]"));
                if (idx >= 0 && idx < arr.length()) {
                    JSONObject a = arr.getJSONObject(idx);
                    if (alarmId == null || alarmId.isEmpty()) alarmId = a.optString("id", "alm-1");
                    next = !a.optBoolean("enabled", true);
                    a.put("enabled", next);
                    p.edit().putString("alarmsList", arr.toString()).apply();
                }
            } catch (Exception ignored) {}
            if (alarmId == null || alarmId.isEmpty()) alarmId = p.getString("alarmId", "alm-1");
            p.edit()
                    .putBoolean("alarmEnabled", next)
                    .putString("pendingAlarmId", alarmId)
                    .putBoolean("pendingAlarmVal", next)
                    .apply();
            WidgetHelper.updateAllWidgets(context);
            if (MainActivity.activeInstance != null) {
                MainActivity.activeInstance.dispatchWidgetCmd("toggleAlarm", alarmId);
            }
        } else if (WidgetHelper.ACTION_PREV_RADIO.equals(action) || WidgetHelper.ACTION_NEXT_RADIO.equals(action)
                || WidgetHelper.ACTION_PREV_NP.equals(action) || WidgetHelper.ACTION_NEXT_NP.equals(action)) {
            int dir = (WidgetHelper.ACTION_PREV_RADIO.equals(action) || WidgetHelper.ACTION_PREV_NP.equals(action)) ? -1 : 1;
            if (MainActivity.activeInstance != null) {
                String cmd = (WidgetHelper.ACTION_PREV_RADIO.equals(action) || WidgetHelper.ACTION_NEXT_RADIO.equals(action))
                        ? (dir < 0 ? "prevRadio" : "nextRadio")
                        : (dir < 0 ? "prevTrack" : "nextTrack");
                MainActivity.activeInstance.dispatchWidgetCmd(cmd, "");
            } else {
                stepBackgroundRadio(context, p, dir);
            }
        } else if (WidgetHelper.ACTION_TOGGLE_RADIO.equals(action) || WidgetHelper.ACTION_TOGGLE_NP.equals(action)) {
            if (MainActivity.activeInstance != null) {
                String cmd = WidgetHelper.ACTION_TOGGLE_RADIO.equals(action) ? "toggleRadio" : "togglePlayPause";
                MainActivity.activeInstance.dispatchWidgetCmd(cmd, p.getString("radioId", "rk"));
            } else {
                boolean nextPlay = !p.getBoolean("radioPlaying", false);
                String url = p.getString("radioUrl", "https://radio-broadcast.ekantipur.com/stream");
                p.edit().putBoolean("radioPlaying", nextPlay).putBoolean("isPlaying", nextPlay).apply();
                WidgetHelper.updateAllWidgets(context);
                Intent svc = new Intent(context, RadioWidgetService.class);
                if (nextPlay) {
                    svc.setAction("PLAY");
                    svc.putExtra("url", url);
                    context.startService(svc);
                } else {
                    svc.setAction("STOP");
                    context.startService(svc);
                }
            }
        }
    }

    private void stepBackgroundRadio(Context context, SharedPreferences p, int dir) {
        try {
            String raw = p.getString("radioList", "[]");
            JSONArray arr = new JSONArray(raw);
            if (arr.length() == 0) return;
            String curId = p.getString("radioId", "rk");
            int curIdx = 0;
            for (int i = 0; i < arr.length(); i++) {
                if (curId.equals(arr.getJSONObject(i).optString("id"))) { curIdx = i; break; }
            }
            int nextIdx = (curIdx + dir + arr.length()) % arr.length();
            JSONObject st = arr.getJSONObject(nextIdx);
            String id = st.optString("id", "rk");
            String name = st.optString("name", "Radio Kantipur");
            String freq = st.optString("freq", "Live");
            String url = st.optString("url", "");
            p.edit()
                    .putString("radioId", id)
                    .putString("radioName", name)
                    .putString("radioFreq", freq)
                    .putString("radioUrl", url)
                    .putString("nowPlayingTitle", name)
                    .putString("nowPlayingSub", freq)
                    .putBoolean("radioPlaying", true)
                    .putBoolean("isPlaying", true)
                    .apply();
            WidgetHelper.updateAllWidgets(context);
            if (!url.isEmpty()) {
                Intent svc = new Intent(context, RadioWidgetService.class);
                svc.setAction("PLAY");
                svc.putExtra("url", url);
                context.startService(svc);
            }
        } catch (Exception ignored) {}
    }
}
