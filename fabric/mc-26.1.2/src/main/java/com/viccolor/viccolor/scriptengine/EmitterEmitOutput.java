// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import java.util.List;

/** Worker 线程执行 {@code emit(ctx)} 后产生的粒子生成命令。 */
public record EmitterEmitOutput(long emitterId, List<ParticleSpawnCommand> spawns) {}
