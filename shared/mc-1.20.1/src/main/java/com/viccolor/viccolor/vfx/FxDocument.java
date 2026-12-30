// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Versioned project codec. Unknown extensions and source text stay in the editor document only.
 * The server sends a canonical, executable-data-free projection to viewers.
 */
public final class FxDocument {
    public static final int VERSION = 4;
    public static final int MAX_BYTES = 65536;
    private static final Gson JSON = new GsonBuilder().disableHtmlEscaping().serializeNulls().create();
    private static final Gson PRETTY = new GsonBuilder().disableHtmlEscaping().serializeNulls().setPrettyPrinting().create();
    private static final Set<String> ROOT = Set.of("version", "id", "seed", "layers");
    private static final Set<String> LAYER = Set.of("id", "template", "start", "params", "curves");
    private static final Set<String> LAYER_V2 = Set.of("id", "template", "start", "params", "curves", "plays", "gap");
    private final FxProject project;
    private volatile String canonical, fingerprint;
    private final JsonObject extra;
    private final Map<String, JsonObject> layerExtras;

    public FxDocument(FxProject project) { this(project, new JsonObject(), Map.of()); }

    private FxDocument(FxProject project, JsonObject extra, Map<String, JsonObject> layerExtras) {
        this.project = project;
        this.extra = extra;
        this.layerExtras = Map.copyOf(layerExtras);
    }

    public FxProject project() { return project; }
    public FxDocument withSource(String text) {
        JsonObject data = extra.deepCopy();
        data.addProperty("original",text);
        return new FxDocument(project,data,layerExtras);
    }
    public FxDocument edit(FxProject changed) { return edit(changed, null, null); }

    /** Copy or rename explicitly. Removed IDs cannot donate metadata to a future layer. */
    public FxDocument edit(FxProject changed, String from, String to) {
        Map<String, JsonObject> kept = new LinkedHashMap<>();
        for (FxLayer layer : changed.layers()) {
            String id = layer.id();
            JsonObject data = layerExtras.get(id.equals(to) ? from : id);
            if (data != null && data.size() != 0) kept.put(id, data);
        }
        return new FxDocument(changed, extra, kept);
    }

    public boolean sameContent(FxDocument other) {
        return this == other || other != null && project.equals(other.project)
                && extra.equals(other.extra) && layerExtras.equals(other.layerExtras);
    }

    /** Insert a detached copy. Preserve layer metadata without importing the other root's ownership. */
    public FxDocument insert(FxDocument other, int at) {
        List<FxLayer> layers = new ArrayList<>(project.layers());
        Map<String, JsonObject> data = new LinkedHashMap<>(layerExtras);
        java.util.Set<String> used = new java.util.HashSet<>();
        for (FxLayer l : layers) used.add(l.id());
        for (FxLayer l : other.project.layers()) {
            String name = l.id();
            int suffix = 2;
            while (!used.add(name)) name = l.id().substring(0, Math.min(42, l.id().length())) + "_" + suffix++;
            layers.add(l.named(name).at(at + l.start()));
            if (other.layerExtras.containsKey(l.id())) data.put(name, other.layerExtras.get(l.id()));
        }
        return new FxDocument(new FxProject(project.id(), project.seed(), layers), extra, data);
    }

    /** Display names may use Unicode. The stable ASCII id remains safe for commands and layer lookup. */
    public String title(String id) {
        JsonObject row = layerExtras.get(id);
        JsonElement t = row == null ? null : row.get("x-viccolor-title");
        return t != null && t.isJsonPrimitive() && t.getAsJsonPrimitive().isString()
                && validTitle(t.getAsString()) ? t.getAsString() : id;
    }

    private static boolean validTitle(String text) {
        return !text.isBlank() && text.length() <= 48 && text.codePoints().noneMatch(Character::isISOControl);
    }

