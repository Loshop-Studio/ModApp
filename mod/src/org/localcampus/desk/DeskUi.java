package org.localcampus.desk;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.Consumer;

abstract class DeskUi extends Activity {
    static final int F = ViewGroup.LayoutParams.MATCH_PARENT, W = ViewGroup.LayoutParams.WRAP_CONTENT;
    static final int INK = 0xff123b40, FAINT = 0xff486b6a, JADE = 0xff11675e,
            ICE = 0xffe5f2ef, WHITE = 0xffffffff, RED = 0xffa5321c;

    int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    int width() { return getResources().getConfiguration().screenWidthDp; }
    int height() { return getResources().getConfiguration().screenHeightDp; }
    int margin() { return width() < 580 ? 16 : 32; }
    void pad(View view, int x, int y) { view.setPadding(dp(x), dp(y), dp(x), dp(y)); }
    GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    void surface(View view, int fill, int radius) {
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x242c827a),
                shape(fill, radius), shape(WHITE, radius)));
    }
    LinearLayout column() {
        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); return box;
    }
    LinearLayout row() {
        LinearLayout line = new LinearLayout(this); line.setGravity(Gravity.CENTER_VERTICAL); return line;
    }
    LinearLayout.LayoutParams stretch() { return new LinearLayout.LayoutParams(0, W, 1); }
    LinearLayout.LayoutParams grow() { return new LinearLayout.LayoutParams(F, 0, 1); }
    void gap(LinearLayout box, int size) { box.addView(new View(this), dp(size), dp(size)); }
    TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return t;
    }
    TextView single(String s, int size, int color, boolean bold) {
        TextView t = text(s,size,color,bold); t.setSingleLine(); t.setEllipsize(TextUtils.TruncateAt.END); return t;
    }
    TextView action(String label, boolean primary, Runnable onClick) {
        TextView t = single(label,15,primary ? WHITE : JADE,true);
        t.setGravity(Gravity.CENTER); t.setMinHeight(dp(46)); pad(t,16,9);
        surface(t,primary ? JADE : ICE,15);
        t.setOnClickListener(v -> onClick.run()); t.setFocusable(true);
        return t;
    }
    EditText field(String hint) {
        EditText field = new EditText(this); field.setHint(hint); field.setTextSize(15);
        field.setTextColor(INK); field.setHintTextColor(0xff557572);
        GradientDrawable d = shape(0xfff5f9f8,14); d.setStroke(dp(1),0xffbbd5cf);
        field.setBackground(d); field.setSingleLine(true); pad(field,14,12); field.setSaveEnabled(false);
        if (android.os.Build.VERSION.SDK_INT >= 26) field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        return field;
    }
    void changed(EditText field, Consumer<String> change) {
        field.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) { }
            public void afterTextChanged(Editable s) { change.accept(s.toString()); }
        });
    }
}
