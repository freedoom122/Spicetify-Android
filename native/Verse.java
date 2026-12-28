// SPDX-License-Identifier: GPL-3.0-only
package app.spicetify.extension.spotify.extensions;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.regex.*;

final class Verse extends Port {
    static final String ID = "veyrion_verse";
    private final PlayerBridge.StateListener listener = state -> {};
    Verse() {
        super(ID, null, "Verse · synced lyrics",
            "Open a song’s Spicetify menu to add your own LRC text and follow the current line.");
    }

    @Override synchronized void onSwitch(Context context, boolean on) {
        if (on && Extensions.isOn(context, ID)) PlayerBridge.addStateListener(listener);
        else PlayerBridge.removeStateListener(listener);
    }

    @Override List<Action> trackActions(String uri) {
        if (uri == null || !uri.startsWith("spotify:track:")) return Collections.emptyList();
        return Collections.singletonList(new Action("Synced lyrics", activity -> show(activity, uri)));
    }

    private static final Pattern TIME = Pattern.compile("\\[(\\d{1,3}):([0-5]\\d)(?:[.:](\\d{1,3}))?\\]");
    static TreeMap<Long,String> parse(String text) {
        TreeMap<Long,String> result = new TreeMap<>();
        for (String line : text.split("\\r?\\n")) {
            Matcher m = TIME.matcher(line.trim());
            List<Long> tags = new ArrayList<>();
            int end = 0;
            while (m.find() && tags.size() < 32) {
                if (m.start() != end) break;
                String frac = m.group(3);
                long millis = 60000L * Integer.parseInt(m.group(1)) + 1000L * Integer.parseInt(m.group(2));
                if (frac != null) millis += Integer.parseInt((frac+"00").substring(0,3));
                tags.add(millis);
                end = m.end();
            }
            String words = line.trim().substring(end).trim();
            for (Long time : tags) result.put(time, words);
        }
        return result;
    }

    private static TextView label(Activity a, String caption, int size, int color) {
        TextView t = new TextView(a);
        t.setText(caption);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0,16,0,16);
        return t;
    }

    private static void edit(Activity a, String uri, SharedPreferences prefs) {
        EditText input = new EditText(a);
        input.setHint("[00:01.00] First line\n[00:04.50] Second line");
        input.setMinLines(4);
        input.setMaxLines(10);
        input.setGravity(Gravity.TOP);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(48000)});
        input.setText(prefs.getString(uri,""));
        AlertDialog dialog = new AlertDialog.Builder(a).setTitle("Paste timed lyrics")
            .setView(input).setNegativeButton("Cancel",null)
            .setNeutralButton("Clear",(d,b)->prefs.edit().remove(uri).remove(uri+".shift").apply())
            .setPositiveButton("Save",null).create();
        dialog.show();
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            String text = input.getText().toString();
            if (parse(text).isEmpty()) { input.setError("Use [mm:ss.xx] before each line"); return; }
            prefs.edit().putString(uri,text).apply();
            dialog.dismiss();
            show(a,uri);
        });
    }

    private static void show(Activity a, String uri) {
        if (a.isFinishing() || a.isDestroyed()) return;
        SharedPreferences prefs = a.getSharedPreferences(ID, Context.MODE_PRIVATE);
        TreeMap<Long,String> lyrics = parse(prefs.getString(uri,""));
        if (lyrics.isEmpty()) { edit(a,uri,prefs); return; }
        Dialog d = new Dialog(a,android.R.style.Theme_Material_NoActionBar);
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        int pad = (int)(22*a.getResources().getDisplayMetrics().density);
        body.setPadding(pad,pad,pad,pad);
        body.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0xff18433f,0xff121523,0xff0a0c11}));
        TextView status=label(a,"VERSE",14,0xff92f3d9);
        body.addView(status);
        LinearLayout lines = new LinearLayout(a);
        lines.setGravity(Gravity.CENTER_VERTICAL);
        lines.setOrientation(LinearLayout.VERTICAL);
        TextView prev=label(a,"",19,0xff8eaba8), now=label(a,"",30,Color.WHITE), next=label(a,"",19,0xff8eaba8);
        for (TextView t : new TextView[]{prev,now,next}) {
            t.setMaxLines(t==now?5:2);
            t.setEllipsize(TextUtils.TruncateAt.END);
            lines.addView(t);
        }
        body.addView(lines,new LinearLayout.LayoutParams(-1,0,1));
        int[] shift = {prefs.getInt(uri+".shift",0)};
        TextView timing=label(a,"Offset "+shift[0]+" ms",13,0xff92f3d9);
        body.addView(timing);
        LinearLayout controls = new LinearLayout(a);
        for (String name : new String[]{"−250","+250","Edit","Done"}) {
            Button b = new Button(a);
            b.setText(name); b.setTextSize(13); b.setAllCaps(false); b.setPadding(0,0,0,0);
            b.setOnClickListener(v -> {
                if ("Done".equals(name)) d.dismiss();
                else if ("Edit".equals(name)) { d.dismiss();edit(a,uri,prefs); }
                else {
                    shift[0]=Math.max(-30000,Math.min(30000,shift[0]+(name.startsWith("+")?250:-250)));
                    prefs.edit().putInt(uri+".shift",shift[0]).apply();
                    timing.setText("Offset "+shift[0]+" ms");
                }
            });
            controls.addView(b,new LinearLayout.LayoutParams(0,-2,1));
        }
        body.addView(controls);
        d.setContentView(body);
        Runnable tick = new Runnable(){
            Long shown;
            boolean first=true;
            @Override public void run(){
                if (!d.isShowing() || a.isDestroyed() || a.isFinishing()) return;
                if (!Extensions.isOn(a,ID)) { d.dismiss();return; }
                Esperanto.PlayerState state=PlayerBridge.lastState();
                boolean match=state!=null && uri.equals(state.trackUri) && !state.advertisement;
                String info=match ? (state.title==null?"Verse":state.title)+(state.paused?" · Paused":"") : "Play this track to sync";
                if (!info.contentEquals(status.getText())) status.setText(info);
                Long key=match?lyrics.floorKey(state.positionAt(System.currentTimeMillis())+shift[0]):null;
                if (first || !Objects.equals(shown,key)) {
                    first=false;shown=key;
                    Long before=key==null?null:lyrics.lowerKey(key);
                    Long after=key==null?lyrics.firstKey():lyrics.higherKey(key);
                    prev.setText(before==null?"":lyrics.get(before));
                    now.setText(key==null?"♪":lyrics.get(key));
                    next.setText(after==null?"":lyrics.get(after));
                    now.setAlpha(0.45f);now.setTranslationY(12f);
                    now.animate().alpha(1).translationY(0).setDuration(180).start();
                }
                body.postDelayed(this,150);
            }
        };
        d.setOnDismissListener(dialog -> body.removeCallbacks(tick));
        d.show();
        body.post(tick);
    }
}
