// The building blocks screens use to put together their user interface in code: texts, buttons and sizes, with the colours
// of colors.xml.
package it.marcopreti.fontivago;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.IntConsumer;

final class Ui {

    private Ui() {
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    // A large button with rounded corners: it must be possible to press it with gloves on. Primary (coloured) or secondary
    // (grey).
    static Button button(Context c, boolean primary) {
        Button b = new Button(c);
        b.setAllCaps(false);
        b.setTextSize(18);
        b.setMinHeight(dp(c, 60));
        b.setStateListAnimator(null);
        applyColors(b, primary);
        return b;
    }

    static void applyColors(Button b, boolean primary) {
        Context c = b.getContext();
        GradientDrawable background = new GradientDrawable();
        background.setColor(c.getColor(primary ? R.color.accent : R.color.secondary));
        background.setCornerRadius(dp(c, 16));
        b.setBackground(background);
        b.setTextColor(c.getColor(primary ? R.color.on_accent : R.color.text));
    }

    // A row of buttons with only one lit; "onChoice" receives the position of the one tapped.
    static LinearLayout choiceRow(Context c, String[] labels, int initial, int sp, int height, IntConsumer onChoice) {
        LinearLayout row = new LinearLayout(c);
        for (int i = 0; i < labels.length; i++) {
            int index = i;
            Button b = button(c, i == initial);
            b.setText(labels[i]);
            b.setTextSize(sp);
            b.setMaxLines(1);
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setMinHeight(0);
            b.setMinimumHeight(0);
            b.setPadding(0, 0, 0, 0);
            b.setOnClickListener(v -> {
                for (int j = 0; j < row.getChildCount(); j++) {
                    applyColors((Button) row.getChildAt(j), j == index);
                }
                onChoice.accept(index);
            });
            // More room for long words: otherwise they get cut off in a row of four.
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(c, height), labels[i].length() + 4);
            p.setMarginStart(i == 0 ? 0 : dp(c, 6));
            row.addView(b, p);
        }
        return row;
    }

    // A round button with a symbol: primary (coloured) or secondary (grey). Its size is set by whoever places it.
    static ImageButton roundButton(Context c, int icon, int description, boolean primary) {
        ImageButton b = new ImageButton(c);
        b.setImageResource(icon);
        b.setImageTintList(ColorStateList.valueOf(c.getColor(primary ? R.color.on_accent : R.color.text)));
        b.setContentDescription(c.getString(description));
        GradientDrawable background = new GradientDrawable();
        background.setShape(GradientDrawable.OVAL);
        background.setColor(c.getColor(primary ? R.color.accent : R.color.secondary));
        b.setBackground(background);
        return b;
    }

    // The top of a page: the arrow to go back and, next to it, the title. Android's "back" gesture is not enough: someone
    // without buttons at the bottom might not know how to leave.
    static LinearLayout header(Activity a, int title, Runnable onBack) {
        LinearLayout header = new LinearLayout(a);
        header.setGravity(Gravity.CENTER_VERTICAL);
        ImageButton arrow = roundButton(a, R.drawable.ic_back, R.string.back, false);
        arrow.setOnClickListener(v -> onBack.run());
        int side = dp(a, 48);
        header.addView(arrow, new LinearLayout.LayoutParams(side, side));
        TextView t = text(a, 24, R.color.text, true);
        t.setText(title);
        t.setPadding(dp(a, 16), 0, 0, 0);
        header.addView(t);
        return header;
    }

    static TextView text(Context c, int sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setTextSize(sp);
        t.setTextColor(c.getColor(color));
        if (bold) {
            t.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return t;
    }

    // Full width, with a gap from whatever is above.
    static LinearLayout.LayoutParams withTopMargin(Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(c, 12);
        return p;
    }

    static int dp(Context c, int value) {
        return Math.round(value * c.getResources().getDisplayMetrics().density);
    }
}
