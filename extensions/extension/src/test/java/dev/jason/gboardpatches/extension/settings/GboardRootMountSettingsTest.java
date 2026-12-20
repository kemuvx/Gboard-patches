package dev.jason.gboardpatches.extension.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.os.Bundle;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

@RunWith(RobolectricTestRunner.class)
public final class GboardRootMountSettingsTest {
    private static final String SETTINGS =
            "dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsActivity";
    private static final String HOST =
            "com.google.android.libraries.inputmethod.featuresplit.debugactivity.FeatureSplitDebugActivity";
    private static final String OPEN_PATCHES = "dev.jason.gboardpatches.action.OPEN_PATCHES";

    @Test
    public void factorySubstitutesOnlyThePrivateHostForThePatchesAction() {
        Intent patches = new Intent(OPEN_PATCHES);
        assertEquals(SETTINGS, GboardRootMountSettings.activityClass(HOST, patches));
        assertEquals(HOST, GboardRootMountSettings.activityClass(HOST, new Intent(Intent.ACTION_MAIN)));
        assertEquals(HOST, GboardRootMountSettings.activityClass(HOST, null));
        assertEquals("another.Activity", GboardRootMountSettings.activityClass("another.Activity", patches));
    }

    @Test
    public void preferenceVisitorPreservesOtherPackagesAndActivities() {
        var context = RuntimeEnvironment.getApplication();
        Intent foreign = new Intent(Intent.ACTION_MAIN).setClassName("another.package", SETTINGS);
        Intent stock = new Intent(Intent.ACTION_MAIN).setClassName(context, HOST);
        GboardRootMountSettings.routeSettingsIntent(context, foreign);
        GboardRootMountSettings.routeSettingsIntent(context, stock);
        assertEquals("another.package", foreign.getComponent().getPackageName());
        assertEquals(SETTINGS, foreign.getComponent().getClassName());
        assertEquals(HOST, stock.getComponent().getClassName());
        assertEquals(Intent.ACTION_MAIN, stock.getAction());
    }

    @Test
    public void installedFeatureMarkersTakePrecedence() {
        ApplicationInfo info = new ApplicationInfo();
        info.metaData = new Bundle();
        info.metaData.putBoolean(GboardPatchesFeatureAvailability.FEATURE_CLIPBOARD_ENHANCEMENTS, true);
        assertSame(info.metaData, GboardRootMountSettings.featureMetadata(null, info));
    }
}
