package org.localcampus.desk;

import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;
import org.json.JSONArray;
import static org.localcampus.desk.DeskUi.*;

/** Draft state is independent of the saved selection; Back and Cancel discard edits. */
final class Picker {
    private final DeskActivity ui;
    private final SharedPreferences prefs;
    private final ArrayList<String> picked;
    private final ArrayList<String> filtered = new ArrayList<>();
    private AppCatalog catalog;
    private String query = "";
    private boolean sorting;
    private TextView mode, bulk, summary, empty;
    private EditText search;
    private Rows rows;

    Picker(DeskActivity ui, SharedPreferences prefs, AppCatalog initial) {
        this.ui = ui; this.prefs = prefs; picked = initial.selected(prefs);
    }

    View create(AppCatalog updated) {
        catalog = updated; picked.retainAll(catalog.entries.keySet());
        LinearLayout page = ui.column(); ui.pad(page,ui.margin(),ui.height() < 480 ? 6 : 14);
        LinearLayout top = ui.row(); top.addView(ui.action("取消",false,ui::done)); ui.gap(top,10);
        top.addView(ui.single("第二屏应用",18,INK,true),ui.stretch());
        top.addView(ui.action("保存",true,() -> {
            prefs.edit().putString("selection",new JSONArray(picked).toString()).apply(); ui.done();
        }));
        page.addView(top,F,W); ui.gap(page,8);
        search = ui.field("搜索名称或包名"); search.setText(query);
        ui.changed(search, s -> { query=s; update(); }); page.addView(search,F,W);
        LinearLayout tools = ui.row();
        summary = ui.single("",14,FAINT,true); tools.addView(summary,ui.stretch());
        bulk = ui.action("",false,() -> {
            if (picked.containsAll(filtered)) picked.removeAll(filtered);
            else for (String id : filtered) if (!picked.contains(id)) picked.add(id);
            update();
        });
        mode = ui.action("",false,() -> {
            sorting = !sorting; search.clearFocus(); update();
            android.view.inputmethod.InputMethodManager ime = ui.getSystemService(android.view.inputmethod.InputMethodManager.class);
            if (ime != null) ime.hideSoftInputFromWindow(page.getWindowToken(),0);
        });
        ui.pad(bulk,10,6); ui.pad(mode,10,6); mode.setTextSize(14); bulk.setTextSize(14);
        tools.addView(bulk); ui.gap(tools,4); tools.addView(mode); page.addView(tools,F,W);
        ListView list = new ListView(ui); list.setBackground(ui.shape(WHITE,18));
        list.setDivider(null); list.setItemsCanFocus(true); list.setClipToPadding(false);
        rows = new Rows(); list.setAdapter(rows); page.addView(list,ui.grow());
        empty = ui.text("",15,FAINT,false); empty.setGravity(android.view.Gravity.CENTER);
        page.addView(empty,ui.grow()); list.setEmptyView(empty);
        update();
        return page;
    }

    private void update() {
        String term = query.trim().toLowerCase(Locale.ROOT);
        filtered.clear();
        if (sorting) filtered.addAll(picked);
        else for (AppCatalog.Entry item : catalog.entries.values()) {
            if (item.label.toLowerCase(Locale.ROOT).contains(term) || item.pkg.toLowerCase(Locale.ROOT).contains(term)) {
                filtered.add(item.key);
            }
        }
        summary.setText("已选 " + picked.size() + " / " + catalog.entries.size());
        mode.setText(sorting ? "返回选择" : "已选排序");
        search.setVisibility(sorting ? View.GONE : View.VISIBLE);
        bulk.setVisibility(sorting || filtered.isEmpty() ? View.GONE : View.VISIBLE);
        String scope = term.isEmpty() ? "" : "匹配项";
        bulk.setText((picked.containsAll(filtered) ? "清空" : "全选") + scope);
        empty.setText(sorting ? "还没选择应用" : "没有匹配的可启动应用");
        rows.notifyDataSetChanged();
    }

    private void move(String key, int offset) {
        int from = picked.indexOf(key), to = from + offset;
        if (from < 0 || to < 0 || to >= picked.size()) return;
        Collections.swap(picked,from,to); update();
    }

    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return filtered.size(); }
        @Override public AppCatalog.Entry getItem(int pos) { return catalog.entries.get(filtered.get(pos)); }
        @Override public long getItemId(int pos) { return pos; }
        @Override public int getViewTypeCount() { return 2; }
        @Override public int getItemViewType(int pos) { return sorting ? 1 : 0; }
        @Override public View getView(int pos, View old, ViewGroup parent) {
            Cell cell = old == null ? new Cell(sorting) : (Cell)old.getTag();
            cell.bind(getItem(pos),pos); return cell.row;
        }
    }

    private final class Cell {
        final LinearLayout row = ui.row();
        final ImageView icon = new ImageView(ui);
        final TextView title = ui.single("",16,INK,true), details = ui.single("",12,FAINT,false);
        TextView up, down;
        CheckBox check;
        String key;

        Cell(boolean ordering) {
            row.setTag(this); ui.pad(row,12,9); row.addView(icon,ui.dp(40),ui.dp(40)); ui.gap(row,12);
            LinearLayout labels = ui.column(); labels.addView(title,F,W); labels.addView(details,F,W);
            row.addView(labels,ui.stretch());
            if (ordering) {
                up = ui.action("↑",false,() -> move(key,-1)); down = ui.action("↓",false,() -> move(key,1));
                ui.pad(up,8,6); ui.pad(down,8,6); up.setTextSize(21); down.setTextSize(21);
                row.addView(up,ui.dp(46),W); ui.gap(row,6); row.addView(down,ui.dp(46),W);
            } else {
                check = new CheckBox(ui); check.setClickable(false); check.setFocusable(false);
                row.addView(check); row.setFocusable(true); ui.surface(row,WHITE,12);
                row.setOnClickListener(v -> { if (!picked.remove(key)) picked.add(key); update(); });
            }
        }

        void bind(AppCatalog.Entry entry, int pos) {
            key = entry.key; icon.setImageDrawable(entry.icon(ui.getPackageManager()));
            title.setText((check == null ? (pos+1) + ".  " : "") + entry.label); details.setText(entry.pkg);
            if (check != null) check.setChecked(picked.contains(entry.key));
            else {
                up.setContentDescription("上移 " + entry.label); down.setContentDescription("下移 " + entry.label);
                up.setEnabled(pos > 0); down.setEnabled(pos+1 < picked.size());
                up.setAlpha(up.isEnabled() ? 1 : .3f); down.setAlpha(down.isEnabled() ? 1 : .3f);
            }
        }
    }
}
