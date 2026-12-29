import math


def emit(ctx):
    t = ctx.time
    height = 4.0
    segments = 20

    for i in range(segments):
        progress = i / max(segments - 1, 1)
        y = progress * height
        wobble = math.sin(t * 3 + progress * 6) * 0.15
        x = wobble
        z = math.cos(t * 2 + progress * 4) * 0.1

        hue = int((progress * 180 + t * 40) % 360)
        color = 0xFF0000 | (int(128 + 127 * math.sin(math.radians(hue * 2))) << 8) | int(64 + 64 * progress)

        ctx.spawn(
            x,
            y,
            z,
            0.0,
            0.06,
            0.0,
            color & 0xFFFFFF,
            0.12 + progress * 0.08,
            35,
        )