    public FxDocument title(String id, String text) {
        if (!validTitle(text)) throw new FxError("name", "title");
        Map<String, JsonObject> next = new LinkedHashMap<>(layerExtras);
        JsonObject row = next.containsKey(id) ? next.get(id).deepCopy() : new JsonObject();
        if (row.has("x-viccolor-title") && !(row.get("x-viccolor-title").isJsonPrimitive()
                && row.getAsJsonPrimitive("x-viccolor-title").isString())) throw new FxError("x-viccolor-title", "value");
        if (text.equals(id)) row.remove("x-viccolor-title");
        else row.addProperty("x-viccolor-title", text);
        if (row.size() == 0) next.remove(id); else next.put(id, row);
        return new FxDocument(project, extra, next);
    }

    public boolean locked(String id) {
        JsonObject row = layerExtras.get(id);
        JsonElement flag = row == null ? null : row.get("x-viccolor-lock");
        return flag != null && flag.isJsonPrimitive() && flag.getAsJsonPrimitive().isBoolean() && flag.getAsBoolean();
    }

    public FxDocument lock(String id, boolean value) {
        Map<String, JsonObject> next = new LinkedHashMap<>(layerExtras);
        JsonObject row = next.containsKey(id) ? next.get(id).deepCopy() : new JsonObject();
        if (row.has("x-viccolor-lock") && !(row.get("x-viccolor-lock").isJsonPrimitive()
                && row.getAsJsonPrimitive("x-viccolor-lock").isBoolean())) throw new FxError("x-viccolor-lock", "value");
        if (value) row.addProperty("x-viccolor-lock", true);
        else row.remove("x-viccolor-lock");
        if (row.size() == 0) next.remove(id); else next.put(id, row);
        return new FxDocument(project, extra, next);
    }

