// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;

/** Lossless shell for a single direct play command. No command is executed to import a preset. */
record FxPresetLink(FxDocument document, FxLibrary.Entry saved, String original, String placement, String tag) {
    static boolean accepts(String text) {
        if (text == null || text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0) return false;
        String s = text.strip();
        return s.startsWith("particlevic play ") || s.startsWith("/particlevic play ");
    }

    static FxPresetLink read(String text, FxLibrary library) {
        if (!accepts(text)) throw new FxError("preset","cannot_import");
        String s = text.strip();
        String[] parts = s.substring(s.indexOf("play ") + 5).strip().split(" +",2);
        String name = parts[0];
        String rest = parts.length == 1 ? "" : parts[1], at = "";
        if (rest.startsWith("at ")) {
            StringReader reader = new StringReader(rest.substring(3));
            try {
                Vec3Argument.vec3().parse(reader);
                if (reader.canRead() && reader.peek() != ' ') throw new FxError("at","cannot_import");
            } catch (CommandSyntaxException invalid) { throw new FxError("at","cannot_import"); }
            at = reader.getRead();
            rest = reader.getRemaining().strip();
        }
        FxOptions options = FxOptions.read(rest);
        FxRequest req = FxRequest.play(name, options, () -> library);
        FxLibrary.Entry entry = FxTemplate.named(name) == null ? library.open(name) : null;
        FxDocument doc = entry == null ? new FxDocument(req.project()).withSource(text) : entry.document();
        if (entry != null && !doc.project().equals(req.project())) {
            var args = new java.util.LinkedHashMap<>(options.values());
            args.remove("tag");
            doc = FxRequest.named(doc, args);
        }
        if (!doc.project().equals(req.project())) throw new FxError(name,"changed");
        return new FxPresetLink(doc,entry,text,at,req.tag());
    }

    String write(FxDraft draft) {
        draft.check();
        if (document.sameContent(draft.document())) return original;
        String command = draft.command(placement) + (tag.isEmpty() ? "" : " tag=" + FxOptions.quote(tag));
        if (!original.stripLeading().startsWith("/")) command = command.substring(1);
        return command;
    }
}
