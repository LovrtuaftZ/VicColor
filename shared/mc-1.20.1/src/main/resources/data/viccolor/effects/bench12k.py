# P2 压测：约 12000 个 Billboard 粒子（SIMULATED）
# 用法：/viccolor reload_effects 后
#   /particlevic clear
#   /particlevic effect bench12k minecraft:end_rod ~ ~2 ~
#   /viccolor stats
#
# 首 tick 一次性生成 12000 粒子；lifetime=0 表示压测期间不过期。
# 重复执行前建议 /particlevic clear；同坐标再次执行会替换该点旧发射器，不同坐标可并存。

import math

TAU = 2 * math.pi
GOLDEN = (1 + math.sqrt(5)) / 2
N = 12000

# 预计算斐波那契球面（模块加载时执行一次）
_POINTS = []
for i in range(N):
    theta = TAU * i / GOLDEN
    phi = math.acos(1 - 2 * (i + 0.5) / N)
    _POINTS.append((
        math.sin(phi) * math.cos(theta),
        math.sin(phi) * math.sin(theta),
        math.cos(phi),
    ))


def emit(ctx):
    if ctx.emitter_age != 0:
        return
    r = 2.0
    for x, y, z in _POINTS:
        ctx.spawn(
            x * r,
            y * r + 1.5,
            z * r,
            0, 0, 0,
            0xFFFFFF,
            0.12,
            0,
        )
