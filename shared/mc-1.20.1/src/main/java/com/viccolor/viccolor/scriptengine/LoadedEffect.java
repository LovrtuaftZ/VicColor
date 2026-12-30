// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import org.graalvm.polyglot.Value;

/** 已加载并缓存的 Python 特效脚本；共享 GraalPy Context 中按模块隔离命名空间。 */
final class LoadedEffect implements AutoCloseable {

    private final String id;
    private final Path sourcePath;
    private final FileTime lastModified;
    private final String sourceText;
    private final Value emitFunction;

    LoadedEffect(String id, Path sourcePath, FileTime lastModified, String sourceText, Value emitFunction) {
        this.id = id;
        this.sourcePath = sourcePath;
        this.lastModified = lastModified;
        this.sourceText = sourceText;
        this.emitFunction = emitFunction;
    }

    String id() {
        return id;
    }

    Path sourcePath() {
        return sourcePath;
    }

    FileTime lastModified() {
        return lastModified;
    }

    String sourceText() {
        return sourceText;
    }

    Value emitFunction() {
        return emitFunction;
    }

    @Override
    public void close() {
        // 模块卸载由共享 Context 的 clear_effects() 统一处理
    }
}
