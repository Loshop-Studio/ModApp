package org.localcampus.desk;

import android.util.JsonReader;
import android.util.JsonToken;
import java.io.IOException;
import java.io.StringReader;
import org.json.JSONObject;

/** Only a display name survives parsing. No URLs, identifiers or credentials are retained. */
final class SchoolInfo {
    static final int MAX = 16384;
    static final String EXAMPLE = "{\"name\":\"青岚中学\",\"server\":\"https://api.example.invalid\","
            + "\"lcid\":\"demo\",\"webServer\":\"https://campus.example.invalid\"}";

    static String asJson(String name) {
        return "{\"name\":" + JSONObject.quote(name) + "}";
    }

    static String parse(String input) {
        if (input.length() > MAX) throw new IllegalArgumentException("学校信息不能超过 16,384 个字符");
        String source = input.trim();
        if (source.isEmpty()) throw new IllegalArgumentException("请先粘贴学校信息");
        String school;
        try (JsonReader reader = new JsonReader(new StringReader(source))) {
            reader.setLenient(false);
            school = readObject(reader, 0);
            if (reader.peek() != JsonToken.END_DOCUMENT) throw new IOException();
        } catch (IOException | IllegalStateException | NumberFormatException e) {
            throw new IllegalArgumentException("需要一份完整的 JSON 对象，请检查双引号和括号");
        }
        if (school.isEmpty()) throw new IllegalArgumentException("没有找到校名，请检查 name 或 schoolName 字段");
        if (school.codePointCount(0, school.length()) > 80 ||
                school.matches("(?s).*[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}].*")) {
            throw new IllegalArgumentException("校名应为一行文字，最多 80 个字符");
        }
        return school;
    }

    private static String readObject(JsonReader r, int depth) throws IOException {
        r.beginObject();
        String direct = "", full = "", shortName = "", wrapped = "";
        while (r.hasNext()) {
            String key = r.nextName();
            JsonToken token = r.peek();
            if (token == JsonToken.BEGIN_OBJECT && depth < 3 &&
                    (key.equals("data") || key.equals("result") || key.equals("schoolInfo"))) {
                String nested = readObject(r, depth + 1);
                if (!nested.isEmpty()) wrapped = nested;
            } else if (token == JsonToken.STRING && key.equals("name")) {
                direct = r.nextString().trim();
            } else if (token == JsonToken.STRING && key.equals("schoolName")) {
                full = r.nextString().trim();
            } else if (token == JsonToken.STRING && key.equals("schoolShortName")) {
                shortName = r.nextString().trim();
            } else {
                r.skipValue();
            }
        }
        r.endObject();
        if (!wrapped.isEmpty()) return wrapped;
        if (!full.isEmpty()) return full;
        return direct.isEmpty() ? shortName : direct;
    }
}
