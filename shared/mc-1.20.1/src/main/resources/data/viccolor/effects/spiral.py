import math

TAU = 2 * math.pi


def emit(ctx):
    t = ctx.time
    arms = 3
    points = 24

    for arm in range(arms):
        for i in range(points):
            progress = i / points
            angle = t * 0.8 + arm * (TAU / arms) + progress * TAU * 2
            radius = 0.3 + progress * 2.0
            x = math.cos(angle) * radius
            z = math.sin(angle) * radius
            y = 0.5 + progress * 2.0 + math.sin(t + progress * 4) * 0.1

            ctx.spawn(
                x,
                y,
                z,
                0.0,
                0.04,
                0.0,
                0x66CCFF,
                0.15 + progress * 0.1,
                45,
            )
