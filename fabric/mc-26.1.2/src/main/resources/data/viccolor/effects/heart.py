import math

TAU = 2 * math.pi


def emit(ctx):
    t = ctx.time
    scale = 0.12
    samples = 48

    for i in range(samples):
        u = (i / samples) * TAU
        x = 16 * math.sin(u) ** 3
        y = 13 * math.cos(u) - 5 * math.cos(2 * u) - 2 * math.cos(3 * u) - math.cos(4 * u)
        z = math.sin(t * 0.5 + u) * 0.15

        ctx.spawn(
            x * scale,
            y * scale + 1.2,
            z,
            0.0,
            0.02,
            0.0,
            0xFF4488,
            0.18,
            50,
        )
