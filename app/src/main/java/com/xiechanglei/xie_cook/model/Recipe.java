package com.xiechanglei.xie_cook.model;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 一道菜的完整记录 */
public class Recipe {
    public long id;
    public String title = "";
    public String description = "";
    public String cover = "";
    public int duration = 30;
    public String servings = "2 人份";
    public String difficulty = "简单";
    public String nutrition = "";
    public String tips = "";
    public List<Line> ingredients = new ArrayList<>();
    public List<Line> seasonings = new ArrayList<>();
    public List<Step> steps = new ArrayList<>();
    public long createdAt = System.currentTimeMillis();

    public static class Line {
        public String name = "";
        public String amount = "";

        public Line() {
        }

        public Line(String name, String amount) {
            this.name = name;
            this.amount = amount;
        }

        public String display() {
            if (amount == null || amount.trim().isEmpty()) return name;
            return name + "  " + amount;
        }
    }

    public static class Step {
        public String text = "";
        public List<Media> media = new ArrayList<>();
    }

    public static class Media {
        public String path = "";
        public String type = "image";

        public Media() {
        }

        public Media(String path, String type) {
            this.path = path;
            this.type = type;
        }
    }

    public static String linesToJson(List<Line> lines) {
        JSONArray arr = new JSONArray();
        for (Line l : lines) {
            try {
                JSONObject o = new JSONObject();
                o.put("name", l.name);
                o.put("amount", l.amount);
                arr.put(o);
            } catch (JSONException ignored) {
            }
        }
        return arr.toString();
    }

    public static List<Line> parseLines(String json) {
        List<Line> out = new ArrayList<>();
        if (json == null || json.isEmpty()) return out;
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Line l = new Line(o.optString("name", ""), o.optString("amount", ""));
                if (!l.name.trim().isEmpty()) out.add(l);
            }
        } catch (JSONException ignored) {
        }
        return out;
    }

    public static String stepsToJson(List<Step> steps) {
        JSONArray arr = new JSONArray();
        for (Step s : steps) {
            try {
                JSONObject o = new JSONObject();
                o.put("text", s.text);
                JSONArray mediaArr = new JSONArray();
                for (Media m : s.media) {
                    JSONObject mo = new JSONObject();
                    mo.put("path", m.path);
                    mo.put("type", m.type);
                    mediaArr.put(mo);
                }
                o.put("media", mediaArr);
                arr.put(o);
            } catch (JSONException ignored) {
            }
        }
        return arr.toString();
    }

    public static List<Step> parseSteps(String json) {
        List<Step> out = new ArrayList<>();
        if (json == null || json.isEmpty()) return out;
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Step s = new Step();
                s.text = o.optString("text", "");
                JSONArray mediaArr = o.optJSONArray("media");
                if (mediaArr != null) {
                    for (int j = 0; j < mediaArr.length(); j++) {
                        JSONObject mo = mediaArr.optJSONObject(j);
                        if (mo != null) {
                            String p = mo.optString("path", "");
                            if (!p.isEmpty()) s.media.add(new Media(p, mo.optString("type", "image")));
                        }
                    }
                }
                out.add(s);
            }
        } catch (JSONException ignored) {
        }
        return out;
    }
}
