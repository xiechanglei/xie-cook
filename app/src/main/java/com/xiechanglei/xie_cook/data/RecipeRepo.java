package com.xiechanglei.xie_cook.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.xiechanglei.xie_cook.model.Recipe;

import java.util.ArrayList;
import java.util.List;

public class RecipeRepo {

    public static List<Recipe> list(Context ctx, String query) {
        List<Recipe> out = new ArrayList<>();
        Cursor c = DbHelper.get(ctx).getReadableDatabase().rawQuery(
                "SELECT id,title,description,cover,servings,duration,difficulty,ingredients,seasonings,steps,nutrition,tips,created_at " +
                        "FROM recipe ORDER BY created_at DESC", null);
        String q = query == null ? "" : query.trim().toLowerCase();
        while (c.moveToNext()) {
            Recipe r = read(c);
            if (q.isEmpty() || matches(r, q)) out.add(r);
        }
        c.close();
        return out;
    }

    private static boolean matches(Recipe r, String q) {
        if (r.title.toLowerCase().contains(q) || r.description.toLowerCase().contains(q)) return true;
        for (Recipe.Line l : r.ingredients) if (l.name.toLowerCase().contains(q)) return true;
        for (Recipe.Line l : r.seasonings) if (l.name.toLowerCase().contains(q)) return true;
        return false;
    }

    public static Recipe get(Context ctx, long id) {
        Cursor c = DbHelper.get(ctx).getReadableDatabase().rawQuery(
                "SELECT id,title,description,cover,servings,duration,difficulty,ingredients,seasonings,steps,nutrition,tips,created_at " +
                        "FROM recipe WHERE id=?", new String[]{String.valueOf(id)});
        Recipe r = c.moveToFirst() ? read(c) : null;
        c.close();
        return r;
    }

    public static long save(Context ctx, Recipe r) {
        SQLiteDatabase db = DbHelper.get(ctx).getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("title", r.title);
        v.put("description", r.description);
        v.put("cover", r.cover);
        v.put("servings", r.servings);
        v.put("duration", r.duration);
        v.put("difficulty", r.difficulty);
        v.put("ingredients", Recipe.linesToJson(r.ingredients));
        v.put("seasonings", Recipe.linesToJson(r.seasonings));
        v.put("steps", Recipe.stepsToJson(r.steps));
        v.put("nutrition", r.nutrition);
        v.put("tips", r.tips);
        v.put("updated_at", System.currentTimeMillis());
        if (r.id > 0) {
            db.update("recipe", v, "id=?", new String[]{String.valueOf(r.id)});
            return r.id;
        }
        v.put("created_at", System.currentTimeMillis());
        r.id = db.insert("recipe", null, v);
        return r.id;
    }

    public static void delete(Context ctx, long id) {
        DbHelper.get(ctx).getWritableDatabase().delete("recipe", "id=?", new String[]{String.valueOf(id)});
    }

    public static int count(Context ctx) {
        Cursor c = DbHelper.get(ctx).getReadableDatabase().rawQuery("SELECT COUNT(*) FROM recipe", null);
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }

    private static Recipe read(Cursor c) {
        Recipe r = new Recipe();
        r.id = c.getLong(0);
        r.title = safe(c.getString(1));
        r.description = safe(c.getString(2));
        r.cover = safe(c.getString(3));
        r.servings = safe(c.getString(4));
        r.duration = c.getInt(5);
        r.difficulty = safe(c.getString(6));
        r.ingredients = Recipe.parseLines(c.getString(7));
        r.seasonings = Recipe.parseLines(c.getString(8));
        r.steps = Recipe.parseSteps(c.getString(9));
        r.nutrition = safe(c.getString(10));
        r.tips = safe(c.getString(11));
        r.createdAt = c.getLong(12);
        return r;
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
