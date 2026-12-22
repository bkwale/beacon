package org.techsanctum.beacon;

import static org.junit.Assert.*;
import android.content.Context;
import android.net.Uri;
import android.os.SystemClock;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class BeaconLaunchTest {
    @Test
    public void installedWrapper() throws Exception {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals("org.techsanctum.beacon", app.getPackageName());
        assertEquals(MainActivity.class.getName(),
            app.getPackageManager().getLaunchIntentForPackage(app.getPackageName())
                .getComponent().getClassName());
        String url;
        try (Scanner config = new Scanner(app.getAssets().open("capacitor.config.json"), "UTF-8")) {
            url = new JSONObject(config.useDelimiter("\\A").next()).getJSONObject("server").getString("url");
        }
        assertEquals("https", Uri.parse(url).getScheme());
        assertNotNull(Uri.parse(url).getHost());

        // Only contact a server when the operator explicitly supplies the expected origin.
        String expected = InstrumentationRegistry.getArguments().getString("beaconOrigin");
        if (expected == null) return;
        assertEquals(expected, url);
        AtomicBoolean ready = new AtomicBoolean();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            long deadline = SystemClock.elapsedRealtime() + 45000;
            while (!ready.get() && SystemClock.elapsedRealtime() < deadline) {
                scenario.onActivity(activity -> activity.getBridge().getWebView().evaluateJavascript(
                    "location.origin === " + JSONObject.quote(expected)
                    + " && !!document.querySelector('#app') && !!document.querySelector('#gate')"
                    + " && window.Capacitor.isNativePlatform()",
                    result -> ready.set("true".equals(result))));
                SystemClock.sleep(500);
            }
            assertTrue("Beacon session gate and native bridge did not load at the expected origin", ready.get());
        }
    }
}
