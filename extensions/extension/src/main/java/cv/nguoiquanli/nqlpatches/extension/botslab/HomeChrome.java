// SPDX-License-Identifier: GPL-3.0-only
package cv.nguoiquanli.nqlpatches.extension.botslab;

import android.content.Context;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityManager;
import android.widget.FrameLayout;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.lang.ref.WeakReference;

// In-process Flutter controls only. No window overlay permission, screen capture,
// accessibility service or persistent data. Preserve Flutter's own screen reader path.
public final class HomeChrome extends FrameLayout implements Runnable {
    private final ViewGroup host;
    private final View[] masks = new View[7];
    private final AccessibilityManager manager;
    private Object bridge;
    private Class<?> nodeType;
    private Field bounds;
    private final ArrayList<Field> labels = new ArrayList<>();
    private final Map<String,Rect> hits = new HashMap<>();
    private int enabled, visible;
    private boolean requested;
    private boolean pending;
    private static final Map<Object, WeakReference<HomeChrome>> layers = new WeakHashMap<>();

    // Flutter invokes this on the UI thread before decoding the new semantics frame.
    // Coalesce consecutive updates and inspect the completed frame on the next loop.
    public static void changed(Object bridge) {
        WeakReference<HomeChrome> ref = layers.get(bridge);
        HomeChrome layer = ref == null ? null : ref.get();
        if (layer != null && !layer.pending && layer.hasWindowFocus()) {
            layer.removeCallbacks(layer);
            layer.pending = layer.post(layer);
        }
    }

    public static void shop(View v) { install(v, 0); }
    public static void support(View v) { install(v, 1); }
    public static void shield(View v) { install(v, 2); }
    public static void inbox(View v) { install(v, 3); }
    public static void offers(View v) { install(v, 4); }
    public static void orders(View v) { install(v, 5); }
    public static void upgrade(View v) { install(v, 6); }