    // Gson 2.10's non-lenient reader still accepts mixed-case literals, raw control
    // characters and escaped apostrophes. Match the strict project grammar on newer clients.
    private static void checkTokens(String text) {
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"') {
                quoted = !quoted;
            } else if (quoted && c == '\\') {
                if (++i >= text.length() || "\"\\/bfnrtu".indexOf(text.charAt(i)) < 0)
                    throw new FxError("project", "json");
            } else if (quoted ? c < 32 : c >= 'A' && c <= 'Z'
                    && (c != 'E' || i == 0 || !Character.isDigit(text.charAt(i - 1)))) {
                throw new FxError("project", "json");
            }
        }
    }

    public static FxDocument read(String text) {
        size(text);
        checkTokens(text);
        try (JsonReader reader = new JsonReader(new StringReader(text))) {
            reader.setLenient(false);
            JsonObject root = object("project", parse(reader, 0));
            if (reader.peek() != JsonToken.END_DOCUMENT) throw new FxError("project", "json");
            String version = scalar("version", root.get("version"));
            boolean latest = Integer.toString(VERSION).equals(version);
            boolean silhouettes = latest || "3".equals(version);
            boolean modern = silhouettes || "2".equals(version);
            if (!modern && !"1".equals(version)) throw new FxError("version", "version", version);
            String id = scalar("id", root.get("id"));
            FxProject.checkId(id);
            int seed = FxTemplate.DEFAULT_SEED;
            if (root.has("seed")) {
                String value = scalar("seed", root.get("seed"));
                seed = Integer.parseInt(FxTemplate.BURST.fields().get("seed").normalize(value));
            }
            List<FxLayer> layers = new ArrayList<>();
            Map<String, JsonObject> properties = new LinkedHashMap<>();
            JsonArray array = array("layers", root.get("layers"));
            if (array.size() > FxTemplate.MAX_LAYERS) throw new FxError("layers", "limit", "" + FxTemplate.MAX_LAYERS);
            for (JsonElement element : array) {
                JsonObject row = object("layers", element);
                String name = scalar("id", row.get("id"));
                try {
                    String template = scalar("template", row.get("template"));
                    FxTemplate type = FxTemplate.named(template);
                    if (type == null) throw new FxError("template", "template", template);
                    int start = row.has("start") ? time("start", row.get("start")) : 0;
                    Map<String, String> args = new LinkedHashMap<>();
                    if (row.has("params")) {
                        object("params", row.get("params")).entrySet().forEach(e ->
                                args.put(e.getKey(), scalar(e.getKey(), e.getValue())));
                    }
                    FxSpec spec = FxSpec.of(type, args, seed);
                    if (!latest && spec.requiresV4()) throw new FxError("version", "production");
                    if (!silhouettes && spec.requiresV3()) throw new FxError("version", "silhouette");
                    Map<String, FxCurve> curves = new LinkedHashMap<>();
                    if (row.has("curves")) {
                        object("curves", row.get("curves")).entrySet().forEach(e ->
                                curves.put(e.getKey(), curve(e.getKey(), e.getValue(), modern)));
                    }
                    if (modern) {
                        int plays = row.has("plays") ? Integer.parseInt(FxParam.integer("plays", 1, 1, 16, "")
                                .normalize(scalar("plays", row.get("plays")))) : 1;
                        int gap = row.has("gap") ? time("gap", row.get("gap")) : 0;
                        layers.add(new FxLayer(name, start, spec, curves, new FxRepeat(plays, gap)));
                    } else {
                        FxLayer legacy = new FxLayer(name, start, spec, curves);
                        if (legacy.modern()) throw new FxError("version", "upgrade");
                        layers.add(legacy);
                    }
                    JsonObject data = extras(row, modern ? LAYER_V2 : LAYER);
                    if (data.size() != 0) properties.put(name, data);
                } catch (FxError e) { throw e.in(name); }
            }
            return new FxDocument(new FxProject(id, seed, layers), extras(root, ROOT), properties);
        } catch (IOException | IllegalStateException | NumberFormatException e) {
            throw new FxError("project", "json");
        }
    }

    private static JsonObject extras(JsonObject input, Set<String> known) {
        JsonObject result = new JsonObject();
        for (var e : input.entrySet()) {
            String key = e.getKey();
            if (known.contains(key)) continue;
            if (key.equals("extensions") || key.equals("original") || key.startsWith("x-")) {
                result.add(key, e.getValue());
            } else throw new FxError(key, "unknown_field");
        }
        return result;
    }

    private static FxCurve curve(String key, JsonElement raw, boolean modern) {
        FxChannel channel = FxChannel.of(key);
        List<FxCurve.Key> keys = new ArrayList<>();
        for (JsonElement item : array(key, raw)) {
            JsonArray pair = array(key, item);
            if (pair.size() != 2 && (!modern || pair.size() != 3)) throw new FxError(key, "curve");
            if (keys.size() == 64) throw new FxError(key, "limit", "64");
            int tick = time(key, pair.get(0));
            double value = channel.parse(scalar(key, pair.get(1)));
            FxCurve.Ease ease = pair.size() == 3 ? FxCurve.Ease.parse(scalar("ease", pair.get(2))) : FxCurve.Ease.LINEAR;
            keys.add(new FxCurve.Key(tick, value, ease));
        }
        return new FxCurve(keys);
    }

    private static int time(String key, JsonElement value) {
        return FxParam.ticks(key, scalar(key, value), 0, FxTemplate.MAX_DURATION);
    }

    private static JsonObject object(String key, JsonElement e) {
        if (e == null || !e.isJsonObject()) throw new FxError(key, "json");
        return e.getAsJsonObject();
    }

    private static JsonArray array(String key, JsonElement e) {
        if (e == null || !e.isJsonArray()) throw new FxError(key, "json");
        return e.getAsJsonArray();
    }

    private static String scalar(String key, JsonElement e) {
        if (e == null || !e.isJsonPrimitive() || e.getAsJsonPrimitive().isBoolean()) throw new FxError(key, "value");
        return e.getAsString();
    }

    // JsonObject's default adapter silently keeps the last duplicate. Enforce the command grammar here too.
    private static JsonElement parse(JsonReader in, int depth) throws IOException {
        if (depth > 16) throw new FxError("project", "json");
        return switch (in.peek()) {
            case BEGIN_OBJECT -> {
                in.beginObject();
                JsonObject result = new JsonObject();
                while (in.hasNext()) {
                    String name = in.nextName();
                    if (result.has(name)) throw new FxError(name, "duplicate");
                    result.add(name, parse(in, depth + 1));
                }
                in.endObject();
                yield result;
            }
            case BEGIN_ARRAY -> {
                in.beginArray();
                JsonArray result = new JsonArray();
                while (in.hasNext()) result.add(parse(in, depth + 1));
                in.endArray();
                yield result;
            }
            case NUMBER -> {
                String number = in.nextString();
                if (number.length() > 64) throw new FxError("project", "number");
                yield new JsonPrimitive(new BigDecimal(number));
            }
            case STRING -> new JsonPrimitive(in.nextString());
            case BOOLEAN -> new JsonPrimitive(in.nextBoolean());
            case NULL -> { in.nextNull(); yield JsonNull.INSTANCE; }
            default -> throw new FxError("project", "json");
        };
    }

    private JsonObject tree(boolean includeExtras) {
        JsonObject root = new JsonObject();
        root.addProperty("version", project.formatVersion());
        root.addProperty("id", project.id());
        root.addProperty("seed", project.seed());
        JsonArray layers = new JsonArray();
        for (FxLayer layer : project.layers()) {
            JsonObject row = new JsonObject();
            row.addProperty("id", layer.id());
            FxSpec s = layer.spec();
            row.addProperty("template", "viccolor:" + s.template().id());
            row.addProperty("start", layer.start() + "t");
            if (layer.repeat().plays() > 1) {
                row.addProperty("plays", layer.repeat().plays());
                if (layer.repeat().gap() > 0) row.addProperty("gap", layer.repeat().gap() + "t");
            }
            JsonObject params = new JsonObject();
            s.parameters(false).forEach((key, value) -> {
                if (s.extraDefault(key, value)) return;
                if (key.equals("seed") && s.seed() == project.seed()) return;
                FxParam.Kind kind = s.template().fields().get(key).kind();
                if (kind == FxParam.Kind.INT || kind == FxParam.Kind.REAL) params.addProperty(key, new BigDecimal(value));
                else params.addProperty(key, value);
            });
            row.add("params", params);
            if (!layer.curves().isEmpty()) {
                JsonObject curves = new JsonObject();
                layer.curves().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> {
                    JsonArray keys = new JsonArray();
                    for (FxCurve.Key key : e.getValue().keys()) {
                        JsonArray pair = new JsonArray();
                        pair.add(key.tick() + "t");
                        if (e.getKey().equals("tint")) pair.add(FxChannel.TINT.format(key.value()));
                        // stripTrailingZeros alone would encode e.g. a 360° turn as 3.6E+2,
                        // which cannot round-trip through the shared, decimal-only parameter grammar.
                        else pair.add(new BigDecimal(FxParam.number(key.value())));
                        if (key.ease() != FxCurve.Ease.LINEAR) pair.add(key.ease().id());
                        keys.add(pair);
                    }
                    curves.add(e.getKey(), keys);
                });
                row.add("curves", curves);
            }
            if (includeExtras && layerExtras.containsKey(layer.id())) {
                layerExtras.get(layer.id()).entrySet().forEach(e -> row.add(e.getKey(), e.getValue()));
            }
            layers.add(row);
        }
        root.add("layers", layers);
        if (includeExtras) extra.entrySet().forEach(e -> root.add(e.getKey(), e.getValue()));
        return root;
    }

    private static String size(String text) {
        if (text.length() > MAX_BYTES || text.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new FxError("project", "length", "" + MAX_BYTES);
        }
        return text;
    }

    public String saveText() {
        JsonObject root = tree(true);
        String pretty = PRETTY.toJson(root) + "\n";
        if (pretty.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES) return pretty;
        return size(JSON.toJson(root));
    }
    public String canonical() {
        String value = canonical;
        if (value == null) canonical = value = size(JSON.toJson(tree(false)));
        return value;
    }
    public String digest() {
        String value = fingerprint;
        if (value == null) fingerprint = value = digest(canonical());
        return value;
    }
    public static String digest(String content) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(content.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }
}
