package com.arif.musicplayer;

import android.app.Activity;
import android.Manifest;
import android.content.pm.PackageManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;

public class MainActivity extends Activity {
    private static final int PICK_AUDIO = 41;
    private final ArrayList<String> uris = new ArrayList<>();
    private final ArrayList<String> titles = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private TextView nowPlaying;
    private int currentIndex = -1;
    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if ("com.arif.musicplayer.STATE".equals(intent.getAction())) {
                String title = intent.getStringExtra("title");
                boolean playing = intent.getBooleanExtra("playing", false);
                nowPlaying.setText((playing ? "▶  " : "Ⅱ  ") + (title == null ? "Nothing playing" : title));
            }
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(12, 16, 24));
        getWindow().setNavigationBarColor(Color.rgb(12, 16, 24));
        loadLibrary();
        buildScreen();
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 52);
        }
        IntentFilter filter = new IntentFilter("com.arif.musicplayer.STATE");
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(receiver, filter);
    }

    private GradientDrawable background(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(radius); return d;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private Button button(String label) {
        Button b = new Button(this); b.setText(label); b.setAllCaps(false);
        b.setTextColor(Color.WHITE); b.setBackground(background(Color.rgb(38, 91, 160), 24));
        return b;
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(22, 28, 22, 16);
        root.setBackgroundColor(Color.rgb(12, 16, 24));
        TextView heading = text("My Music", 30, Color.WHITE, true);
        root.addView(heading);
        TextView sub = text("Your music. Stored on your phone. No internet needed.", 14, Color.LTGRAY, false);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2); sp.topMargin = 5;
        root.addView(sub, sp);

        Button add = button("+  Add music from phone");
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, -2); ap.topMargin = 22;
        root.addView(add, ap);
        add.setOnClickListener(v -> pickAudio());

        nowPlaying = text("Select a song to start listening", 15, Color.WHITE, true);
        nowPlaying.setPadding(14, 16, 14, 16);
        nowPlaying.setBackground(background(Color.rgb(28, 35, 48), 16));
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2); np.topMargin = 18;
        root.addView(nowPlaying, np);

        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER); controls.setOrientation(LinearLayout.HORIZONTAL);
        Button prev = button("⏮"); Button play = button("▶ / Ⅱ"); Button next = button("⏭");
        controls.addView(prev, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(0, -2, 1); pp.setMargins(8,0,8,0);
        controls.addView(play, pp);
        controls.addView(next, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2); cp.topMargin = 12;
        root.addView(controls, cp);
        prev.setOnClickListener(v -> playAt(Math.max(0, currentIndex - 1)));
        next.setOnClickListener(v -> playAt(currentIndex < 0 ? 0 : (currentIndex + 1) % Math.max(1, uris.size())));
        play.setOnClickListener(v -> {
            Intent i = new Intent(this, MusicPlaybackService.class);
            i.setAction(MusicPlaybackService.ACTION_TOGGLE);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
        });

        TextView libraryTitle = text("OFFLINE LIBRARY", 12, Color.rgb(150, 170, 195), true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = 22; lp.bottomMargin = 8;
        root.addView(libraryTitle, lp);
        ListView list = new ListView(this);
        list.setDivider(new android.graphics.drawable.ColorDrawable(Color.rgb(43, 52, 68)));
        list.setDividerHeight(1);
        adapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, titles) {
            @Override public View getView(int position, View convertView, android.view.ViewGroup parent) {
                TextView row = (TextView) super.getView(position, convertView, parent);
                row.setTextColor(Color.WHITE); row.setTextSize(15); row.setPadding(12, 14, 12, 14);
                row.setBackgroundColor(Color.TRANSPARENT); return row;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, position, id) -> playAt(position));
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }

    private void pickAudio() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("audio/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(intent, PICK_AUDIO);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK_AUDIO || resultCode != RESULT_OK || data == null) return;
        int flags = data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            if (data.getClipData() != null) {
                for (int n = 0; n < data.getClipData().getItemCount(); n++) addUri(data.getClipData().getItemAt(n).getUri(), flags);
            } else if (data.getData() != null) addUri(data.getData(), flags);
        } catch (Exception ignored) {}
        saveLibrary(); adapter.notifyDataSetChanged();
    }

    private void addUri(Uri uri, int flags) {
        try { getContentResolver().takePersistableUriPermission(uri, flags & Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Exception ignored) {}
        String key = uri.toString();
        if (uris.contains(key)) return;
        String name = key;
        try {
            android.database.Cursor c = getContentResolver().query(uri, null, null, null, null);
            if (c != null) {
                int col = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (c.moveToFirst() && col >= 0) name = c.getString(col);
                c.close();
            }
        } catch (Exception ignored) {}
        uris.add(key); titles.add(name);
    }

    private void playAt(int index) {
        if (index < 0 || index >= uris.size()) return;
        currentIndex = index;
        Intent i = new Intent(this, MusicPlaybackService.class);
        i.setAction(MusicPlaybackService.ACTION_PLAY_QUEUE);
        i.putStringArrayListExtra("uris", uris);
        i.putStringArrayListExtra("titles", titles);
        i.putExtra("index", index);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
        nowPlaying.setText("▶  " + titles.get(index));
    }

    private void loadLibrary() {
        SharedPreferences p = getSharedPreferences("library", MODE_PRIVATE);
        try {
            JSONArray a = new JSONArray(p.getString("items", "[]"));
            for (int n = 0; n < a.length(); n++) {
                JSONObject o = a.getJSONObject(n);
                uris.add(o.getString("uri")); titles.add(o.getString("title"));
            }
        } catch (Exception ignored) {}
    }

    private void saveLibrary() {
        JSONArray a = new JSONArray();
        try {
            for (int n = 0; n < uris.size(); n++) {
                JSONObject o = new JSONObject(); o.put("uri", uris.get(n)); o.put("title", titles.get(n)); a.put(o);
            }
        } catch (Exception ignored) {}
        getSharedPreferences("library", MODE_PRIVATE).edit().putString("items", a.toString()).apply();
    }

    @Override protected void onDestroy() {
        try { unregisterReceiver(receiver); } catch (Exception ignored) {}
        super.onDestroy();
    }
}
