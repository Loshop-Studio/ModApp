package org.localcampus.desk;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;

final class IconGrid extends BaseAdapter {
    private final DeskActivity ui;
    private final AppCatalog catalog;
    private final List<String> keys;

    IconGrid(DeskActivity ui, AppCatalog catalog, List<String> keys) {
        this.ui = ui; this.catalog = catalog; this.keys = keys;
    }
    @Override public int getCount() { return keys.size(); }
    @Override public AppCatalog.Entry getItem(int pos) { return catalog.entries.get(keys.get(pos)); }
    @Override public long getItemId(int pos) { return pos; }
    @Override public View getView(int pos, View old, ViewGroup parent) {
        LinearLayout tile = (LinearLayout) old;
        if (tile == null) {
            tile = ui.column(); tile.setGravity(Gravity.CENTER);
            tile.setLayoutParams(new AbsListView.LayoutParams(DeskUi.F,ui.dp(100)));
            tile.addView(new ImageView(ui),ui.dp(52),ui.dp(52)); ui.gap(tile,8);
            TextView label = ui.single("",14,DeskUi.INK,true); label.setGravity(Gravity.CENTER);
            tile.addView(label,DeskUi.F,DeskUi.W);
        }
        AppCatalog.Entry entry = getItem(pos);
        ((ImageView)tile.getChildAt(0)).setImageDrawable(entry.icon(ui.getPackageManager()));
        ((TextView)tile.getChildAt(2)).setText(entry.label);
        return tile;
    }
}
