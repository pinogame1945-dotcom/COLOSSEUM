package com.colosseum.arena;
import android.app.Activity;
import android.view.WindowManager;
final class CaptureSettings {
 static boolean allowed(Activity a){return a.getSharedPreferences("capture_settings",0).getBoolean("allow_capture",false);}
 static void apply(Activity a){if(allowed(a))a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);else a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);}
 static void set(Activity a,boolean allow){a.getSharedPreferences("capture_settings",0).edit().putBoolean("allow_capture",allow).apply();apply(a);}
}
