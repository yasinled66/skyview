package com.yasin.skywell;

import android.content.Context;
import android.content.SharedPreferences;

/** SharedPreferences'ı Proto.Kv olarak kullanır. Bu dosya SkyView projesine de aynen kopyalanır. */
public final class Store implements Proto.Kv {
    private final SharedPreferences p;

    public Store(Context c, String name) { p = c.getApplicationContext().getSharedPreferences(name, Context.MODE_PRIVATE); }

    @Override public String get(String key, String def) { return p.getString(key, def); }
    @Override public void put(String key, String value) { p.edit().putString(key, value).apply(); }
    public SharedPreferences prefs() { return p; }
}
