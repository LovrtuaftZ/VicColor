// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static org.junit.Assert.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.Test;

/** Keep the in-game catalogue, its parameter hints and error messages in step with the engine. */
public class FxLocalizationTest {
    private static final Pattern SLOT = Pattern.compile("%(?:\\d+\\$)?s");

    private static JsonObject read(String locale) throws Exception {
        String file = "/assets/viccolor/lang/" + locale + ".json";
        try (var stream = FxLocalizationTest.class.getResourceAsStream(file)) {
            assertNotNull(file, stream);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static String text(JsonObject locale, String key) {
        var value = locale.get("vfx.viccolor." + key);
        assertNotNull(key, value);
        assertFalse(key, value.getAsString().isBlank());
        return value.getAsString();
    }

    @Test public void bothLanguagesCoverEveryTemplateAndEditableChoice() throws Exception {
        var zh = read("zh_cn");
        var en = read("en_us");
        assertEquals(zh.keySet(), en.keySet());
        for (String key : zh.keySet()) {
            assertEquals(key, SLOT.matcher(zh.get(key).getAsString()).results().count(),
                    SLOT.matcher(en.get(key).getAsString()).results().count());
        }
        for (var lang : List.of(zh, en)) {
            for (var item : FxLibrary.CATALOG) {
                text(lang, item.titleKey());
                text(lang, item.seriesKey());
                text(lang, item.rangeKey());
                text(lang, "usage." + item.name());
            }
            String help = text(lang, "error.template");
            for (var type : FxTemplate.values()) {
                text(lang, "type." + type.id());
                assertTrue(type.id(), Pattern.compile("\\b" + Pattern.quote(type.id()) + "\\b").matcher(help).find());
                for (var field : type.fields().values()) {
                    text(lang, "param." + field.key());
                    for (String choice : field.choices()) text(lang, "value." + choice);
                }
            }
            for (var channel : FxChannel.values()) text(lang, "track." + channel.id());
            for (var ease : FxCurve.Ease.values()) text(lang, "ease." + ease.id());
        }
    }
}
