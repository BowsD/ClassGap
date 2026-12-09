package com.example.classgap;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

final class DashboardSurface {
    static final int INK = 0xFF142750;
    static final int MUTED = 0xFF526385;
    static final int BLUE = 0xFF244BD7;
    static final int ACCENT_BLUE = 0xFF075985;
    static final int SOFT_ACCENT_BLUE = 0xFFE8F5FF;
    static final int ACCENT_BLUE_GRADIENT_START = 0xFF113660;
    static final int WHITE = Color.WHITE;
    private final Typeface font;

    private final Context context;
    private final boolean dark;

    DashboardSurface(Context context) {
        this.context = context;
        this.font = context.getResources().getFont(R.font.classgap_type);
        dark = (context.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    boolean isDark() {
        return dark;
    }

    int foreground(int color) {
        switch (color) {
            case INK:
            case 0xFF152651:
                return context.getColor(R.color.cg_ink);
            case MUTED:
            case 0xFF4F6284:
                return context.getColor(R.color.cg_muted);
            case BLUE:
                return context.getColor(R.color.cg_blue);
            case ACCENT_BLUE:
                return context.getColor(R.color.cg_accent_blue);
            case 0xFF854A00:
            case 0xFF795000:
                return context.getColor(R.color.cg_error);
            default:
                return color;
        }
    }

    private int surfaceColor(int fill) {
        if (fill == SOFT_ACCENT_BLUE) return context.getColor(R.color.cg_soft_accent_blue);
        if (fill == WHITE) return context.getColor(R.color.cg_surface);
        if (!dark) return fill;
        switch (fill) {
            case 0xFFE3EDFF:
            case 0xFFE7EFFF:
            case 0xFFE8EEFF:
            case 0xFFE8EFFF:
            case 0xFFE9EFFF:
            case 0xFFE9F0FF:
            case 0xFFEEF3FF:
            case 0xFFF2F6FF:
            case 0xFFF4F8FF:
            case 0xFFF5F8FF:
            case 0xFFF8FAFF:
                return context.getColor(R.color.cg_soft_blue);
            default:
                return fill;
        }
    }

    private int actionFill(int fill) {
        switch (fill) {
            case BLUE: return context.getColor(R.color.cg_action_blue);
            case ACCENT_BLUE: return context.getColor(R.color.cg_action_accent_blue);
            default: return surfaceColor(fill);
        }
    }

    Typeface typeface() {
        return font;
    }

    int dp(float amount) {
        return Math.round(amount * context.getResources().getDisplayMetrics().density);
    }

    LinearLayout column() {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    LinearLayout row() {
        LinearLayout layout = new LinearLayout(context);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    LinearLayout alignTopRow() {
        LinearLayout layout = new LinearLayout(context);
        layout.setGravity(Gravity.TOP);
        return layout;
    }

    TextView text(String value, int size, int color, boolean bold) {
        TextView label = new TextView(context);
        label.setText(value);
        label.setTextSize(size);
        label.setTextColor(foreground(color));
        label.setTypeface(font, bold ? Typeface.BOLD : Typeface.NORMAL);
        return label;
    }

    private ImageView icon(String symbol, int size) {
        ImageView image = new ImageView(context);
        image.setImageDrawable(DashboardIcon.layered(symbol, dp(size)));
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        image.setScaleType(ImageView.ScaleType.CENTER);
        return image;
    }

    View iconBadge(String symbol, int background) {
        ImageView badge = icon(symbol, 24);
        badge.setBackground(shape(surfaceColor(background), 13));
        return badge;
    }

    LinearLayout panelHero(String title, String detail, String symbol) {
        LinearLayout header = hero(title, detail, symbol,
                context.getColor(R.color.cg_feature_start), context.getColor(R.color.cg_feature_end));
        header.setElevation(dp(3));
        return header;
    }

    private LinearLayout hero(String title, String detail, String symbol, int start, int end) {
        LinearLayout hero = row();
        GradientDrawable gradient = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{start, end});
        gradient.setCornerRadius(dp(22));
        hero.setBackground(gradient);
        hero.setPadding(dp(16), dp(16), dp(14), dp(16));
        LinearLayout titles = column();
        TextView heading = text(title, 25, WHITE, true);
        heading.setAccessibilityHeading(true);
        titles.addView(heading);
        if (detail != null) {
            TextView subtitle = text(detail, 13, 0xFFE4EDFF, false);
            subtitle.setPadding(0, dp(4), 0, 0);
            titles.addView(subtitle);
        }
        hero.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView mark = icon(symbol, 28);
        mark.setBackground(shape(0x28FFFFFF, 14));
        LinearLayout.LayoutParams markParams = new LinearLayout.LayoutParams(dp(47), dp(47));
        markParams.setMarginStart(dp(8));
        hero.addView(mark, markParams);
        return hero;
    }

    LinearLayout card(int padding) {
        return card(padding, WHITE);
    }

    LinearLayout card(int padding, int fill) {
        LinearLayout card = column();
        GradientDrawable border = shape(surfaceColor(fill), 16);
        border.setStroke(dp(1), context.getColor(R.color.cg_border));
        card.setBackground(border);
        card.setElevation(dp(1));
        card.setPadding(dp(padding), dp(padding), dp(padding), dp(padding));
        return card;
    }

    TextView section(String title) {
        TextView label = text(title, 17, INK, true);
        label.setAccessibilityHeading(true);
        return label;
    }

    LinearLayout metric(String value, String label, String symbol, int color, int fill) {
        LinearLayout cell = card(12, fill);
        LinearLayout heading = row();
        heading.addView(icon(symbol, 16), new LinearLayout.LayoutParams(dp(18), dp(18)));
        TextView caption = text(label, 12, color, true);
        caption.setPadding(dp(5), 0, 0, 0);
        heading.addView(caption, new LinearLayout.LayoutParams(0, -2, 1));
        cell.addView(heading);
        TextView amount = text(value, 21, INK, true);
        amount.setPadding(0, dp(4), 0, 0);
        cell.addView(amount);
        return cell;
    }

    TextView action(String label, String symbol, int textColor, int fill, Runnable click) {
        TextView action = text(label, 13, textColor, true);
        action.setGravity(Gravity.CENTER);
        action.setMinimumHeight(dp(48));
        action.setPadding(dp(8), dp(6), dp(8), dp(6));
        if (symbol != null) {
            action.setCompoundDrawablePadding(dp(5));
            action.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    new DashboardIcon(symbol, dp(16), foreground(textColor)), null, null, null);
        }
        action.setBackground(new RippleDrawable(ColorStateList.valueOf(dark ? 0x38B7CAFF : 0x282C53D9),
                shape(actionFill(fill), 13), shape(WHITE, 13)));
        action.setOnClickListener(view -> click.run());
        action.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Button.class.getName());
            }
        });
        return action;
    }

    TextView chip(String label, int color, int background) {
        TextView chip = text(label, 11, color, true);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(dp(7), dp(4), dp(7), dp(4));
        chip.setBackground(shape(surfaceColor(background), 9));
        return chip;
    }

    void makeClickable(View view, Runnable action) {
        view.setForeground(new RippleDrawable(ColorStateList.valueOf(dark ? 0x28B7CAFF : 0x20244BD7),
                null, shape(WHITE, 14)));
        view.setOnClickListener(v -> action.run());
    }

    void add(LinearLayout parent, View child, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(top);
        parent.addView(child, params);
    }

    void half(LinearLayout row, View child) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
        if (row.getChildCount() > 0) params.setMarginStart(dp(8));
        row.addView(child, params);
    }

    LinearLayout dialogContent() {
        LinearLayout body = column();
        body.setPadding(dp(18), dp(14), dp(18), dp(8));
        return body;
    }

    AlertDialog.Builder dialog(String title, String symbol, int accent, LinearLayout body) {
        int start = accent == ACCENT_BLUE ? ACCENT_BLUE_GRADIENT_START : 0xFF163379;
        LinearLayout heading = column();
        heading.setPadding(dp(12), dp(12), dp(12), 0);
        heading.addView(hero(title, null, symbol, start, accent));

        ScrollView scroll = new ScrollView(context);
        scroll.addView(body);
        GradientDrawable background = shape(context.getColor(R.color.cg_surface), 26);
        background.setStroke(dp(1), context.getColor(R.color.cg_border));
        return new MaterialAlertDialogBuilder(context)
                .setBackground(background)
                .setCustomTitle(heading)
                .setView(scroll);
    }

    AlertDialog showDialog(AlertDialog.Builder builder, int accent) {
        AlertDialog dialog = builder.show();
        Button primary = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        primary.setAllCaps(false);
        primary.setTypeface(font, Typeface.BOLD);
        primary.setTextColor(WHITE);
        primary.setBackgroundTintList(null);
        primary.setBackground(controlBackground(actionFill(accent)));
        primary.setPadding(dp(16), 0, dp(16), 0);
        for (int buttonId : new int[]{AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL}) {
            Button secondary = dialog.getButton(buttonId);
            secondary.setAllCaps(false);
            secondary.setTypeface(font, Typeface.BOLD);
            secondary.setTextColor(foreground(buttonId == AlertDialog.BUTTON_NEUTRAL ? 0xFF795000 : MUTED));
        }
        dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        return dialog;
    }

    void styleField(EditText field) {
        GradientDrawable background = shape(surfaceColor(0xFFF5F8FF), 12);
        background.setStroke(dp(1), context.getColor(R.color.cg_border));
        field.setBackgroundTintList(null);
        field.setBackground(background);
        field.setTypeface(font);
        field.setTextSize(15);
        field.setTextColor(foreground(INK));
        field.setHintTextColor(foreground(MUTED));
        field.setMinimumHeight(dp(48));
        field.setPadding(dp(12), dp(8), dp(12), dp(8));
    }

    void stylePicker(Button button, String symbol, int accent, int fill) {
        button.setAllCaps(false);
        button.setBackgroundTintList(null);
        button.setBackground(controlBackground(surfaceColor(fill)));
        button.setTextColor(foreground(accent));
        button.setTypeface(font, Typeface.BOLD);
        button.setTextSize(13);
        button.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        button.setMinimumHeight(dp(48));
        button.setPadding(dp(12), dp(6), dp(12), dp(6));
        button.setCompoundDrawablePadding(dp(9));
        button.setCompoundDrawablesRelativeWithIntrinsicBounds(
                new DashboardIcon(symbol, dp(17), foreground(accent)), null, null, null);
    }

    private RippleDrawable controlBackground(int fill) {
        return new RippleDrawable(ColorStateList.valueOf(dark ? 0x38B7CAFF : 0x282C53D9),
                shape(fill, 12), shape(WHITE, 12));
    }

    private GradientDrawable shape(int color, int cornerRadius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(cornerRadius));
        return background;
    }
}
