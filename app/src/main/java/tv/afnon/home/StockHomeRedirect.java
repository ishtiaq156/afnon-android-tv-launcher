package tv.afnon.home;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.view.accessibility.AccessibilityEvent;

/** Redirects the stock Google TV Home window while leaving the firmware launcher enabled. */
public final class StockHomeRedirect extends AccessibilityService {
    private static final String STOCK_HOME = "com.google.android.apps.tv.launcherx.home.HomeActivity";

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                || !STOCK_HOME.contentEquals(String.valueOf(event.getClassName()))) {
            return;
        }
        Intent home = new Intent(this, MainActivity.class);
        home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        startActivity(home);
    }

    @Override
    public void onInterrupt() {}
}
