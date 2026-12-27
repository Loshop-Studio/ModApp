package org.localcampus.desk;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class DeskActivity extends DeskUi {
    private enum Page { START, HOME, APPS, SCHOOL, PICKER, BLOCKED }
    private Page page, returnTo = Page.HOME;
    private FrameLayout root, drawer;
    private SharedPreferences prefs;
    private EditText jsonField, aliasField;
    private String schoolDraft, aliasDraft;
    private Picker picker;
    private AppCatalog catalog;
    private boolean running, loading, loadFailed;
    private int generation;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private float startX, startY;
    private boolean swipe;

    private final BroadcastReceiver packageEvents = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent intent) {
            if (!running || !allowed()) return;
            catalog = null;
            if (page == Page.APPS || page == Page.PICKER) loadApps();
        }
    };

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences("campus", MODE_PRIVATE);
        root = new FrameLayout(this);
        root.setBackgroundColor(0xffedf6f3);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                Insets safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()
                        | WindowInsets.Type.ime());
                view.setPadding(safe.left,safe.top,safe.right,safe.bottom);
                return insets;
            });
        }
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        running = true;
        IntentFilter packages = new IntentFilter();
        packages.addAction(Intent.ACTION_PACKAGE_ADDED); packages.addAction(Intent.ACTION_PACKAGE_REMOVED);
        packages.addAction(Intent.ACTION_PACKAGE_CHANGED); packages.addDataScheme("package");
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(packageEvents,packages,Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(packageEvents,packages);
        if (!allowed()) return;
        if (page == null || page == Page.BLOCKED) navigate(configured() ? Page.HOME : Page.START);
        else if (page == Page.APPS || page == Page.PICKER) loadApps();
        else catalog = null;
    }

    @Override protected void onPause() {
        running = false; ++generation; loading = false;
        unregisterReceiver(packageEvents);
        super.onPause();
    }

    @Override protected void onDestroy() { worker.shutdownNow(); super.onDestroy(); }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent); setIntent(intent);
        if (intent.hasCategory(Intent.CATEGORY_HOME) && configured() && page != Page.BLOCKED) {
            if (running && allowed()) navigate(Page.HOME);
            else if (!running) page = null;
        }
    }

    @Override public void onConfigurationChanged(Configuration cfg) {
        super.onConfigurationChanged(cfg);
        if (!running || !allowed() || page == null) return;
        if (jsonField != null) {
            schoolDraft = jsonField.getText().toString(); aliasDraft = aliasField.getText().toString();
        }
        render();
    }

    private boolean configured() { return !prefs.getString("name", "").isEmpty(); }

    private boolean allowed() {
        String reason = EnvironmentCheck.restriction(this);
        if (reason == null) return true;
        ++generation; loading = false; page = Page.BLOCKED;
        root.removeAllViews(); drawer = null; catalog = null; picker = null;
        jsonField = aliasField = null; schoolDraft = aliasDraft = null;
        if (!getIntent().hasCategory(Intent.CATEGORY_HOME)) {
            notice(reason); finishAndRemoveTask();
        } else {
            // Avoid a relaunch loop if this device became managed after choosing a default home.
            LinearLayout blocked = column(); pad(blocked,24,24); blocked.setGravity(Gravity.CENTER);
            blocked.addView(text("无法使用晴屿桌面",22,INK,true)); gap(blocked,12);
            blocked.addView(text(reason,15,FAINT,false)); gap(blocked,20);
            blocked.addView(action("选择其他默认桌面", true, () -> {
                try { startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)); }
                catch (RuntimeException e) { notice("请联系设备管理员"); }
            }));
            root.addView(blocked,F,F);
        }
        return false;
    }

    private void loadApps() {
        final int request = ++generation;
        loading = true; loadFailed = false;
        worker.submit(() -> {
            AppCatalog result;
            try { result = AppCatalog.load(getApplicationContext()); }
            catch (RuntimeException e) { result = null; }
            final AppCatalog next = result;
            runOnUiThread(() -> {
                if (!running || request != generation || isFinishing()) return;
                loading = false; loadFailed = next == null; catalog = next;
                if (page == Page.APPS || page == Page.PICKER) render();
            });
        });
    }

    void notice(String message) { Toast.makeText(this,message,Toast.LENGTH_SHORT).show(); }

    private void navigate(Page next) {
        if (next == Page.PICKER || next == Page.SCHOOL) returnTo = page == Page.APPS ? Page.APPS : Page.HOME;
        if (next != Page.PICKER) picker = null;
        if (next == Page.SCHOOL || next == Page.START) {
            schoolDraft = configured() ? SchoolInfo.asJson(prefs.getString("name", "")) : "";
            aliasDraft = prefs.getString("alias", "");
        } else { schoolDraft = aliasDraft = null; }
        page = next;
        if ((page == Page.PICKER || page == Page.APPS) && catalog == null && !loading) loadApps();
        render();
    }

    void done() { navigate(returnTo); }

    private void render() {
        InputMethodManager ime = getSystemService(InputMethodManager.class);
        if (ime != null && root.getWindowToken() != null) ime.hideSoftInputFromWindow(root.getWindowToken(),0);
        root.removeAllViews(); drawer = null; jsonField = aliasField = null;
        if (page == Page.START || page == Page.SCHOOL) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            schoolForm();
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
            if (page == Page.HOME) home();
            else if (page == Page.PICKER || page == Page.APPS) {
                if (catalog == null) pending();
                else if (page == Page.APPS) apps();
                else {
                    if (picker == null) picker = new Picker(this,prefs,catalog);
                    root.addView(picker.create(catalog),F,F);
                }
            }
        }
    }

    private void pending() {
        LinearLayout line = column(); line.setGravity(Gravity.CENTER);
        line.addView(text(loadFailed ? "暂时无法读取应用列表" : "正在整理应用…",18,INK,true)); gap(line,18);
        if (loadFailed) line.addView(action("重新读取",true,() -> { loadApps(); render(); }));
        gap(line,8); line.addView(action("返回首页",false,() -> navigate(Page.HOME)));
        root.addView(line,F,F);
    }

    private void schoolForm() {
        root.addView(new Scenery(this),F,F);
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.setClipToPadding(false);
        pad(scroll,16,18);
        LinearLayout holder = column(); holder.setGravity(Gravity.CENTER);
        LinearLayout panel = column(); panel.setBackground(shape(0xfafffffe,28)); panel.setElevation(dp(5));
        pad(panel,width() >= 480 ? 28 : 18,22);
        LinearLayout heading = row(); ImageView badge = new ImageView(this); badge.setImageResource(R.drawable.campus);
        heading.addView(badge,dp(40),dp(40)); gap(heading,12);
        heading.addView(text(page == Page.START ? "晴屿桌面" : "学校与设备",23,INK,true),stretch());
        TextView local = text("仅本机",12,JADE,true); local.setBackground(shape(ICE,16)); pad(local,12,6);
        heading.addView(local); panel.addView(heading,F,W); gap(panel,20);
        LinearLayout prompt = row(); prompt.addView(text("输入学校信息",16,INK,true),stretch());
        TextView sample = action("填入示例",false,() -> jsonField.setText(SchoolInfo.EXAMPLE));
        sample.setTextSize(13); sample.setMinHeight(dp(38)); prompt.addView(sample);
        panel.addView(prompt,F,W); gap(panel,8);
        jsonField = field("在此粘贴学校信息 JSON"); jsonField.setSingleLine(false);
        jsonField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        jsonField.setTypeface(Typeface.MONOSPACE); jsonField.setTextSize(14);
        jsonField.setGravity(Gravity.TOP|Gravity.START); jsonField.setHorizontallyScrolling(false);
        jsonField.setText(schoolDraft); jsonField.setSelectAllOnFocus(page == Page.SCHOOL);
        if (Build.VERSION.SDK_INT >= 26) jsonField.setImeOptions(jsonField.getImeOptions() |
                android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        jsonField.setContentDescription("学校信息 JSON");
        panel.addView(jsonField,F,dp(height() < 540 ? 96 : 128)); gap(panel,8);
        TextView status = text("",13,FAINT,false); status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        panel.addView(status,F,W); gap(panel,14);
        panel.addView(text("设备别名（选填）",15,INK,true)); gap(panel,7);
        aliasField = field("例如：我的学习平板"); aliasField.setFilters(new InputFilter[]{new InputFilter.LengthFilter(32)});
        aliasField.setText(aliasDraft); panel.addView(aliasField,F,W); gap(panel,12);
        panel.addView(text("只保存校名和本地别名，不保存地址及标识，不联网。",13,FAINT,false)); gap(panel,18);
        LinearLayout footer = row();
        if (page == Page.SCHOOL) { footer.addView(action("取消",false,this::done)); gap(footer,12); }
        TextView save = action(page == Page.START ? "进入桌面" : "保存",true,() -> {
            String name = preview(status,true);
            if (name == null || !allowed()) return;
            String alias = aliasField.getText().toString().trim();
            prefs.edit().putString("name",name).putString("alias",alias).apply();
            jsonField.setText(""); navigate(Page.HOME);
        });
        footer.addView(save,stretch()); panel.addView(footer,F,W);
        changed(jsonField, s -> preview(status,false)); preview(status,false);
        holder.addView(panel,width() > 600 ? dp(528) : F,W);
        scroll.addView(holder,F,W); root.addView(scroll,F,F);
    }

    private String preview(TextView status, boolean submitting) {
        try {
            String name = SchoolInfo.parse(jsonField.getText().toString());
            status.setTextColor(JADE); status.setText("已识别：" + name); return name;
        } catch (IllegalArgumentException error) {
            boolean initial = !submitting && jsonField.length() == 0;
            status.setTextColor(initial ? FAINT : RED);
            status.setText(initial ? "可粘贴完整返回内容，无需输入学校代码。" : error.getMessage());
            if (submitting) jsonField.requestFocus();
            return null;
        }
    }

    private void home() {
        root.addView(new Scenery(this),F,F);
        LinearLayout deck = column(); pad(deck,margin(),height() < 480 ? 8 : 18);
        LinearLayout heading = row();
        TextView menu = action("☰  菜单",false,this::openDrawer); surface(menu,0xd9ffffff,24);
        heading.addView(menu); gap(heading,14);
        heading.addView(single(prefs.getString("name",""),19,INK,true),stretch());
        if (width() >= 600) {
            TextView alias = single(prefs.getString("alias",""),14,FAINT,true); alias.setMaxWidth(dp(220));
            heading.addView(alias);
        }
        deck.addView(heading,F,W);
        LinearLayout middle = column(); middle.setGravity(Gravity.CENTER_HORIZONTAL);
        gap(middle,Math.max(0,Math.min(100,(height()-320)/6)));
        TextClock time = new TextClock(this); time.setFormat12Hour("HH:mm"); time.setFormat24Hour("HH:mm");
        time.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL)); time.setTextColor(INK);
        time.setTextSize(Math.max(44,Math.min(100,Math.min(height()/7,width()/5)))); time.setIncludeFontPadding(false);
        middle.addView(time); TextClock date = new TextClock(this);
        date.setFormat12Hour("M月d日  EEEE"); date.setFormat24Hour("M月d日  EEEE");
        date.setTextColor(INK); date.setTextSize(17); middle.addView(date);
        deck.addView(middle,grow()); deck.addView(tabs(false),F,W); root.addView(deck,F,F);
    }

    private LinearLayout tabs(boolean second) {
        LinearLayout wrap = row(); wrap.setGravity(Gravity.CENTER);
        LinearLayout band = row(); band.setBackground(shape(0xf5ffffff,28)); pad(band,5,5);
        TextView a = action("首页",!second,() -> navigate(Page.HOME));
        TextView b = action("应用",second,() -> navigate(Page.APPS));
        surface(a,second ? 0 : JADE,24); surface(b,second ? JADE : 0,24);
        band.addView(a,dp(96),W); band.addView(b,dp(96),W); wrap.addView(band); return wrap;
    }

    private void apps() {
        LinearLayout deck = column(); pad(deck,margin(),12);
        ArrayList<String> items = catalog.selected(prefs);
        LinearLayout title = row(); title.addView(single("我的应用  ·  " + items.size(),21,INK,true),stretch());
        title.addView(action("选择应用",true,() -> navigate(Page.PICKER)));
        deck.addView(title,F,W); gap(deck,12);
        if (items.isEmpty()) {
            TextView info = text("这里还没有应用\n点右上角「选择应用」开始整理",16,FAINT,false);
            info.setGravity(Gravity.CENTER); deck.addView(info,grow());
        } else {
            GridView grid = new GridView(this); grid.setNumColumns(Math.min(7,Math.max(2,(width()-2*margin())/86)));
            grid.setVerticalSpacing(dp(8)); grid.setHorizontalSpacing(dp(4)); grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
            grid.setAdapter(new IconGrid(this,catalog,items));
            grid.setOnItemClickListener((parent,v,pos,id) -> launch(items.get(pos)));
            deck.addView(grid,grow());
        }
        gap(deck,10); deck.addView(tabs(true),F,W); root.addView(deck,F,F);
    }

    private void launch(String key) {
        if (!running || !allowed() || catalog == null || !catalog.entries.containsKey(key)) return;
        try {
            ComponentName target = ComponentName.unflattenFromString(key);
            Intent intent = Intent.makeMainActivity(target);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(intent);
        } catch (RuntimeException e) { notice("该应用当前不可用"); loadApps(); }
    }

    private void openDrawer() {
        if (drawer != null) return;
        drawer = new FrameLayout(this); drawer.setBackgroundColor(0x6408272d);
        drawer.setOnClickListener(v -> closeDrawer());
        ScrollView slide = new ScrollView(this); slide.setFillViewport(true); slide.setBackgroundColor(0xfff9fcfb);
        LinearLayout body = column(); pad(body,20,24); body.setClickable(true);
        LinearLayout title = row(); title.addView(text("晴屿桌面",22,INK,true),stretch());
        title.addView(action("关闭",false,this::closeDrawer)); body.addView(title,F,W); gap(body,26);
        body.addView(text(prefs.getString("name",""),19,INK,true)); gap(body,6);
        String alias = prefs.getString("alias", "");
        body.addView(text(alias.isEmpty() ? "本地桌面" : alias,14,FAINT,false)); gap(body,32);
        body.addView(text("桌面设置",14,FAINT,true)); gap(body,10);
        body.addView(action("学校信息与设备别名",false,() -> navigate(Page.SCHOOL)),F,W); gap(body,10);
        body.addView(action("第二屏应用管理",true,() -> navigate(Page.PICKER)),F,W); gap(body,24);
        body.addView(text("仅显示系统允许启动的应用。应用的显示偏好保存在本机。",13,FAINT,false));
        slide.addView(body,F,W);
        int span = Math.min(dp(360), dp(width()-32));
        drawer.addView(slide,new FrameLayout.LayoutParams(span,F,Gravity.START)); root.addView(drawer,F,F);
        slide.setTranslationX(-span); slide.animate().translationX(0).setDuration(190).start();
    }

    private void closeDrawer() { if (drawer != null) root.removeView(drawer); drawer = null; }

    @Override public void onBackPressed() {
        if (drawer != null) closeDrawer();
        else if (page == Page.SCHOOL || page == Page.PICKER) done();
        else if (page == Page.APPS) navigate(Page.HOME);
        else if (!getIntent().hasCategory(Intent.CATEGORY_HOME)) super.onBackPressed();
    }

    @Override public boolean dispatchTouchEvent(MotionEvent ev) {
        float dx = ev.getX()-startX, dy = ev.getY()-startY;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                startX = ev.getX(); startY = ev.getY();
                swipe = (page == Page.HOME || page == Page.APPS) && drawer == null;
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                swipe = false; break;
            case MotionEvent.ACTION_MOVE:
                if (Math.abs(dy) > dp(24) && Math.abs(dy) > Math.abs(dx)) swipe = false;
                break;
            case MotionEvent.ACTION_UP:
                if (swipe && drawer == null && Math.abs(dx) > dp(62) && Math.abs(dx) > 1.6f*Math.abs(dy)
                        && (page == Page.HOME || page == Page.APPS)) {
                    MotionEvent cancel = MotionEvent.obtain(ev); cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(cancel); cancel.recycle();
                    if (dx < 0 && page == Page.HOME) navigate(Page.APPS);
                    else if (dx > 0 && page == Page.APPS) navigate(Page.HOME);
                    else if (dx > 0 && startX < dp(70)) openDrawer();
                    return true;
                }
                break;
        }
        return super.dispatchTouchEvent(ev);
    }
}
