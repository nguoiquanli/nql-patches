// SPDX-License-Identifier: GPL-3.0-only
package cv.nguoiquanli.nqlpatches.extension.botslab;

import android.app.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

final class SettingsPage {
    private static final int TEAL=0xff00c5bd;
    private final Activity activity;
    private final boolean vi, dark;
    private final Set<String> original, pending;
    private final int ink, muted, surface, background;
    private final Dialog dialog;
    private TextView save;
    private boolean busy;
    private final List<Switch> switches=new ArrayList<>();

    SettingsPage(Activity a, Set<String> off, boolean darkSurface) {
        activity=a;
        vi=Settings.vi(a);
        dark=darkSurface && (a.getWindow().getDecorView().getSystemUiVisibility()
                & View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR)==0;
        ink=dark?0xfff4f4f5:0xff303134;
        muted=dark?0xffadb3b8:0xff686d72;
        surface=dark?0xff242628:Color.WHITE;
        background=dark?0xff141516:0xfff3f4f5;
        original=off;
        pending=new HashSet<>(off);
        dialog=new Dialog(a,dark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar);
        dialog.setOwnerActivity(a);
    }
    private int dp(int n) { return Math.round(n*activity.getResources().getDisplayMetrics().density); }
    private String tr(String vn,String en) { return vi?vn:en; }
    private LinearLayout column() {
        LinearLayout l=new LinearLayout(dialog.getContext());
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }
    private TextView label(String text,int size,int color,boolean bold) {
        TextView v=new TextView(dialog.getContext());
        v.setText(text); v.setTextColor(color); v.setTextSize(size);
        v.setGravity(Gravity.CENTER_VERTICAL);
        if (bold) v.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        return v;
    }
    private void ripple(View v) {
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x2200b9b0),null,new ColorDrawable(Color.WHITE)));
    }
    private void update() {
        boolean dirty=!original.equals(pending);
        save.setEnabled(dirty && !busy);
        save.setAlpha(dirty?1f:0.48f);
        save.setText(busy?tr("Đang lưu…","Saving…"):tr("Lưu","Save"));
    }
    private void item(LinearLayout list,Choices c) {
        LinearLayout row=new LinearLayout(dialog.getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(58));
        row.setPadding(dp(16),dp(10),dp(12),dp(10));
        TextView text=label(vi?c.vi:c.en,16,ink,true);
        text.setPadding(0,0,dp(12),0);
        row.addView(text,new LinearLayout.LayoutParams(0,-2,1));
        Switch control=new Switch(dialog.getContext());
        control.setShowText(false);
        control.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
        control.setTrackTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},
                new int[]{TEAL,dark?0xff55595e:0xffc8ccd0}));
        control.setChecked(!pending.contains(c.id));
        control.setContentDescription(text.getText());
        control.setOnCheckedChangeListener((button,on) -> {
            if (on) pending.remove(c.id); else pending.add(c.id);
            update();
        });
        switches.add(control);
        row.addView(control);
        ripple(row);
        row.setOnClickListener(v -> { if (!busy) control.toggle(); });
        list.addView(row,-1,-2);
    }

    Dialog show() {
        Window w=dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(background));
        w.setStatusBarColor(surface);
        w.setNavigationBarColor(background);
        if (!dark) w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        LinearLayout root=column();
        root.setBackgroundColor(background);
        if (Build.VERSION.SDK_INT>=29) w.getDecorView().setForceDarkAllowed(false);
        root.setFitsSystemWindows(true);
        LinearLayout top=new LinearLayout(dialog.getContext());
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(surface);
        top.setMinimumHeight(dp(56));
        View back=new View(dialog.getContext()) {
            private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            protected void onDraw(Canvas c) {
                p.setColor(ink); p.setStrokeWidth(dp(2)); p.setStrokeCap(Paint.Cap.ROUND);
                int x=getWidth()/2, y=getHeight()/2;
                c.drawLine(x+dp(3),y-dp(8),x-dp(5),y,p);
                c.drawLine(x-dp(5),y,x+dp(3),y+dp(8),p);
            }
        };
        ripple(back);
        back.setContentDescription(tr("Quay lại","Back"));
        back.setFocusable(true);
        back.setOnClickListener(v -> leave());
        top.addView(back,dp(54),dp(54));
        TextView title=label(tr("Tùy chọn bản vá","Patch settings"),19,ink,true);
        title.setGravity(Gravity.CENTER);
        top.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        save=label("",16,dark?0xff30dbce:0xff007f78,true);
        save.setPadding(dp(12),0,dp(12),0);
        save.setGravity(Gravity.CENTER);
        save.setMinWidth(dp(60));
        ripple(save);
        save.setOnClickListener(v -> confirm(false));
        top.addView(save,-2,dp(54));
        root.addView(top,-1,-2);
        ScrollView scroll=new ScrollView(dialog.getContext());
        LinearLayout content=column();
        content.setPadding(dp(16),0,dp(16),dp(32));
        scroll.addView(content,-1,-2);
        int count=0;
        for (int i=0;i<Choices.GROUPS.length;i++) {
            LinearLayout card=column();
            for (Choices c:Choices.ALL) if (c.group==i && Settings.available(c)) { item(card,c); count++; }
            if (card.getChildCount()==0) continue;
            TextView section=label(Choices.GROUPS[i][vi?0:1],14,muted,true);
            section.setPadding(dp(4),dp(22),0,dp(9));
            content.addView(section);
            GradientDrawable shape=new GradientDrawable();
            shape.setColor(surface); shape.setCornerRadius(dp(16));
            card.setBackground(shape);
            card.setClipToOutline(true);
            content.addView(card,-1,-2);
        }
        String note=count==0?tr("Chưa có bản vá có thể tùy chỉnh.","No configurable patches installed."):
            tr("Bật công tắc để áp dụng bản vá. Thay đổi có hiệu lực khi mở lại Botslab.",
               "Turn on a switch to apply that patch. Changes take effect when you reopen Botslab.");
        TextView footer=label(note,14,muted,false);
        footer.setPadding(dp(4),dp(20),dp(4),0);
        content.addView(footer);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        dialog.setContentView(root);
        dialog.setCancelable(false);
        dialog.setOnKeyListener((d,key,event) -> {
            if (key!=KeyEvent.KEYCODE_BACK) return false;
            if (event.getAction()==KeyEvent.ACTION_UP) leave();
            return true;
        });
        update();
        dialog.show();
        w.setLayout(-1,-1);
        if (Build.VERSION.SDK_INT>=33) Api33.back(dialog,this::leave);
        return dialog;
    }
    private static class Api33 {
        static void back(Dialog d,Runnable close) {
            d.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0,close::run);
        }
    }
    private void leave() {
        if (busy) return;
        if (pending.equals(original)) dialog.dismiss(); else confirm(true);
    }
    private TextView action(String title,int color) {
        TextView button=label(title,16,color,true);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(52));
        button.setPadding(dp(10),dp(10),dp(10),dp(10));
        button.setFocusable(true);
        ripple(button);
        return button;
    }
    private void confirm(boolean leaving) {
        if (busy) return;
        Dialog prompt=new Dialog(dialog.getContext(),dark?android.R.style.Theme_Material_Dialog_NoActionBar:
                android.R.style.Theme_Material_Light_Dialog_NoActionBar);
        prompt.setOwnerActivity(activity);
        Window window=prompt.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setDimAmount(0.42f);
        if (Build.VERSION.SDK_INT>=29) window.getDecorView().setForceDarkAllowed(false);
        LinearLayout card=column();
        GradientDrawable shape=new GradientDrawable();
        shape.setColor(surface);
        shape.setCornerRadius(dp(20));
        card.setBackground(shape);
        card.setClipToOutline(true);
        TextView heading=label(tr("Lưu và đóng Botslab?","Save and close Botslab?"),18,ink,true);
        heading.setGravity(Gravity.CENTER);
        heading.setPadding(dp(20),dp(24),dp(20),dp(10));
        card.addView(heading,-1,-2);
        TextView message=label(tr("Phiên xem camera sẽ dừng. Mở lại Botslab để áp dụng thay đổi.",
                "Camera viewing will stop. Reopen Botslab to apply your changes."),15,muted,false);
        message.setGravity(Gravity.CENTER);
        message.setPadding(dp(22),0,dp(22),dp(22));
        card.addView(message,-1,-2);
        int line=dark?0xff393b3e:0xffe9ebed;
        View rule=new View(dialog.getContext());
        rule.setBackgroundColor(line);
        card.addView(rule,-1,1);
        LinearLayout buttons=new LinearLayout(dialog.getContext());
        TextView cancel=action(leaving?tr("Bỏ thay đổi","Discard"):tr("Hủy","Cancel"),muted);
        TextView accept=action(tr("Lưu và đóng","Save and close"),dark?0xff30dbce:0xff007f78);
        cancel.setOnClickListener(v -> { prompt.dismiss(); if (leaving) dialog.dismiss(); });
        accept.setOnClickListener(v -> { prompt.dismiss(); commit(); });
        buttons.addView(cancel,new LinearLayout.LayoutParams(0,-1,1));
        View divider=new View(dialog.getContext());
        divider.setBackgroundColor(line);
        buttons.addView(divider,1,-1);
        buttons.addView(accept,new LinearLayout.LayoutParams(0,-1,1));
        card.addView(buttons,-1,-2);
        ScrollView container=new ScrollView(dialog.getContext());
        container.addView(card,-1,-2);
        prompt.setContentView(container);
        prompt.setCanceledOnTouchOutside(true);
        prompt.show();
        window.setLayout(Math.min(dp(352),Math.round(dialog.getWindow().getDecorView().getWidth()*0.87f)),-2);
    }
    private void commit() {
        busy=true;
        update();
        for (Switch s:switches) s.setEnabled(false);
        Set<String> next=new HashSet<>(pending);
        new Thread(() -> {
            try {
                Settings.save(next);
                activity.runOnUiThread(() -> {
                    if (!dialog.isShowing()) return;
                    dialog.dismiss();
                    activity.finishAffinity();
                    new Handler(Looper.getMainLooper()).postDelayed(() ->
                        android.os.Process.killProcess(android.os.Process.myPid()),300);
                });
            } catch (Exception e) {
                activity.runOnUiThread(() -> {
                    if (!dialog.isShowing()) return;
                    busy=false;
                    update();
                    for (Switch s:switches) s.setEnabled(true);
                    Toast.makeText(activity,tr("Không lưu được. Hãy kiểm tra dung lượng trống.",
                            "Could not save. Check available storage."),Toast.LENGTH_LONG).show();
                });
            }
        },"BotslabSettings").start();
    }
}