    private static void install(View v, int bit) {
        if (!(v instanceof FrameLayout)) return;
        FrameLayout root = (FrameLayout) v;
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            if (child instanceof HomeChrome) {
                ((HomeChrome) child).enabled |= 1 << bit;
                return;
            }
        }
        HomeChrome layer = new HomeChrome(root);
        layer.enabled = 1 << bit;
        root.addView(layer, new FrameLayout.LayoutParams(-1, -1));
    }

    private HomeChrome(FrameLayout root) {
        super(root.getContext());
        host = root;
        manager = (AccessibilityManager) getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        for (int i = 0; i < masks.length; i++) {
            View cover = new View(getContext());
            cover.setClickable(true);
            cover.setVisibility(GONE);
            cover.setBackgroundColor(i < 2 ? 0xfffafafa : i < 4 ? 0xffe8f2ef :
                    i == 6 ? 0xffeeeeee : 0xffffffff);
            masks[i] = cover;
            addView(cover, new LayoutParams(1, 1));
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        post(this);
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(this);
        release();
        hits.clear();
        for (View v : masks) v.setVisibility(GONE);
        super.onDetachedFromWindow();
    }

    private static Object field(Object obj, String type) throws IllegalAccessException {
        for (Class<?> c = obj.getClass(); c != null && c.getName().startsWith("io.flutter."); c = c.getSuperclass())
        for (Field f : c.getDeclaredFields()) {
            if (!f.getType().getName().equals(type)) continue;
            f.setAccessible(true);
            return f.get(obj);
        }
        return null;
    }

    private void semantics(boolean value) throws IllegalAccessException {
        Object listener = field(bridge, AccessibilityManager.AccessibilityStateChangeListener.class.getName());
        if (listener instanceof AccessibilityManager.AccessibilityStateChangeListener) {
            ((AccessibilityManager.AccessibilityStateChangeListener) listener).onAccessibilityStateChanged(value);
            requested = value;
        }
    }

    private void release() {
        try {
            if (requested && bridge != null && !manager.isEnabled()) semantics(false);
        } catch (Exception ignored) { }
        requested = false;
        if (bridge != null) layers.remove(bridge);
        bridge = null;
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        removeCallbacks(this);
        if (!focused) {
            for (View v : masks) v.setVisibility(GONE);
            hits.clear();
        } else if (isAttachedToWindow()) post(this);
    }

    @Override public void run() {
        pending = false;
        removeCallbacks(this);
        if (!isAttachedToWindow()) return;
        visible = 0;
        hits.clear();

        try {
            if (manager == null || manager.isTouchExplorationEnabled()) {
                requested = false;
            } else if (isShown() && hasWindowFocus() && getHeight() > getWidth()) {
                Object current = field(host, "io.flutter.view.AccessibilityBridge");
                if (current != bridge) {
                    release();
                    bridge = current;
                }
                if (bridge != null) {
                    layers.put(bridge, new WeakReference<>(this));
                    if (manager.isEnabled()) requested = false;
                    else if (!requested) semantics(true);
                    readNodes();
                    layoutControls();
                }
            }
        } catch (Exception ignored) {
            visible = 0;
            release();
        }
        for (int i = 0; i < masks.length; i++)
            if ((visible & (1 << i)) == 0) masks[i].setVisibility(GONE);
        if (!pending) postDelayed(this, bridge == null ? 450 : 1200);
    }

    private void readNodes() throws IllegalAccessException {
        for (Field f : bridge.getClass().getDeclaredFields()) {
            if (!Map.class.isAssignableFrom(f.getType())) continue;
            f.setAccessible(true);
            Object value = f.get(bridge);
            if (!(value instanceof Map)) continue;
            Map<?,?> nodes = (Map<?,?>) value;
            if (nodes.isEmpty() || nodes.size() > 3000) continue;
            for (Object node : nodes.values()) {
                if (node == null || !node.getClass().getName().startsWith("io.flutter.view.AccessibilityBridge$")) continue;
                if (nodeType == null) {
                    for (Field member : node.getClass().getDeclaredFields()) {
                        if (member.getType() == Rect.class) {
                            member.setAccessible(true);
                            bounds = member;
                            nodeType = node.getClass();
                            break;
                        }
                    }
                    if (nodeType == null) break;
                    for (Field member : nodeType.getDeclaredFields()) {
                        if (member.getType() != String.class) continue;
                        member.setAccessible(true);
                        labels.add(member);
                    }
                }
                if (node.getClass() != nodeType) break;
                Rect r = (Rect) bounds.get(node);
                if (r == null || r.isEmpty() || r.left < 0 || r.left >= getWidth()
                        || r.top < 0 || r.top >= getHeight()) continue;
                for (Field label : labels) {
                    String text = (String) label.get(node);
                    if (text == null || text.length() > 160) continue;
                    for (String line : text.split("[\\n\\r,;]+")) {
                        String key = line.replace((char) 0x00a0, ' ').trim().toLowerCase(Locale.ROOT);
                        if (key.isEmpty()) continue;
                        if (key.startsWith("botslabsecure+") || key.startsWith("botslab secure+"))
                            key = "botslabsecure+";
                        if (key.equals("nhà") || key.equals("home") || key.equals("hỗ trợ") ||
                                key.equals("support") || key.equals("store") || key.equals("cửa hàng")) {
                            Rect last = hits.get(key);
                            if (last != null && last.top > r.top) continue;
                        }
                        hits.put(key, r);
                    }
                }
            }
        }
    }

    private Rect find(String... names) {
        for (String name : names) {
            Rect r = hits.get(name);
            if (r != null) return r;
        }
        return null;
    }

    private void cover(int i, int l, int t, int r, int b) {
        if ((enabled & (1 << i)) == 0 || l < 0 || t < 0 || r > getWidth() ||
                b > getHeight() || l >= r || t >= b) return;
        View v = masks[i];
        LayoutParams p = (LayoutParams) v.getLayoutParams();
        if (p.width != r-l || p.height != b-t || p.leftMargin != l || p.topMargin != t) {
            p.width = r-l; p.height = b-t; p.leftMargin = l; p.topMargin = t;
            v.setLayoutParams(p);
        }
        visible |= 1 << i;
        v.setVisibility(VISIBLE);
    }

    private void layoutControls() {
        int w = getWidth(), h = getHeight();
        int unit = Math.round(getResources().getDisplayMetrics().density * 44);
        Rect sharing = find("chia sẻ thiết bị", "device sharing", "share device", "device share");
        Rect help = find("trợ giúp & phản hồi", "help & feedback", "help and feedback");
        Rect orders = find("đơn hàng của tôi", "my orders", "orders");
        Rect offers = find("ưu đãi", "offers", "coupons", "my coupons");
        if (orders != null && offers != null && (sharing != null || help != null) &&
                orders.left < w/3 && offers.left < w/3) {
            int gap = offers.centerY() - orders.centerY();
            if (gap > unit*0.65 && gap < unit*1.6) {
                int left = w/22, right = w*74/100;
                cover(4, left, offers.centerY()-gap/2, right, offers.centerY()+gap/2);
                cover(5, left, orders.centerY()-gap/2, right, orders.centerY()+gap/2);
            }
        }
        if (sharing != null && help != null && sharing.left < w/3 && help.top > sharing.bottom) {
            int row = (help.centerY() - sharing.centerY()) / 3;
            if (row < unit * 0.65 || row > unit * 1.6) return;
            if (offers == null || orders == null) {
                drawerRow(4, offers, row, help);
                drawerRow(5, orders, row, help);
            }
            Rect upgrade = find("nâng cấp", "upgrade", "botslabsecure+", "botslab secure+");
            if (upgrade == null && offers != null && orders != null && sharing.centerY() > 4*row &&
                    Math.abs(orders.centerY()-help.centerY()-row*3/2) < row/3) {
                int y = sharing.centerY() - row*5/3;
                cover(6, w/35, y-row*3/4, w*3/4, y+row*3/4);
            }
            if (upgrade != null && upgrade.centerY() < sharing.top && upgrade.right < w*0.82
                    && sharing.centerY()-upgrade.centerY() < 2.3*row)
                cover(6, w/35, Math.max(0,upgrade.centerY()-row*3/4), w*3/4,
                        Math.min(sharing.centerY()-row/2,upgrade.centerY()+row*3/4));
            return;
        }
        if (sharing != null || help != null) return;
        Rect home = find("nhà", "home");
        Rect title = find("botslab");
        Rect shop = find("cửa hàng", "store", "shop", "mall");
        Rect support = find("hỗ trợ", "support", "customer service");
        boolean bar = home != null && home.centerY() > h*0.8 && home.centerX() < w/2;
        if (bar) {
            bottom(0, shop, home, unit);
            bottom(1, support, home, unit);
        }
        if (title != null && (title.bottom > h/5 || title.centerX() > w/2)) title = null;

        Rect all = find("tất cả", "all");
        int step = w/8;
        boolean groups = all != null && all.centerY() < h/4 && all.left < w/3;
        if (!bar && !groups) return;
        if (title == null && !(groups && bar && shop != null && support != null)) return;
        int center = title == null ? all.centerY() - step*11/10 : title.centerY();
        if (step < unit*0.65 || step > unit*1.45 || (title != null && title.right > w*0.54)) return;
        header(2, find("botslabsecure+", "botslab secure+", "secure+"), w - step*8/3, center, step);
        header(3, find("trung tâm tin nhắn", "message center", "messages"), w - step*5/3, center, step);
    }

    private void header(int i, Rect r, int x, int y, int step) {
        if (r != null) {
            if (Math.abs(r.centerY()-y) >= step/2 || Math.abs(r.centerX()-x) >= step/2) return;
            x = r.centerX();
        } else if (find("cửa hàng", "store", "shop", "mall") == null ||
                find("hỗ trợ", "support", "customer service") == null) return;
        cover(i, x-step*2/5, y-step*2/5, x+step*2/5, y+step*2/5);
    }

    private void bottom(int i, Rect r, Rect home, int unit) {
        if (r == null || r.centerY() < getHeight()*0.8 || r.left < home.centerX() || r.width() > getWidth()/2 ||
                Math.abs(r.centerY()-home.centerY()) > unit/2) return;
        int half = Math.min(Math.max(unit/2, r.width()/2), (r.centerX()-home.centerX())/2);
        cover(i, r.centerX()-half, Math.min(r.top, r.bottom-unit), r.centerX()+half, Math.min(r.bottom, getHeight()));
    }

    private void drawerRow(int i, Rect r, int row, Rect help) {
        if (r == null || r.left > getWidth()/3 || r.top < help.bottom ||
                r.centerY()-help.centerY() > 3*row || r.height()>row*1.3) return;
        cover(i, getWidth()/19, r.centerY()-row/2+2, getWidth()*73/100, r.centerY()+row/2-2);
    }
}
