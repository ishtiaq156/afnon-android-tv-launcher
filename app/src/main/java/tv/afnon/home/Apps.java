package tv.afnon.home;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** The apps Afnon shows: which exist, their names and icons, launching, and the saved favourites order. */
final class Apps {
    private Apps() {}

    /** Home's favourites row is never shorter than this: when fewer are saved, other apps fill it. */
    static final int FAVOURITE_SLOTS = 4;
    private static final String TIZENTUBE = "io.gh.reisxd.tizentube.cobalt";
    /** How many favourites can be saved: Home shows them all at once, the tiles narrowing to fit five or six. */
    static final int FAVOURITES_MAX = 6;

    private static final String[] DEFAULT_FAVOURITES = {
        "com.google.android.youtube.tv", "net.mbc.shahidTV", "dev.ctv.tv", "com.tcl.browser"};
    /** Home's "More" row picks these first (minus favourites), then fills from the rest. */
    static final String[] MORE_FIRST = {
        "com.google.android.youtube.tvmusic", "com.android.vending", "com.tcl.ui_mediaCenter",
        "com.alphainventor.filemanager", "com.sami.salaty_tv"};
    /**
     * Never listed: this launcher, the previous one, the TV's own input/Live TV plumbing, and TCL's remote pairing
     * service, whose launcher entry is only a test screen ("TCL_BT_RCU_Service").
     */
    private static final Set<String> HIDDEN = new HashSet<>(Arrays.asList(
        "tv.afnon.home", "com.gathin.tvhome", "com.tcl.suspension", "com.tcl.tv", "com.tcl.tcl_bt_rcu_service"));

    private static final Map<String, String> AR_NAMES = new HashMap<>();
    private static final Map<String, String> EN_NAMES = new HashMap<>();
    static {
        AR_NAMES.put("com.google.android.youtube.tv", "يوتيوب");
        AR_NAMES.put("net.mbc.shahidTV", "شاهد");
        AR_NAMES.put("com.google.android.youtube.tvmusic", "يوتيوب ميوزك");
        AR_NAMES.put("com.android.vending", "متجر Play");
        AR_NAMES.put("com.tcl.ui_mediaCenter", "مشغل الوسائط");
        AR_NAMES.put("com.sami.salaty_tv", "صلاتي");
        AR_NAMES.put("com.android.tv.settings", "الإعدادات");
        AR_NAMES.put("com.google.android.play.games", "ألعاب Google Play");
        EN_NAMES.put("com.google.android.youtube.tv", "YouTube");
        EN_NAMES.put("net.mbc.shahidTV", "Shahid");
        EN_NAMES.put("com.android.vending", "Play Store");
    }

    private static List<String> cached;
    private static long cachedAt;

    /** Drops the cached app list, after an install or uninstall. */
    static void forget() { cached = null; }

    /**
     * Every app that has a TV or a phone-style launcher entry, one per package, not hidden. Cached for two
     * seconds: one screen build asks several times, and each query is slow on this TV.
     *
     * A phone-style entry alone does not count for a preinstalled, never-updated system app, unless Afnon knows it
     * by name or it is a saved favourite: on a Xiaomi MiTV-MOOQ0 those are Clock, MediaTek's Netflix watcher and a
     * vendor disclaimer screen, which showed up on Home as "com.mediatek.tv.serv…". Sideloaded phone apps still count.
     */
    static synchronized List<String> installed(Context c) {
        long now = android.os.SystemClock.uptimeMillis();
        if (cached != null && now - cachedAt < 2000) return new ArrayList<>(cached);
        PackageManager pm = c.getPackageManager();
        Set<String> found = new LinkedHashSet<>();
        Set<String> known = null;
        for (ResolveInfo r : pm.queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0)) {
            String p = r.activityInfo.packageName;
            if (!HIDDEN.contains(p)) found.add(p);
        }
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            String p = r.activityInfo.packageName;
            if (HIDDEN.contains(p) || found.contains(p)) continue;
            int flags = r.activityInfo.applicationInfo.flags;
            boolean stock = (flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
                && (flags & android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0;
            if (stock) {
                if (known == null) known = known(c);
                if (!known.contains(p)) continue;
            }
            found.add(p);
        }
        cached = new ArrayList<>(found);
        cachedAt = now;
        return new ArrayList<>(cached);
    }

    /** Packages Afnon names, suggests or was told to keep on Home: always listed when installed. */
    private static Set<String> known(Context c) {
        Set<String> out = new HashSet<>(Arrays.asList(DEFAULT_FAVOURITES));
        out.addAll(Arrays.asList(MORE_FIRST));
        out.addAll(AR_NAMES.keySet());
        out.addAll(EN_NAMES.keySet());
        out.addAll(favourites(c));
        return out;
    }

