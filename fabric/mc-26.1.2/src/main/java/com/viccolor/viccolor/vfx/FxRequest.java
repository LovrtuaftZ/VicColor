// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/** Pure validation before selection of entities, allocation of instance IDs, or network writes. */
public record FxRequest(FxProject project, String tag, String definition) {
    public enum Action { PAUSE, RESUME, SEEK, STOP }
    public record Control(Action action, String tag, int id, int tick) {
        public boolean matches(int id, String tag) {
            return this.id > 0 ? this.id == id : this.tag.equals(tag);
        }
    }

    public static FxRequest play(String name, FxOptions tokens, Supplier<FxLibrary> library) {
        Map<String, String> options = new LinkedHashMap<>(tokens.values());
        String tag = options.containsKey("tag") ? tag(options.remove("tag")) : "";
        FxTemplate type = FxTemplate.named(name);
        FxDocument document;
        if (type != null) {
            FxSpec spec = FxSpec.of(type, options, FxTemplate.DEFAULT_SEED);
            document = new FxDocument(FxProject.single(spec));
        } else {
            document = named(library.get().open(name).document(), options);
        }
        return new FxRequest(document.project(), tag, document.canonical());
    }

    /** Check the authored source first. A single canonical snapshot then contains the entire
     * arrangement, so the receiving client does not need a local file or another command. */
    static FxDocument named(FxDocument source, Map<String, String> input) {
        var options = new LinkedHashMap<>(input);
        String digest = options.remove("hash");
        if (digest != null && (!digest.matches("[0-9a-f]{12,64}") || !source.digest().startsWith(digest)))
            throw new FxError("hash", "digest", source.digest().substring(0, 12));
        if (options.isEmpty()) return source;
        for (String key : options.keySet()) if (!FxFormation.OPTIONS.contains(key)) {
            throw unexpected(Map.of(key, options.get(key)), Set.of("tag", "hash", "copies", "layout", "spacing", "stagger"));
        }
        FxProject p = source.project();
        var layers = new ArrayList<FxLayer>();
        for (FxLayer layer : p.layers()) {
            FxSpec old = layer.spec();
            if (!old.template().fields().containsKey("copies") || old.copies() != 1
                    || old.template() == FxTemplate.RIFT && old.number("veil") > 0)
                throw new FxError(layer.id(), "array_layer");
            var args = old.parameters(false);
            args.putAll(options);
            layers.add(layer.withSpec(FxSpec.of(old.template(), args, old.seed())));
        }
        return source.edit(new FxProject(p.id(), p.seed(), layers));
    }

    static String showTag(FxShow show, FxOptions tokens) {
        var options = new LinkedHashMap<>(tokens.values());
        String tag = options.remove("tag");
        if (!options.isEmpty()) throw unexpected(options, Set.of("tag"));
        return tag == null ? show.defaultTag() : tag(tag);
    }

    public static Control control(Action action, FxOptions tokens) {
        Map<String, String> options = new LinkedHashMap<>(tokens.values());
        String tag = options.remove("tag"), id = options.remove("id");
        if ((tag == null) == (id == null)) throw new FxError("tag", "selector");
        int tick = 0;
        if (action == Action.SEEK) tick = FxParam.ticks("time", options.remove("time"), 0, FxTemplate.MAX_DURATION);
        if (!options.isEmpty()) {
            var allowed = new LinkedHashSet<>(List.of("tag", "id"));
            if (action == Action.SEEK) allowed.add("time");
            throw unexpected(options, allowed);
        }
        if (id != null && !id.matches("[1-9][0-9]{0,8}")) throw new FxError("id", "integer");
        return new Control(action, tag == null ? "" : tag(tag), id == null ? 0 : Integer.parseInt(id), tick);
    }

    private static FxError unexpected(Map<String, String> remaining, Set<String> allowed) {
        var first = remaining.entrySet().iterator().next();
        return FxOptions.unknown(first.getKey(), first.getValue(), allowed);
    }

    private static String tag(String tag) {
        if (!tag.matches("[\\p{L}\\p{N}_. -]{1,48}") || !tag.equals(tag.strip())) throw new FxError("tag", "tag");
        return tag;
    }
}
