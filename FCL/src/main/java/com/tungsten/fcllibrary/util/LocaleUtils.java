package com.tungsten.fcllibrary.util;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.LocaleList;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class LocaleUtils {

    /**
     * 0: Vietnamese (default)
     * 1: English
     */
    public static Locale VIETNAMESE = new Locale("vi", "VN");

    private static DateTimeFormatter dateTimeFormatter;

    public static boolean isChinese(Context context) {
        return false;
    }

    public static boolean isEnglish(Context context) {
        SharedPreferences sharedPreferences = context.getSharedPreferences("launcher", Context.MODE_PRIVATE);
        return sharedPreferences.getInt("lang", 0) == 1;
    }

    public static int getLanguage(Context context) {
        SharedPreferences sharedPreferences = context.getSharedPreferences("launcher", Context.MODE_PRIVATE);
        int lang = sharedPreferences.getInt("lang", 0);
        return lang == 1 ? 1 : 0;
    }

    public static Context setLanguage(Context context) {
        SharedPreferences sharedPreferences = context.getSharedPreferences("launcher", Context.MODE_PRIVATE);
        int lang = sharedPreferences.getInt("lang", 0);
        return updateResources(context, lang == 1 ? 1 : 0);
    }

    public static void changeLanguage(Context context, int lang) {
        SharedPreferences sharedPreferences = context.getSharedPreferences("launcher", Context.MODE_PRIVATE);
        @SuppressLint("CommitPrefEdits") SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putInt("lang", lang == 1 ? 1 : 0);
        editor.commit();
    }

    private static Context updateResources(Context context, int lang) {
        Locale locale = getLocale(lang);
        Configuration configuration = context.getResources().getConfiguration();
        configuration.setLocale(locale);
        configuration.setLocales(new LocaleList(locale));
        return context.createConfigurationContext(configuration);
    }

    public static Locale getLocale(int lang) {
        if (lang == 1) {
            return Locale.ENGLISH;
        }
        return VIETNAMESE;
    }

    public static Locale getSystemLocale() {
        return LocaleList.getDefault().get(0);
    }

    public static String formatDateTime(Context context, Instant instant) {
        return getDateTimeFormatter(context).format(instant);
    }

    public static DateTimeFormatter getDateTimeFormatter(Context context) {
        if (dateTimeFormatter == null) {
            @SuppressLint("DiscouragedApi") int resId = context.getResources().getIdentifier("world_time", "string", context.getPackageName());
            String time = "EEE, MMM d, yyyy HH:mm:ss";
            if (resId != 0) {
                time = context.getString(resId);
            }
            dateTimeFormatter = DateTimeFormatter.ofPattern(time).withZone(ZoneId.systemDefault());
        }
        return dateTimeFormatter;
    }

}