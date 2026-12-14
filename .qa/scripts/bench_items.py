"""Spawns N hovering blacklisted dirt items around the QA platform (>= 2 blocks from the player, so no vanilla pickup)."""
import math
import pathlib
import sys

sys.path.insert(0, str(pathlib.Path(__file__).parent))
import mcctl  # noqa: E402

N = int(sys.argv[1])
PX, PZ = 38.5, -7.95
cells = []
for i in range(-9, 10):
    for j in range(-9, 10):
        x, z = PX + i * 0.6, PZ + j * 0.6
        d = math.hypot(x - PX, z - PZ)
        if 2.0 <= d <= 4.0:
            cells.append((x, z))
step = max(1, len(cells) // N)
chosen = cells[::step][:N]
mcctl.run("chat", ["/kill @e[type=item]"])
mcctl.run("chat", ["/tp @s 38.5 100 -7.95 0 30"])
for x, z in chosen:
    mcctl.run("chat", [f'/summon item {x:.2f} 101 {z:.2f} {{Item:{{id:"minecraft:dirt",count:1}},NoGravity:1b,Motion:[0.0,0.0,0.0]}}'])
print("spawned", len(chosen), "of", len(cells), "cells")
