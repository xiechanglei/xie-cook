package com.xiechanglei.xie_cook.net;

import android.content.Context;
import android.util.Base64;

import com.xiechanglei.xie_cook.model.Recipe;
import com.xiechanglei.xie_cook.util.MediaHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/** 菜谱在局域网分享中的序列化：文本/配料/步骤 + 封面图与步骤图片（限制大小内随包带上） */
public class RecipeCodec {
    private static final long MAX_COVER_BYTES = 2_500_000L;
    private static final long MAX_STEP_MEDIA_BYTES = 2_000_000L;
    private static final long MAX_STEP_TOTAL_BYTES = 8_000_000L;

    public static JSONObject toJson(Recipe r) {
        JSONObject o = new JSONObject();
        try {
            o.put("title", safe(r.title));
            o.put("description", safe(r.description));
            o.put("duration", r.duration);
            o.put("servings", safe(r.servings));
            o.put("difficulty", safe(r.difficulty));
            o.put("nutrition", safe(r.nutrition));
            o.put("tips", safe(r.tips));
            o.put("ingredients", linesToJson(r.ingredients));
            o.put("seasonings", linesToJson(r.seasonings));
            JSONArray steps = new JSONArray();
            long stepBudget = MAX_STEP_TOTAL_BYTES;
            for (Recipe.Step s : r.steps) {
                JSONObject so = new JSONObject();
                so.put("text", safe(s.text));
                JSONArray mediaArr = new JSONArray();
                if (s.media != null) {
                    for (Recipe.Media m : s.media) {
                        if (m == null || m.path == null || m.path.isEmpty()) continue;
                        // 视频体积过大不同步，只同步文字与步骤图片
                        if ("video".equals(m.type) || MediaHelper.isVideoPath(m.path)) continue;
                        File mf = new File(m.path);
                        if (!mf.exists() || mf.length() <= 0 || mf.length() > MAX_STEP_MEDIA_BYTES) continue;
                        if (mf.length() > stepBudget) continue;
                        byte[] bytes = readFile(mf);
                        if (bytes == null) continue;
                        stepBudget -= bytes.length;
                        JSONObject mo = new JSONObject();
                        mo.put("type", "image");
                        mo.put("data", Base64.encodeToString(bytes, Base64.NO_WRAP));
                        mediaArr.put(mo);
                    }
                }
                so.put("media", mediaArr);
                steps.put(so);
            }
            o.put("steps", steps);
            if (r.cover != null && !r.cover.isEmpty()) {
                File f = new File(r.cover);
                if (f.exists() && f.length() > 0 && f.length() <= MAX_COVER_BYTES) {
                    byte[] bytes = new byte[(int) f.length()];
                    try (FileInputStream in = new FileInputStream(f)) {
                        int off = 0;
                        while (off < bytes.length) {
                            int n = in.read(bytes, off, bytes.length - off);
                            if (n < 0) break;
                            off += n;
                        }
                    }
                    o.put("coverData", Base64.encodeToString(bytes, Base64.NO_WRAP));
                }
            }
        } catch (Exception ignored) {
        }
        return o;
    }

    public static Recipe fromJson(Context ctx, JSONObject o) {
        if (o == null) return null;
        Recipe r = new Recipe();
        r.title = o.optString("title", "").trim();
        if (r.title.isEmpty()) r.title = "未命名菜谱";
        r.description = o.optString("description", "");
        r.duration = o.optInt("duration", 30);
        r.servings = o.optString("servings", "2 人份");
        r.difficulty = o.optString("difficulty", "简单");
        r.nutrition = o.optString("nutrition", "");
        r.tips = o.optString("tips", "");
        r.ingredients = parseLines(o.optJSONArray("ingredients"));
        r.seasonings = parseLines(o.optJSONArray("seasonings"));
        JSONArray stepsArr = o.optJSONArray("steps");
        if (stepsArr != null) {
            for (int i = 0; i < stepsArr.length(); i++) {
                JSONObject so = stepsArr.optJSONObject(i);
                if (so == null) continue;
                Recipe.Step s = new Recipe.Step();
                s.text = so.optString("text", "");
                JSONArray mediaArr = so.optJSONArray("media");
                if (mediaArr != null) {
                    for (int j = 0; j < mediaArr.length(); j++) {
                        JSONObject mo = mediaArr.optJSONObject(j);
                        if (mo == null) continue;
                        if (!"image".equals(mo.optString("type", "image"))) continue;
                        String data = mo.optString("data", "");
                        if (data.isEmpty()) continue;
                        try {
                            byte[] bytes = Base64.decode(data, Base64.DEFAULT);
                            File mf = new File(MediaHelper.mediaDir(ctx),
                                    "m_shared_" + System.currentTimeMillis() + "_" + (System.nanoTime() % 100000) + ".jpg");
                            try (FileOutputStream os = new FileOutputStream(mf)) {
                                os.write(bytes);
                            }
                            s.media.add(new Recipe.Media(mf.getAbsolutePath(), "image"));
                        } catch (Exception ignored) {
                        }
                    }
                }
                r.steps.add(s);
            }
        }
        String coverData = o.optString("coverData", "");
        if (!coverData.isEmpty()) {
            try {
                byte[] bytes = Base64.decode(coverData, Base64.DEFAULT);
                File f = new File(MediaHelper.mediaDir(ctx),
                        "m_shared_" + System.currentTimeMillis() + "_" + (int) (Math.random() * 1000) + ".jpg");
                try (FileOutputStream os = new FileOutputStream(f)) {
                    os.write(bytes);
                }
                r.cover = f.getAbsolutePath();
            } catch (Exception ignored) {
            }
        }
        return r;
    }

    private static JSONArray linesToJson(List<Recipe.Line> lines) {
        JSONArray arr = new JSONArray();
        if (lines == null) return arr;
        for (Recipe.Line l : lines) {
            try {
                JSONObject lo = new JSONObject();
                lo.put("name", safe(l.name));
                lo.put("amount", safe(l.amount));
                arr.put(lo);
            } catch (Exception ignored) {
            }
        }
        return arr;
    }

    private static List<Recipe.Line> parseLines(JSONArray arr) {
        List<Recipe.Line> out = new ArrayList<>();
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject lo = arr.optJSONObject(i);
            if (lo == null) continue;
            String name = lo.optString("name", "").trim();
            if (name.isEmpty()) continue;
            out.add(new Recipe.Line(name, lo.optString("amount", "")));
        }
        return out;
    }

    private static byte[] readFile(File f) {
        try {
            byte[] bytes = new byte[(int) f.length()];
            try (FileInputStream in = new FileInputStream(f)) {
                int off = 0;
                while (off < bytes.length) {
                    int n = in.read(bytes, off, bytes.length - off);
                    if (n < 0) break;
                    off += n;
                }
            }
            return bytes;
        } catch (Exception e) {
            return null;
        }
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
