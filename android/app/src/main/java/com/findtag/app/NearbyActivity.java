package com.findtag.app;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class NearbyActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private RadarView radar;
    private TextView heading, detail, note;
    private LinearLayout list;
    private Button watch;
    private String selected = "";
    private String listed = ""; // ids of the cards on screen
    private boolean arWanted;   // open the camera screen once watching has started

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            draw();
            handler.postDelayed(this, 700);
        }
    };

    /** One row in the list of tags. */
    private static final class Card {
        final TextView name, state, pill;

        Card(TextView name, TextView state, TextView pill) {
            this.name = name;
            this.state = state;
            this.pill = pill;
        }
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int side = Ui.dp(this, 20);
        page.setPadding(side, Ui.dp(this, 14), side, side);

        ImageButton back = new ImageButton(this);
        back.setImageResource(R.drawable.ic_back);
        back.setContentDescription("Back");
        back.setBackground(Ui.box(this, 0, Ui.INK, 1.5f, 24));
        back.setOnClickListener(v -> finish());
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(Ui.text(this, "NEARBY.", 40, Ui.INK, true),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        top.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 46)));

        radar = new RadarView(this);
        heading = Ui.text(this, "", 32, Ui.INK, true);
        heading.setGravity(Gravity.CENTER);
        detail = Ui.text(this, "", 14, Ui.MUTED, false);
        detail.setGravity(Gravity.CENTER);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        watch = Ui.pill(this, "", Ui.RED, Ui.CREAM);
        watch.setOnClickListener(v -> toggle());
        note = Ui.text(this, "", 13, Ui.MUTED, false);
        note.setGravity(Gravity.CENTER);
        Button camera = Ui.pill(this, "Find with camera (AR)", Ui.INK, Ui.CREAM);
        camera.setOnClickListener(v -> openCamera());

        page.addView(top);
        page.addView(radar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 270)));
        page.addView(heading, Ui.row(this, 4));
        page.addView(detail, Ui.row(this, 2));
        page.addView(camera, Ui.row(this, 12));
        page.addView(list, Ui.row(this, 12));
        page.addView(watch, Ui.row(this, 18));
        page.addView(note, Ui.row(this, 12));

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.CREAM);
        scroll.addView(page);
        Ui.fit(scroll);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        new Thread(() -> {
            try {
                Tags.refresh(getApplicationContext());
            } catch (IOException ignored) {
                // offline: show the tags saved earlier
            }
        }).start();
        TagService.resume(this);
        handler.post(tick);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(tick);
        super.onPause();
    }

    private LinearLayout card(Tags.Tag tag) {
        int fill = 0xFFFFFFFF, icon = R.drawable.ic_other, ink = Ui.INK;
        switch (tag.kind) {
            case "dog": fill = 0xFFFFB31A; icon = R.drawable.ic_dog; break;
            case "kid": fill = Ui.RED; icon = R.drawable.ic_kid; ink = Ui.CREAM; break;
            case "bag": fill = 0xFF9FC0F0; icon = R.drawable.ic_bag; break;
            case "bike": fill = 0xFFA9DBB9; icon = R.drawable.ic_bike; break;
            case "keys": fill = Ui.CREAM2; icon = R.drawable.ic_keys; break;
        }
        ImageView image = new ImageView(this);
        image.setImageResource(icon);
        image.setColorFilter(ink);
        FrameLayout tile = new FrameLayout(this);
        tile.setBackground(Ui.box(this, fill, Ui.INK, 2.5f, 14));
        tile.addView(image, new FrameLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26), Gravity.CENTER));

        TextView name = Ui.text(this, tag.name, 17, Ui.INK, false);
        TextView state = Ui.text(this, "", 13, Ui.MUTED, false);
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 8), 0);
        words.addView(name);
        words.addView(state);

        TextView pill = Ui.text(this, "", 11, Ui.INK, false);
        pill.setPadding(Ui.dp(this, 10), Ui.dp(this, 5), Ui.dp(this, 10), Ui.dp(this, 5));

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int pad = Ui.dp(this, 14);
        row.setPadding(pad, pad, pad, pad);
        row.addView(tile, new LinearLayout.LayoutParams(Ui.dp(this, 50), Ui.dp(this, 50)));
        row.addView(words, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        row.addView(pill);
        row.setTag(new Card(name, state, pill));
        row.setOnClickListener(v -> {
            selected = tag.id;
            draw();
        });
        return row;
    }

    private void draw() {
        List<Tags.Tag> tags = Tags.mine(this);
        if (!tags.isEmpty() && tags.stream().noneMatch(t -> t.id.equals(selected))) selected = tags.get(0).id;

        StringBuilder ids = new StringBuilder();
        for (Tags.Tag tag : tags) ids.append(tag.id).append(tag.name).append(tag.kind);
        if (!ids.toString().equals(listed)) {
            listed = ids.toString();
            list.removeAllViews();
            for (Tags.Tag tag : tags) list.addView(card(tag), Ui.row(this, 10));
        }

        long now = SystemClock.elapsedRealtime();
        for (int i = 0; i < tags.size(); i++) {
            Tags.Tag tag = tags.get(i);
            TagService.Seen seen = TagService.SEEN.get(tag.id);
            boolean here = TagService.running && seen != null && now - seen.at < 8000;
            LinearLayout row = (LinearLayout) list.getChildAt(i);
            Card card = (Card) row.getTag();
            boolean on = tag.id.equals(selected);
            row.setBackground(Ui.box(this, on ? Ui.CREAM2 : Ui.PAPER, on ? Ui.INK : 0x22141414, on ? 2.5f : 1, 20));
            card.state.setText(here ? "Signal " + Math.round(seen.rssi) + " dBm" : "Not heard right now");
            card.pill.setText(here ? "IN RANGE" : "AWAY");
            card.pill.setBackground(Ui.box(this, here ? 0xFFD8F0DF : Ui.CREAM2, 0, 0, 20));
        }

        TagService.Seen seen = TagService.SEEN.get(selected);
        long quiet = seen == null ? Long.MAX_VALUE : now - seen.at;
        if (tags.isEmpty()) {
            show(-1, "NO TAGS YET", "Go back, log in and register a tag first.");
        } else if (!TagService.running) {
            show(-1, "NOT WATCHING", "Press Start to listen for your tag.");
        } else if (quiet > 8000) {
            show(-1, "SEARCHING…", seen == null ? "Not heard yet" : "Last heard " + quiet / 1000 + " s ago");
        } else {
            double rssi = seen.rssi;
            float closeness = (float) Math.max(0, Math.min(1, (rssi + 95) / 45));
            String words = rssi > -60 ? "VERY CLOSE" : rssi > -75 ? "CLOSE" : rssi > -88 ? "FAR" : "VERY FAR";
            show(closeness, words, "Walk around: the dot moves in as you get closer");
        }
        watch.setText(TagService.running ? "Stop watching" : "Start watching");
        note.setText(TagService.note.isEmpty() ? "You get an alert when a tag goes out of range." : TagService.note);
    }

    private void show(float closeness, String title, String text) {
        radar.show(closeness, TagService.running);
        heading.setText(title);
        detail.setText(text);
    }

    private List<String> missing() {
        List<String> wanted = new ArrayList<>();
        wanted.add(Manifest.permission.ACCESS_FINE_LOCATION);
        wanted.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        if (Build.VERSION.SDK_INT >= 31) wanted.add(Manifest.permission.BLUETOOTH_SCAN);
        if (Build.VERSION.SDK_INT >= 33) wanted.add(Manifest.permission.POST_NOTIFICATIONS);
        wanted.removeIf(p -> checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED);
        return wanted;
    }

    private void toggle() {
        if (TagService.running) {
            TagService.setWanted(this, false);
            stopService(new Intent(this, TagService.class));
            return;
        }
        List<String> needed = missing();
        if (!needed.isEmpty()) requestPermissions(needed.toArray(new String[0]), 1);
        else start();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        List<String> still = missing();
        still.remove(Manifest.permission.POST_NOTIFICATIONS); // watching works without it, alerts do not
        if (still.isEmpty()) start();
        else {
            arWanted = false;
            Toast.makeText(this, "FindTag needs Nearby devices and precise Location", Toast.LENGTH_LONG).show();
        }
    }

    private void openCamera() {
        for (Tags.Tag tag : Tags.mine(this)) {
            if (!tag.id.equals(selected)) continue;
            if (!TagService.running) {
                arWanted = true; // start() comes back here
                toggle();
            } else {
                showCamera(tag);
            }
            return;
        }
        Toast.makeText(this, "Log in and register a tag first", Toast.LENGTH_LONG).show();
    }

    private void showCamera(Tags.Tag tag) {
        startActivity(new Intent(this, ArActivity.class).putExtra("id", tag.id).putExtra("name", tag.name));
    }

    private void start() {
        BluetoothAdapter adapter = ((BluetoothManager) getSystemService(BLUETOOTH_SERVICE)).getAdapter();
        LocationManager locations = (LocationManager) getSystemService(LOCATION_SERVICE);
        if (adapter == null || !adapter.isEnabled()) {
            Toast.makeText(this, "Turn Bluetooth on first", Toast.LENGTH_LONG).show();
        } else if (Build.VERSION.SDK_INT >= 28 && !locations.isLocationEnabled()) {
            Toast.makeText(this, "Turn Location on first", Toast.LENGTH_LONG).show();
        } else {
            TagService.setWanted(this, true);
            startForegroundService(new Intent(this, TagService.class));
            if (arWanted) {
                for (Tags.Tag tag : Tags.mine(this)) if (tag.id.equals(selected)) showCamera(tag);
            }
        }
        arWanted = false;
    }
}
