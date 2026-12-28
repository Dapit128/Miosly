package app.launcher;

import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    static class App { String label, pkg, cls; Drawable icon; }

    private final List<App> apps = new ArrayList<>();
    private final List<App> found = new ArrayList<>();
    private FrameLayout root;
    private Pager pager;
    private LinearLayout pages, dock, library;
    private EditText search;
    private BaseAdapter adapter;

    int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        root = new FrameLayout(this);
        root.setFitsSystemWindows(true);

        LinearLayout home = column();
        TextClock date = clock("EEEE, d MMMM", 18);
        TextClock time = clock("HH:mm", 68);
        home.addView(date);
        home.addView(time);

        pager = new Pager(this);
        pages = new LinearLayout(this);
        pager.addView(pages);
        home.addView(pager, new LinearLayout.LayoutParams(-1, 0, 1));

        TextView find = new TextView(this);
        find.setText("Cari");
        find.setTextColor(Color.WHITE);
        find.setPadding(dp(18), dp(6), dp(18), dp(6));
        find.setBackground(round(0x55FFFFFF, 20));
        find.setOnClickListener(v -> showLibrary(true));
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-2, -2);
        fp.gravity = Gravity.CENTER_HORIZONTAL;
        home.addView(find, fp);

        dock = new LinearLayout(this);
        dock.setBackground(round(0x55FFFFFF, 32));
        dock.setPadding(dp(4), dp(12), dp(4), dp(12));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.setMargins(dp(12), dp(10), dp(12), dp(12));
        home.addView(dock, dlp);
        root.addView(home);

        buildLibrary();
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        loadApps();
        pager.post(this::render);
        filter(search.getText().toString());
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        showLibrary(false);
        pager.smoothScrollTo(0, 0);
    }

    @Override public void onBackPressed() { showLibrary(false); }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        apps.clear();
        for (ResolveInfo r : pm.queryIntentActivities(q, 0)) {
            if (r.activityInfo.packageName.equals(getPackageName())) continue;
            App a = new App();
            a.label = r.loadLabel(pm).toString();
            a.pkg = r.activityInfo.packageName;
            a.cls = r.activityInfo.name;
            a.icon = squircle(r.loadIcon(pm));
            apps.add(a);
        }
        apps.sort((a, b) -> a.label.compareToIgnoreCase(b.label));
    }

    private void render() {
        List<App> rest = new ArrayList<>(apps);
        dock.removeAllViews();
        Intent[] wanted = {
            new Intent(Intent.ACTION_DIAL),
            new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
            new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        };
        for (Intent i : wanted) {
            ResolveInfo r = getPackageManager().resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
            if (r == null) continue;
            for (App a : rest) {
                if (a.pkg.equals(r.activityInfo.packageName)) {
                    dock.addView(cell(a, false), new LinearLayout.LayoutParams(0, -2, 1));
                    rest.remove(a);
                    break;
                }
            }
        }

        pages.removeAllViews();
        int w = pager.getWidth();
        int rows = Math.max(1, pager.getHeight() / dp(98));
        int perPage = rows * 4;
        for (int start = 0; start < rest.size(); start += perPage) {
            LinearLayout page = column();
            page.setPadding(dp(8), 0, dp(8), 0);
            for (int y = 0; y < rows; y++) {
                LinearLayout row = new LinearLayout(this);
                for (int x = 0; x < 4; x++) {
                    int n = start + y * 4 + x;
                    View v = n < rest.size() ? cell(rest.get(n), true) : new View(this);
                    row.addView(v, new LinearLayout.LayoutParams(0, -2, 1));
                }
                page.addView(row, new LinearLayout.LayoutParams(-1, 0, 1));
            }
            pages.addView(page, new LinearLayout.LayoutParams(w, pager.getHeight()));
        }
    }

    private View cell(App a, boolean withLabel) {
        LinearLayout box = column();
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView icon = new ImageView(this);
        icon.setImageDrawable(a.icon);
        box.addView(icon, new LinearLayout.LayoutParams(dp(60), dp(60)));
        if (withLabel) {
            TextView name = label(a.label, 12);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            box.addView(name);
        }
        box.setOnClickListener(v -> open(a));
        box.setOnLongClickListener(v -> {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + a.pkg)));
            return true;
        });
        return box;
    }

    private void open(App a) {
        startActivity(new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName(a.pkg, a.cls)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        showLibrary(false);
    }

    private void buildLibrary() {
        library = column();
        library.setBackgroundColor(0xE6202028);
        library.setPadding(dp(12), dp(12), dp(12), 0);
        library.setClickable(true);

        search = new EditText(this);
        search.setHint("Cari aplikasi");
        search.setSingleLine(true);
        search.setTextColor(Color.WHITE);
        search.setHintTextColor(0x99FFFFFF);
        search.setBackground(round(0x33FFFFFF, 16));
        search.setPadding(dp(16), dp(12), dp(16), dp(12));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { filter(s.toString()); }
            public void afterTextChanged(Editable e) {}
        });
        library.addView(search, new LinearLayout.LayoutParams(-1, -2));

        adapter = new BaseAdapter() {
            public int getCount() { return found.size(); }
            public Object getItem(int i) { return found.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View old, ViewGroup parent) { return cell(found.get(i), true); }
        };
        GridView grid = new GridView(this);
        grid.setNumColumns(4);
        grid.setVerticalSpacing(dp(20));
        grid.setPadding(0, dp(16), 0, dp(16));
        grid.setClipToPadding(false);
        grid.setAdapter(adapter);
        library.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
        library.setVisibility(View.GONE);
        root.addView(library);
    }

    private void filter(String text) {
        found.clear();
        for (App a : apps)
            if (a.label.toLowerCase().contains(text.toLowerCase())) found.add(a);
        adapter.notifyDataSetChanged();
    }

    private void showLibrary(boolean show) {
        library.setVisibility(show ? View.VISIBLE : View.GONE);
        if (!show) search.setText("");
    }

    private Drawable squircle(Drawable d) {
        int s = dp(60);
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Path p = new Path();
        p.addRoundRect(new RectF(0, 0, s, s), s * .23f, s * .23f, Path.Direction.CW);
        c.clipPath(p);
        if (d instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable a = (AdaptiveIconDrawable) d;
            int e = s / 4;
            for (Drawable layer : new Drawable[]{a.getBackground(), a.getForeground()}) {
                if (layer == null) continue;
                layer.setBounds(-e, -e, s + e, s + e);
                layer.draw(c);
            }
        } else {
            c.drawColor(Color.WHITE);
            d.setBounds(0, 0, s, s);
            d.draw(c);
        }
        return new BitmapDrawable(getResources(), b);
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    private TextView label(String text, int size) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setShadowLayer(4, 0, 1, 0x99000000);
        return t;
    }

    private TextClock clock(String format, int size) {
        TextClock t = new TextClock(this);
        t.setFormat12Hour(format);
        t.setFormat24Hour(format);
        t.setTextSize(size);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setShadowLayer(6, 0, 1, 0x99000000);
        return t;
    }

    static class Pager extends HorizontalScrollView {
        private int startPage;

        Pager(Context c) {
            super(c);
            setHorizontalScrollBarEnabled(false);
            setOverScrollMode(OVER_SCROLL_NEVER);
        }

        @Override public boolean onInterceptTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN && getWidth() > 0)
                startPage = Math.round(getScrollX() / (float) getWidth());
            return super.onInterceptTouchEvent(e);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            boolean handled = super.onTouchEvent(e);
            int a = e.getAction();
            if ((a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) && getWidth() > 0) {
                int moved = getScrollX() - startPage * getWidth();
                int page = startPage;
                if (moved > getWidth() / 6) page++;
                if (moved < -getWidth() / 6) page--;
                smoothScrollTo(page * getWidth(), 0);
            }
            return handled;
        }
    }
}
