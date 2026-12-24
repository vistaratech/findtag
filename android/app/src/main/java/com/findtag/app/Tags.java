package com.findtag.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** The user's own tags, kept on the phone so alerts still work without a connection. */
final class Tags {
    static final class Tag {
        final String id, name, kind;

        Tag(String id, String name, String kind) {
            this.id = id;
            this.name = name;
            this.kind = kind;
        }
    }

    static List<Tag> mine(Context context) {
        List<Tag> tags = new ArrayList<>();
        try {
            JSONArray saved = new JSONArray(context.getSharedPreferences("findtag", 0).getString("tags", "[]"));
            for (int i = 0; i < saved.length(); i++) {
                JSONObject tag = saved.getJSONObject(i);
                tags.add(new Tag(tag.getString("public_id"), tag.getString("name"), tag.optString("kind", "other")));
            }
        } catch (JSONException ignored) {
            // an unreadable cache is simply fetched again
        }
        return tags;
    }

    /** Call from a background thread. */
    static void refresh(Context context) throws IOException {
        String saved;
        try {
            saved = new JSONObject(Api.call("GET", "/api/tags", null)).getJSONArray("tags").toString();
        } catch (Api.Status status) {
            if (status.code != 401) throw status;
            saved = "[]"; // logged out
        } catch (JSONException e) {
            throw new IOException(e);
        }
        context.getSharedPreferences("findtag", 0).edit().putString("tags", saved).apply();
    }
}
