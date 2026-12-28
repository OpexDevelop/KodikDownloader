package com.mrikso.kodikdownloader.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import androidx.preference.PreferenceManager;

import com.mrikso.kodikdownloader.model.SearchResultModel;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class FavoriteTranslationsPrefs {
    private static final String KEY_FAVORITES = "favorite_translations";
    private final SharedPreferences prefs;

    public FavoriteTranslationsPrefs(Context context) {
        this.prefs = PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext());
    }

    public boolean isFavorite(SearchResultModel.Results.Translation tr) {
        if (tr == null) return false;
        Set<String> favs = getAll();
        if (tr.getId() > 0 && favs.contains("id:" + tr.getId())) {
            return true;
        }
        String nameKey = buildNameKey(tr.getTitle());
        return nameKey != null && favs.contains(nameKey);
    }

    public boolean toggle(SearchResultModel.Results.Translation tr) {
        if (tr == null) return false;
        String key = buildPrimaryKey(tr);
        if (key == null) return false;

        Set<String> favs = new HashSet<>(getAll());
        String nameKey = buildNameKey(tr.getTitle());
        boolean currentlyFav = isFavorite(tr);
        if (currentlyFav) {
            favs.remove(key);
            if (nameKey != null) {
                favs.remove(nameKey);
            }
            prefs.edit().putStringSet(KEY_FAVORITES, favs).apply();
            return false;
        } else {
            favs.add(key);
            prefs.edit().putStringSet(KEY_FAVORITES, favs).apply();
            return true;
        }
    }

    private Set<String> getAll() {
        Set<String> stored = prefs.getStringSet(KEY_FAVORITES, null);
        return stored != null ? stored : new HashSet<>();
    }

    private String buildPrimaryKey(SearchResultModel.Results.Translation tr) {
        if (tr.getId() > 0) {
            return "id:" + tr.getId();
        }
        return buildNameKey(tr.getTitle());
    }

    private String buildNameKey(String title) {
        if (TextUtils.isEmpty(title)) return null;
        return "name:" + title.trim().toLowerCase(Locale.ROOT);
    }
}
