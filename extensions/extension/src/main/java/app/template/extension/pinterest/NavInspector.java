package app.browzomje.extension.pinterest;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Debug aid: a few seconds after the main screen opens, writes the structure of the bottom of the
 * screen (view classes, ids, sizes, backgrounds) to the clipboard so the floating navigation bar
 * can be identified. Contains no account data: scrolling lists and Compose content are not entered,
 * and text is only read from the bottom navigation row.
 */
public final class NavInspector {
    private NavInspector() {}

    private static final String CHANNEL = "nav-inspect";
    private static final long[] DELAYS_MS = {8000L, 16000L, 30000L};
    private static final int MAX_NODES = 150;
    private static final int MAX_DEPTH = 16;
    private static boolean started;

    public static void onMainCreate(Object owner, Object savedState) {
        if (started || !(owner instanceof Activity)) return;
        started = true;
        final Activity activity = (Activity) owner;
        Handler handler = new Handler(Looper.getMainLooper());
        for (int i = 0; i < DELAYS_MS.length; i++) {
            final int round = i + 1;
            handler.postDelayed(() -> capture(activity, round), DELAYS_MS[i]);
        }
    }

    private static void capture(Activity activity, int round) {
        try {
            DisplayMetrics metrics = activity.getResources().getDisplayMetrics();
            StringBuilder out = new StringBuilder();
            out.append("Pinterest bottom-bar dump\n")
                    .append("screen ").append(metrics.widthPixels).append('x').append(metrics.heightPixels)
                    .append(" density ").append(metrics.density)
                    .append(" sdk ").append(Build.VERSION.SDK_INT)
                    .append(" activity ").append(activity.getClass().getName())
                    .append(" capture ").append(round).append('\n');
            View decor = activity.getWindow().getDecorView();
            out.append("== bottom region ==\n");
            int[] count = {0};
            dump(decor, 0, metrics.heightPixels, out, count);
            if (count[0] >= MAX_NODES) out.append("(stopped at ").append(MAX_NODES).append(" nodes)\n");
            out.append("== everything under #main_container (hidden views included) ==\n");
            View container = findById(decor, "main_container");
            int[] all = {0};
            if (container == null) out.append("(no #main_container)\n");
            else dumpAll(container, 0, out, all);
            if (all[0] >= MAX_NODES) out.append("(stopped at ").append(MAX_NODES).append(" nodes)\n");
            count[0] += all[0];
            ClipboardManager clipboard = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(ClipData.newPlainText("bottom bar dump", out));
            MorpheLog.ok(CHANNEL, "dump " + round + " copied (" + count[0] + " views)");
            Toast.makeText(activity, "Bottom bar structure copied (" + round + "/" + DELAYS_MS.length
                    + "). Paste it after the last one.", Toast.LENGTH_LONG).show();
        } catch (RuntimeException failure) {
            MorpheLog.w(CHANNEL, "dump failed: " + failure);
            Toast.makeText(activity, "Bottom bar dump failed", Toast.LENGTH_LONG).show();
        }
    }

