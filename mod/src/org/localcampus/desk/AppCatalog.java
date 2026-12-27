package org.localcampus.desk;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;

/** Component keys distinguish multiple launchable activities in one package. */
final class AppCatalog {
    static final class Entry {
        final String key, label, pkg;
        final ResolveInfo info;

        Entry(ResolveInfo item, PackageManager pm) {
            info = item;
            pkg = item.activityInfo.packageName;
            key = new ComponentName(pkg, item.activityInfo.name).flattenToString();
            CharSequence title = item.loadLabel(pm);
            label = title == null ? pkg : title.toString().replaceAll("[\\p{Cc}\\p{Cf}]", " ").trim();
        }
        Drawable icon(PackageManager pm) {
            try { return info.loadIcon(pm); }
            catch (RuntimeException removed) { return pm.getDefaultActivityIcon(); }
        }
    }

    final LinkedHashMap<String, Entry> entries = new LinkedHashMap<>();

    static AppCatalog load(Context context) {
        PackageManager pm = context.getPackageManager();
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<Entry> result = new ArrayList<>();
        for (ResolveInfo item : pm.queryIntentActivities(query, 0)) {
            if (item.activityInfo == null || !item.activityInfo.exported || !item.activityInfo.enabled
                    || !item.activityInfo.applicationInfo.enabled
                    || (item.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SUSPENDED) != 0
                    || context.getPackageName().equals(item.activityInfo.packageName)) continue;
            String permission = item.activityInfo.permission;
            if (permission != null && context.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) continue;
            result.add(new Entry(item,pm));
        }
        Collator locale = Collator.getInstance(Locale.getDefault());
        Collections.sort(result, (a, b) -> {
            int diff = locale.compare(a.label, b.label);
            return diff != 0 ? diff : a.key.compareTo(b.key);
        });
        AppCatalog catalog = new AppCatalog();
        for (Entry item : result) catalog.entries.put(item.key,item);
        return catalog;
    }

    ArrayList<String> selected(SharedPreferences prefs) {
        String stored = prefs.getString("selection",null);
        if (stored == null) return new ArrayList<>(entries.keySet());
        ArrayList<String> active = new ArrayList<>();
        try {
            JSONArray json = new JSONArray(stored);
            for (int n = 0; n < json.length(); n++) {
                String key = json.optString(n);
                if (entries.containsKey(key) && !active.contains(key)) active.add(key);
            }
        } catch (JSONException malformed) {
            // A malformed preference must not silently make hidden icons visible.
            active.clear();
        }
        return active;
    }
}
