package com.clar.fivegtoggle;

import android.content.Context;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class NetworkModeUserService extends INetworkModeService.Stub {

    public NetworkModeUserService() {
    }

    public NetworkModeUserService(Context context) {
    }

    @Override
    public void destroy() {
        System.exit(0);
    }

    @Override
    public int detectActiveSlot() {
        try {
            String isub = runCommand("dumpsys", "isub");
            int defaultSubId = extractFirstInt(isub, "defaultDataSubId=(\\d+)");
            if (defaultSubId <= 0) {
                defaultSubId = extractFirstInt(isub, "defaultVoiceSubId=(\\d+)");
            }
            if (defaultSubId > 0) {
                Pattern p = Pattern.compile("SubscriptionInfoInternal:\\s*id=" + defaultSubId + "\\b[^\\n]*\\bsimSlotIndex=(\\d+)");
                Matcher m = p.matcher(isub);
                if (m.find()) {
                    return Integer.parseInt(m.group(1));
                }
            }
            Pattern anySlot = Pattern.compile("SubscriptionInfoInternal:[^\\n]*\\bsimSlotIndex=(\\d+)");
            Matcher mAny = anySlot.matcher(isub);
            if (mAny.find()) {
                return Integer.parseInt(mAny.group(1));
            }
        } catch (Throwable ignored) {
        }

        for (int slot = 0; slot <= 2; slot++) {
            String out = getAllowedNetworkTypes(slot);
            if (NetworkMode.parseAllowedString(out) != NetworkMode.UNKNOWN) {
                return slot;
            }
        }
        return -1;
    }

    @Override
    public String getAllowedNetworkTypes(int slot) {
        if (slot >= 0) {
            return runCommand("cmd", "phone", "get-allowed-network-types-for-users", "-s", String.valueOf(slot)).trim();
        }
        return runCommand("cmd", "phone", "get-allowed-network-types-for-users").trim();
    }

    @Override
    public String setAllowedNetworkTypes(int slot, String bitmask) {
        if (bitmask == null || !bitmask.matches("[01]{1,32}")) {
            return "ERR:Invalid bitmask";
        }
        String out;
        if (slot >= 0) {
            out = runCommand("cmd", "phone", "set-allowed-network-types-for-users", "-s", String.valueOf(slot), bitmask).trim();
        } else {
            out = runCommand("cmd", "phone", "set-allowed-network-types-for-users", bitmask).trim();
        }
        if (out.contains("completed")) {
            return "OK";
        }
        return "ERR:" + out;
    }

    @Override
    public String getStatusInfo(int slot) {
        int s = slot >= 0 ? slot : detectActiveSlot();
        String allowed = getAllowedNetworkTypes(s);
        String pref = s >= 0
                ? runCommand("settings", "get", "global", "preferred_network_mode" + s).trim()
                : runCommand("settings", "get", "global", "preferred_network_mode").trim();
        String netProp = runCommand("getprop", "gsm.network.type").trim();
        String disp = "";
        if (s >= 0) {
            String script = "dumpsys telephony.registry | awk '/Phone Id=" + s + "/{f=1} f && /mTelephonyDisplayInfo=/{print; exit}'";
            disp = runCommand("/system/bin/sh", "-c", script).trim();
        }
        return s + "\n" + sanitizeLine(allowed) + "\n" + sanitizeLine(pref) + "\n" + sanitizeLine(netProp) + "\n" + sanitizeLine(disp);
    }

    private static String sanitizeLine(String value) {
        if (value == null) return "";
        return value.replace('\r', ' ').replace('\n', ' ').trim();
    }

    private static int extractFirstInt(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        if (m.find()) {
            try {
                return Integer.parseInt(m.group(1));
            } catch (NumberFormatException ignored) {
            }
        }
        return -1;
    }

    private static String runCommand(String... command) {
        Process process = null;
        try {
            ProcessBuilder pb = new ProcessBuilder(command);
            pb.redirectErrorStream(true);
            process = pb.start();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (sb.length() > 0) sb.append('\n');
                    sb.append(line);
                }
            }
            process.waitFor(5, TimeUnit.SECONDS);
            return sb.toString();
        } catch (Throwable t) {
            return "ERR:" + t.getMessage();
        } finally {
            if (process != null) {
                process.destroy();
            }
        }
    }
}
