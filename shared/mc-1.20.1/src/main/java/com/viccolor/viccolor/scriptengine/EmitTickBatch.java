package com.viccolor.viccolor.scriptengine;

import java.util.List;

/** 单次 tick 内待处理的发射器快照批次。 */
public record EmitTickBatch(List<EmitterSnapshot> snapshots) {}
