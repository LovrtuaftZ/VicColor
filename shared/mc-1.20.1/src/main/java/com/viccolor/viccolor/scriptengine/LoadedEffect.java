package com.viccolor.viccolor.scriptengine;

import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import org.graalvm.polyglot.Value;

/** 已加载并缓存的 Python 特效脚本；共享 GraalPy Context 中按模块隔离命名空间。 */
final class LoadedEffect implements AutoCloseable {

    private final String id;
    private final Path sourcePath;
    private final FileTime lastModified;
    private final Value emitFunction;

    LoadedEffect(String id, Path sourcePath, FileTime lastModified, Value emitFunction) {
        this.id = id;
        this.sourcePath = sourcePath;
        this.lastModified = lastModified;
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

    Value emitFunction() {
        return emitFunction;
    }

    @Override
    public void close() {
        // 模块卸载由共享 Context 的 clear_effects() 统一处理
    }
}
