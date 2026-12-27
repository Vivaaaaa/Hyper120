package com.custom.game120hz;

import static org.junit.Assert.*;

import android.app.Application;
import android.content.Context;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowBuild;

/** The debloater may never break a phone or delete something Restore can't bring back. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class DebloatTest {
    private Application app;

    @Before public void setUp() {
        app = RuntimeEnvironment.getApplication();
        brand("Xiaomi");
    }

    private static void brand(String b) {
        ShadowBuild.setManufacturer(b);
        ShadowBuild.setBrand(b);
    }

    private static String pkgs(String... p) {
        StringBuilder sb = new StringBuilder();
        for (String x : p) sb.append("package:").append(x).append('\n');
        return sb.toString();
    }

    private static String status(String installed, String system, String use) {
        return "@ALL\n" + installed + "@INST\n" + installed + "@DIS\n@SYS\n" + system + "@USE\n" + use + "@END\n";
    }

    private static final String HOME = "HOME:com.miui.home\nDIALER:com.android.contacts\nSMS:\nBROWSER:com.android.chrome\n"
        + "HOME:com.miui.home/.launcher.Launcher\nIME:com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME\nA11Y:null\n";

    private List<Debloat.Pkg> read(String out) {
        List<Debloat.Pkg> l = Debloat.catalog(app);
        assertTrue(Debloat.applyStatus(l, out));
        return l;
    }

    private static Debloat.Pkg get(List<Debloat.Pkg> l, String pkg) {
        for (Debloat.Pkg p : l) if (p.pkg.equals(pkg)) return p;
        throw new AssertionError("not listed: " + pkg);
    }

    @Test public void onlyBuiltInAppsCanBeRemoved() {
        String all = pkgs("com.xiaomi.midrop", "com.miui.notes");
        List<Debloat.Pkg> l = read(status(all, pkgs("com.miui.notes"), HOME));
        assertTrue(Debloat.canUninstall(get(l, "com.miui.notes")));
        assertFalse("installed from a store: removing it can't be undone", Debloat.canUninstall(get(l, "com.xiaomi.midrop")));
        assertTrue(Debloat.canDisable(get(l, "com.xiaomi.midrop")));
    }

    @Test public void appsInUseAreLocked() {
        String all = pkgs("com.miui.home", "com.mi.android.globallauncher", "com.mi.globalbrowser", "com.miui.notes");
        String use = HOME.replace("com.android.chrome", "com.mi.globalbrowser").replace("A11Y:null", "A11Y:com.x.y/.A:com.miui.notes/.Reader");
        List<Debloat.Pkg> l = read(status(all, all, use));
        for (String p : new String[]{"com.miui.home", "com.mi.globalbrowser", "com.miui.notes"}) {
            assertFalse(p, Debloat.canDisable(get(l, p)));
            assertFalse(p, Debloat.canUninstall(get(l, p)));
        }
        assertTrue("the launcher that isn't used", Debloat.canDisable(get(l, "com.mi.android.globallauncher")));
    }

    @Test public void launchersStayLockedWhenThePhoneWontSay() {
        String all = pkgs("com.miui.home", "com.mi.android.globallauncher");
        List<Debloat.Pkg> l = read(status(all, all, "HOME:\nHOME:No activity found\nIME:null\nA11Y:null\n"));
        assertFalse(Debloat.canDisable(get(l, "com.miui.home")));
        assertFalse(Debloat.canDisable(get(l, "com.mi.android.globallauncher")));
    }

    @Test public void bootloopAppsAreNeverTouched() {
        String all = pkgs("com.miui.securitycenter", "com.xiaomi.finddevice");
        for (List<Debloat.Pkg> l : new List[]{Debloat.catalog(app), read(status(all, all, HOME))}) {
            assertFalse(Debloat.canDisable(get(l, "com.miui.securitycenter")));
            assertFalse(Debloat.canDisable(get(l, "com.xiaomi.finddevice")));
        }
    }

    @Test public void incompleteAnswerChangesNothing() {
        String all = pkgs("com.miui.notes"), full = status(all, all, HOME);
        for (String bad : new String[]{"", "@ALL\n", full.replace("@END", ""), status("", "", HOME)}) {
            List<Debloat.Pkg> l = Debloat.catalog(app);
            assertFalse(Debloat.applyStatus(l, bad));
            for (Debloat.Pkg p : l) assertFalse(Debloat.canUninstall(p));
        }
    }

    @Test public void otherBrandsOnlySeeAppsThatAreTheSameEverywhere() {
        assertTrue(Debloat.catalog(app).size() > 30);
        for (String b : new String[]{"samsung", "OnePlus", "OPPO", "realme", "vivo", "Google", "Nothing", "motorola", "HONOR", "HUAWEI", "TECNO", "INFINIX", "ZTE"}) {
            brand(b);
            List<Debloat.Pkg> l = Debloat.catalog(app);
            assertFalse(b, l.isEmpty());
            for (Debloat.Pkg p : l) assertTrue(b + " " + p.pkg, p.pkg.startsWith("com.facebook."));
        }
    }

    @Test public void importedListCantReachAnythingElse() throws Exception {
        String all = pkgs("com.android.systemui", "com.miui.notes", "com.xiaomi.midrop", "com.miui.powerkeeper", "com.miui.home", "com.miui.securitycenter", Shell.SHIZUKU_PKG);
        List<Debloat.Pkg> l = read(status(all, all.replace("package:com.xiaomi.midrop\n", ""), HOME));
        JSONArray a = new JSONArray();
        for (String p : new String[]{"com.android.systemui", "com.miui.notes", "com.xiaomi.midrop", "com.miui.powerkeeper", "com.miui.home",
            "com.miui.securitycenter", Shell.SHIZUKU_PKG, app.getPackageName(), "com.miui.player", "x; reboot"})
            a.put(new JSONObject().put("pkg", p).put("state", "removed"));
        a.put("junk");
        List<String> names = new ArrayList<>();
        assertEquals("pm disable-user --user 0 com.xiaomi.midrop; pm uninstall -k --user 0 com.miui.notes; ", Debloat.importScript(l, a, names));
        assertEquals(2, names.size());
    }
}
