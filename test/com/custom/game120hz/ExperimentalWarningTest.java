package com.custom.game120hz;

import static org.junit.Assert.*;

import android.app.Application;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowBuild;

/** Home says "experimental" on every other brand, whatever else it shows, and never on Xiaomi. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 35, qualifiers = "w400dp-h890dp-xxhdpi")
public class ExperimentalWarningTest {
    private Application app;
    private ActivityController<HomeActivity> c;

    @Before public void setUp() {
        app = RuntimeEnvironment.getApplication();
        FpsApplier.setOnboarded(app);
    }

    @After public void close() { if (c != null) c.pause().stop().destroy(); }

    private boolean warned(String maker, String shot) throws Exception {
        ShadowBuild.setManufacturer(maker);
        ShadowBuild.setBrand(maker);
        c = Robolectric.buildActivity(HomeActivity.class, new Intent()).setup();
        ScreensTest.shoot(c.get(), shot);
        boolean on = ScreensTest.find(c.get().getWindow().getDecorView(), app.getString(R.string.brand_experimental_title)) != null;
        c.pause().stop().destroy();
        c = null;
        return on;
    }

    @Test public void shownOnOtherBrands() throws Exception {
        for (String m : new String[]{"samsung", "vivo", "Google", "Nothing", "motorola", "HONOR", "HUAWEI", "TECNO", "INFINIX"})
            assertTrue(m, warned(m, "experimental-" + m.toLowerCase(java.util.Locale.ROOT)));
    }

    @Test public void notShownOnXiaomi() throws Exception {
        PackageInfo p = new PackageInfo();
        p.packageName = "com.miui.powerkeeper";
        p.applicationInfo = new ApplicationInfo();
        p.applicationInfo.packageName = p.packageName;
        Shadows.shadowOf(app.getPackageManager()).installPackage(p);
        assertFalse(warned("Xiaomi", "experimental-xiaomi"));
    }
}
