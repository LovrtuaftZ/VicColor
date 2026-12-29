package com.viccolor.viccolor.scriptengine;

import java.util.List;

/** Worker 完成整批 {@code emit} 后的结果，顺序与 {@link EmitTickBatch} 一致。 */
public record EmitTickResult(List<EmitterEmitOutput> outputs) {}
