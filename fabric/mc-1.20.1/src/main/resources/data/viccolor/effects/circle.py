import math

TAU = 2 * math.pi


def emit(ctx):
    t = ctx.time
    radius = 2.0
    samples = 32

    for i in range(samples):
        angle = (i / samples) * TAU + t * 0.2
        x = math.cos(angle) * radius
        z = math.sin(angle) * radius
        y = 1.0 + math.sin(t * 2 + angle) * 0.2

        ctx.spawn(
            x,
            y,
            z,
            0.0,
            0.03,
            0.0,
            0xFFAA33,
            0.2,
            40,
        )
