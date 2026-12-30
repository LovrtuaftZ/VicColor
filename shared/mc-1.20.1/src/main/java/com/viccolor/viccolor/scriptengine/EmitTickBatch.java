// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import java.util.List;

/** 单次 tick 内待处理的发射器快照批次。 */
public record EmitTickBatch(List<EmitterSnapshot> snapshots) {}