    private static void dump(View view, int depth, int screenHeight, StringBuilder out, int[] count) {
        if (count[0] >= MAX_NODES || depth > MAX_DEPTH || view.getVisibility() != View.VISIBLE) return;
        int[] where = new int[2];
        view.getLocationOnScreen(where);
        if (view.getWidth() <= 0 || view.getHeight() <= 0) return;
        if (where[1] + view.getHeight() <= screenHeight * 0.72f) return; // above the bottom region
        count[0]++;

        String className = view.getClass().getName();
        boolean compose = className.contains("ComposeView") || className.contains("AndroidComposeView");
        boolean scrolling = className.contains("RecyclerView") || className.contains("ScrollView")
                || className.contains("ListView") || className.contains("ViewPager");
        for (int i = 0; i < depth; i++) out.append("  ");
        out.append(className);
        String id = idName(view);
        if (id != null) out.append(" #").append(id);
        out.append(" [").append(where[0]).append(',').append(where[1]).append(' ')
                .append(view.getWidth()).append('x').append(view.getHeight()).append(']');
        out.append(" bg=").append(describe(view.getBackground()));
        if (view.isClickable()) out.append(" click");
        if (view.isLongClickable()) out.append(" longclick");
        if (view.getElevation() > 0f) out.append(" elev=").append(view.getElevation());
        if (view.getAlpha() < 1f) out.append(" alpha=").append(view.getAlpha());
        if (view.getClipToOutline()) out.append(" clipOutline");
        if (compose) out.append(" COMPOSE");
        if (scrolling) out.append(" (list, not entered)");
        boolean navRow = where[1] >= screenHeight * 0.85f;
        if (navRow && view.getContentDescription() != null) {
            out.append(" desc=\"").append(cut(view.getContentDescription().toString(), 24)).append('"');
        }
        if (navRow && view instanceof TextView) {
            out.append(" text=\"").append(cut(((TextView) view).getText().toString(), 20)).append('"');
        }
        out.append('\n');

        if (compose || scrolling || !(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) dump(group.getChildAt(i), depth + 1, screenHeight, out, count);
    }

    private static View findById(View root, String name) {
        java.util.ArrayDeque<View> queue = new java.util.ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty()) {
            View view = queue.poll();
            if (name.equals(idName(view))) return view;
            if (view instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) view;
                for (int i = 0; i < group.getChildCount(); i++) queue.add(group.getChildAt(i));
            }
        }
        return null;
    }

    /** Every view under a root, including invisible ones, with its visibility. Lists and Compose are not entered. */
    private static void dumpAll(View view, int depth, StringBuilder out, int[] count) {
        if (count[0] >= MAX_NODES || depth > MAX_DEPTH) return;
        count[0]++;
        String className = view.getClass().getName();
        boolean compose = className.contains("ComposeView") || className.contains("AndroidComposeView");
        boolean scrolling = className.contains("RecyclerView") || className.contains("ScrollView")
                || className.contains("ListView") || className.contains("ViewPager");
        int[] where = new int[2];
        view.getLocationOnScreen(where);
        for (int i = 0; i < depth; i++) out.append("  ");
        out.append(className);
        String id = idName(view);
        if (id != null) out.append(" #").append(id);
        out.append(" [").append(where[0]).append(',').append(where[1]).append(' ')
                .append(view.getWidth()).append('x').append(view.getHeight()).append(']');
        int visibility = view.getVisibility();
        out.append(visibility == View.VISIBLE ? " visible" : visibility == View.INVISIBLE ? " INVISIBLE" : " GONE");
        out.append(" bg=").append(describe(view.getBackground()));
        if (view.isClickable()) out.append(" click");
        if (view.isLongClickable()) out.append(" longclick");
        if (view.getElevation() > 0f) out.append(" elev=").append(view.getElevation());
        if (view.getAlpha() < 1f) out.append(" alpha=").append(view.getAlpha());
        if (compose) out.append(" COMPOSE");
        if (scrolling) out.append(" (list, not entered)");
        out.append('\n');
        if (compose || scrolling || !(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) dumpAll(group.getChildAt(i), depth + 1, out, count);
    }

    private static String idName(View view) {
        if (view.getId() == View.NO_ID) return null;
        try {
            return view.getResources().getResourceEntryName(view.getId());
        } catch (RuntimeException unnamed) {
            return "?";
        }
    }

    private static String describe(Drawable drawable) {
        if (drawable == null) return "none";
        String name = drawable.getClass().getSimpleName();
        try {
            if (drawable instanceof ColorDrawable) {
                return name + String.format(" #%08X", ((ColorDrawable) drawable).getColor());
            }
            if (drawable instanceof GradientDrawable) {
                GradientDrawable gradient = (GradientDrawable) drawable;
                String color = gradient.getColor() == null
                        ? "" : String.format(" #%08X", gradient.getColor().getDefaultColor());
                return name + color + " radius=" + gradient.getCornerRadius();
            }
        } catch (RuntimeException ignored) {
            // Describe by class only.
        }
        return name;
    }

    private static String cut(String text, int max) {
        String single = text.replace('\n', ' ');
        return single.length() <= max ? single : single.substring(0, max);
    }
}