    /** Favourites first, in their saved order; then the rest by name in the screen's language. */
    static List<String> sorted(Context c, Text t) {
        List<String> all = installed(c);
        List<String> favs = favourites(c);
        List<String> rest = new ArrayList<>();
        for (String p : all) if (!favs.contains(p)) rest.add(p);
        Collator col = Collator.getInstance(t.ar ? new Locale("ar") : Locale.ENGLISH);
        Map<String, String> names = new HashMap<>();
        for (String p : rest) names.put(p, name(c, t, p));
        rest.sort((a, b) -> col.compare(names.get(a), names.get(b)));
        List<String> out = new ArrayList<>();
        for (String p : favs) if (all.contains(p)) out.add(p);
        out.addAll(rest);
        return out;
    }

    /**
     * Home's "More" row: the preferred picks that are installed and not on the favourites row, filled up from the
     * rest. The row is what Home shows (slots), not only the saved favourites: when a saved one isn't installed,
     * another app fills its slot and would otherwise show twice.
     */
    static List<String> more(Context c, Text t, int count) {
        List<String> favs = slots(c, t);
        List<String> all = installed(c);
        List<String> out = new ArrayList<>();
        for (String p : MORE_FIRST) if (out.size() < count && all.contains(p) && !favs.contains(p)) out.add(p);
        for (String p : sorted(c, t)) if (out.size() < count && !favs.contains(p) && !out.contains(p)) out.add(p);
        return out;
    }

