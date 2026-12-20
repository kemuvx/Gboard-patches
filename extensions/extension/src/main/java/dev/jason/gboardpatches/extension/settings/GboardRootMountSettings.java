package dev.jason.gboardpatches.extension.settings;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;

/** Keeps Patches settings reachable when the installed manifest belongs to stock Gboard. */
public final class GboardRootMountSettings {
    private static final String SETTINGS_CLASS =
            "dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsActivity";
    private static final String HOST_CLASS =
            "com.google.android.libraries.inputmethod.featuresplit.debugactivity.FeatureSplitDebugActivity";
    private static final String OPEN_PATCHES = "dev.jason.gboardpatches.action.OPEN_PATCHES";
    private static final String FEATURE_PREFIX = "dev.jason.gboardpatches.feature.";

    private static String archivePath;
    private static Bundle archiveMarkers;

    private GboardRootMountSettings() {
    }

    /** Called before the stock preference initializer resolves an intent. */
    public static void routeSettingsIntent(Context context, Intent intent) {
        if (context == null || intent == null) {
            return;
        }
        ComponentName component = intent.getComponent();
        if (component == null || !SETTINGS_CLASS.equals(component.getClassName())
                || !context.getPackageName().equals(component.getPackageName())) {
            return;
        }
        PackageManager manager = context.getPackageManager();
        try {
            manager.getActivityInfo(component, 0);
            return;
        } catch (PackageManager.NameNotFoundException ignored) {
            // A root mount leaves newly declared activities out of PackageManager.
        }
        ComponentName host = new ComponentName(context, HOST_CLASS);
        try {
            if (!manager.getActivityInfo(host, 0).exported) {
                intent.setComponent(host).setAction(OPEN_PATCHES);
            }
        } catch (PackageManager.NameNotFoundException ignored) {
            Log.w("GboardPatches", "Private settings host is unavailable");
        }
    }

    public static Intent settingsIntent(Context context) {
        Intent intent = new Intent(Intent.ACTION_MAIN).setClassName(context, SETTINGS_CLASS);
        routeSettingsIntent(context, intent);
        return intent;
    }

    public static Intent restartIntent(Context context) {
        Intent destination = settingsIntent(context);
        return Intent.makeRestartActivityTask(destination.getComponent())
                .setAction(destination.getAction());
    }

    /** The stock component factory loads the requested screen using the private host's registration. */
    public static String activityClass(String className, Intent intent) {
        if (HOST_CLASS.equals(className) && intent != null
                && OPEN_PATCHES.equals(intent.getAction())) {
            return SETTINGS_CLASS;
        }
        return className;
    }

    /** Installed metadata works normally for standard installations; inspect the mounted archive otherwise. */
    public static Bundle featureMetadata(PackageManager manager, ApplicationInfo info) {
        Bundle installed = info.metaData;
        if (installed != null) {
            for (String key : installed.keySet()) {
                if (key.startsWith(FEATURE_PREFIX)) {
                    return installed;
                }
            }
        }
        if (info.sourceDir == null) {
            return installed;
        }
        synchronized (GboardRootMountSettings.class) {
            if (!info.sourceDir.equals(archivePath)) {
                PackageInfo archive = manager.getPackageArchiveInfo(
                        info.sourceDir, PackageManager.GET_META_DATA);
                if (archive == null || archive.applicationInfo == null
                        || !info.packageName.equals(archive.packageName)) {
                    return installed;
                }
                archiveMarkers = archive.applicationInfo.metaData;
                archivePath = info.sourceDir;
            }
            return archiveMarkers == null ? installed : archiveMarkers;
        }
    }
}