    // ---------------------------------------------------------------- favourites

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("afnon", Context.MODE_PRIVATE);
    }

    /** At most {@link #FAVOURITES_MAX}, in Home order. Uninstalled ones are kept, so a reinstall brings them back. */
    static List<String> favourites(Context c) {
        String s = prefs(c).getString("favourites", null);
        if (s == null) return new ArrayList<>(Arrays.asList(DEFAULT_FAVOURITES));
        List<String> out = new ArrayList<>();
        for (String p : s.split(",")) if (!p.isEmpty()) out.add(p);
        return out;
    }

    /**
     * Home's favourites row: the saved favourites that are installed, up to {@link #FAVOURITES_MAX}, topped up to
     * {@link #FAVOURITE_SLOTS} from the rest if fewer are saved or some went away. Fewer on a TV with fewer apps;
     * Home shows the missing ones as empty tiles.
     */
    static List<String> slots(Context c, Text t) {
        List<String> installed = installed(c);
        List<String> out = new ArrayList<>();
        for (String p : favourites(c)) if (installed.contains(p) && out.size() < FAVOURITES_MAX) out.add(p);
        for (String p : sorted(c, t)) if (out.size() < FAVOURITE_SLOTS && !out.contains(p)) out.add(p);
        return out;
    }

    static void saveFavourites(Context c, List<String> favs) {
        prefs(c).edit().putString("favourites", TextUtils.join(",", favs)).apply();
    }

    // ---------------------------------------------------------------- one app

    static String name(Context c, Text t, String pkg) {
        if (t.ar && AR_NAMES.containsKey(pkg)) return AR_NAMES.get(pkg);
        if (EN_NAMES.containsKey(pkg)) return EN_NAMES.get(pkg);
        try {
            PackageManager pm = c.getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    static Drawable icon(Context c, String pkg) {
        if (pkg == null) return null;
        if (TIZENTUBE.equals(pkg)) return c.getDrawable(R.drawable.tizentube_youtube_icon);
        try {
            return c.getPackageManager().getApplicationIcon(pkg);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    /** Loads genuine landscape TV artwork when the package publishes a banner. */
    static Drawable homeBanner(Context c, String pkg) {
        if (TIZENTUBE.equals(pkg)) return c.getDrawable(R.drawable.tizentube_youtube_banner);
        PackageManager pm = c.getPackageManager();
        try {
            Intent launch = pm.getLeanbackLaunchIntentForPackage(pkg);
            ResolveInfo entry = launch == null ? null : pm.resolveActivity(launch, 0);
            int resourceId = entry == null ? pm.getApplicationInfo(pkg, 0).banner : entry.activityInfo.getBannerResource();
            if (resourceId != 0) {
                Resources resources = pm.getResourcesForApplication(pkg);
                Drawable banner = resources.getDrawableForDensity(resourceId, DisplayMetrics.DENSITY_XXXHIGH, null);
                if (banner.getIntrinsicHeight() > 0 && banner.getIntrinsicWidth() >= 1.4f * banner.getIntrinsicHeight()) {
                    return banner;
                }
            }
        } catch (PackageManager.NameNotFoundException | Resources.NotFoundException ignored) {
            // Packages without drawable landscape artwork use their icon on a wide tile.
        }
        return null;
    }

    /** Loads the app's own launcher artwork at TV tile size, retaining vector and adaptive drawables. */
    static Drawable homeIcon(Context c, String pkg) {
        PackageManager pm = c.getPackageManager();
        try {
            Intent launch = launchIntent(c, pkg);
            ResolveInfo entry = launch == null ? null : pm.resolveActivity(launch, 0);
            int resourceId = entry == null ? pm.getApplicationInfo(pkg, 0).icon : entry.getIconResource();
            if (resourceId != 0) {
                Resources resources = pm.getResourcesForApplication(pkg);
                return resources.getDrawableForDensity(resourceId, DisplayMetrics.DENSITY_XXXHIGH, null);
            }
        } catch (PackageManager.NameNotFoundException | Resources.NotFoundException ignored) {
            // Use the package manager's usual icon when no higher-density entry is available.
        }
        return icon(c, pkg);
    }

    /**
     * Shows an app's icon. In night mode it is multiplied by color.app-icon-tint: one colour filter on the
     * drawable (ImageView mutates it first, so the icon elsewhere is untouched), dimmer and a little warm, so a
     * bright logo doesn't glare. No extra view or layer. By day there is no filter.
     */
    static void showIcon(ImageView v, Drawable d) {
        if (d == null) return;
        v.setImageDrawable(d);
        if (Tokens.night) v.setColorFilter(Tokens.APP_ICON_TINT, PorterDuff.Mode.MULTIPLY);
    }

    /** Shared landscape artwork for Home and All apps. */
    static View tileArtwork(Context c, Drawable banner, Drawable icon, float radius, float height) {
        FrameLayout artwork = new FrameLayout(c);
        artwork.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        GradientDrawable backdrop = new GradientDrawable();
        backdrop.setCornerRadius(Ui.px(radius));
        artwork.setBackground(backdrop);
        artwork.setClipToOutline(true);

        ImageView image = new ImageView(c);
        if (banner != null) {
            backdrop.setColor(Tokens.LAPIS_800);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            showIcon(image, banner);
            artwork.addView(image, new FrameLayout.LayoutParams(-1, -1));
        } else {
            int brand = artworkColor(icon);
            backdrop.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
            backdrop.setColors(new int[] {blendBackdrop(brand, 0.31f), blendBackdrop(brand, 0.14f)});
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            showIcon(image, icon);
            int size = Ui.ipx(height * 0.71f);
            artwork.addView(image, new FrameLayout.LayoutParams(size, size, Gravity.CENTER));
        }
        return artwork;
    }

    /** Samples the icon in a small bitmap to give packages without a banner their own landscape backdrop. */
    private static int artworkColor(Drawable icon) {
        if (icon == null) return Tokens.LAPIS_800;
        final int size = 12;
        Bitmap sample = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Rect previousBounds = new Rect(icon.getBounds());
        int[] colors = new int[size * size];
        try {
            icon.setBounds(0, 0, size, size);
            icon.draw(new Canvas(sample));
            sample.getPixels(colors, 0, size, 0, 0, size, size);
        } catch (IllegalArgumentException ignored) {
            // A hardware-backed icon can still render in the tile, but cannot be sampled in software.
            return Tokens.LAPIS_800;
        } finally {
            icon.setBounds(previousBounds);
            sample.recycle();
        }

        int r = 0, g = 0, b = 0, pixels = 0;
        for (int color : colors) {
            if (Color.alpha(color) < 128) continue;
            r += Color.red(color);
            g += Color.green(color);
            b += Color.blue(color);
            pixels++;
        }
        if (pixels == 0) return Tokens.LAPIS_800;
        return Color.rgb(r / pixels, g / pixels, b / pixels);
    }

    private static int blendBackdrop(int brand, float strength) {
        if (Tokens.night) strength *= 0.6f;
        int ground = Tokens.LAPIS_800;
        return Color.rgb(
            Math.round(Color.red(ground) + (Color.red(brand) - Color.red(ground)) * strength),
            Math.round(Color.green(ground) + (Color.green(brand) - Color.green(ground)) * strength),
            Math.round(Color.blue(ground) + (Color.blue(brand) - Color.blue(ground)) * strength));
    }

    /** Opens the app's TV entry, or its phone-style one; back at its main screen, not wherever it was left. */
    /** The app's TV launch intent, or its phone one, or null if it isn't installed. */
    static Intent launchIntent(Context c, String pkg) {
        PackageManager pm = c.getPackageManager();
        Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
        return i != null ? i : pm.getLaunchIntentForPackage(pkg);
    }

    static void launch(Context c, String pkg) {
        Intent i = launchIntent(c, pkg);
        if (i == null) return;
        try {
            c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
        } catch (ActivityNotFoundException | SecurityException ignored) {
            // The app went away or refuses outside launches; stay where we are.
        }
    }

    static boolean isLatin(String s) {
        for (int i = 0; i < s.length(); i++) if (Character.UnicodeBlock.of(s.charAt(i)) == Character.UnicodeBlock.ARABIC) return false;
        return true;
    }
}
