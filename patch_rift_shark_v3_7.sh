#!/usr/bin/env bash
set -euo pipefail

python3 - << 'PY'
import struct, zlib
from pathlib import Path

def write_rgba_png(path, w, h, pixels):
    raw = bytearray()
    for y in range(h):
        raw.append(0)
        for x in range(w):
            raw.extend(pixels[y][x])
    def chunk(ctype, data):
        c = ctype + data
        return struct.pack(">I", len(data)) + c + struct.pack(">I", zlib.crc32(c) & 0xffffffff)
    ihdr = struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    Path(path).write_bytes(png)

W, H = 64, 64
base = [[(42, 54, 68, 255) for _ in range(W)] for _ in range(H)]
glow = [[(0, 0, 0, 0) for _ in range(W)] for _ in range(H)]

for y in range(H):
    for x in range(W):
        m = ((x * 7 + y * 5) % 11) - 5
        r = max(24, min(68, 42 + m))
        g = max(32, min(82, 54 + m))
        b = max(46, min(102, 70 + m))
        base[y][x] = (r, g, b, 255)

        if y < 14 or (x >= 28 and y >= 34 and y <= 50 and (x + y) % 5 == 0):
            base[y][x] = (26, 34, 46, 255)
        if (x * 2 + y) % 23 == 0 and y < 44:
            base[y][x] = (108, 46, 54, 255)
        if y in (12, 13, 14, 15) and x in (6, 9, 12, 15):
            base[y][x] = (16, 20, 26, 255)

for y in range(56, 63):
    for x in range(0, 22):
        base[y][x] = (232, 228, 214, 255) if x % 2 == 0 else (34, 20, 26, 255)

for ey, ex in ((6, 3), (6, 4), (7, 3), (7, 4), (6, 18), (6, 19)):
    base[ey][ex] = (104, 242, 255, 255)
    glow[ey][ex] = (86, 236, 255, 255)

write_rgba_png("src/main/resources/assets/qitbcommand/textures/entity/rift_shark.png", W, H, base)
write_rgba_png("src/main/resources/assets/qitbcommand/textures/entity/rift_shark_glow.png", W, H, glow)
print("Redid 64x64 rift_shark.png & rift_shark_glow.png")
PY

python3 - << 'PY'
from pathlib import Path

rr = Path("src/main/java/com/qitb/qitbcommand/client/RiftSharkRenderer.java")
s = rr.read_text()
if "PoseStack" not in s:
    s = s.replace(
        "import net.minecraft.resources.ResourceLocation;",
        "import com.mojang.blaze3d.vertex.PoseStack;\nimport net.minecraft.resources.ResourceLocation;",
        1
    )
    s = s.replace(
        "public ResourceLocation getTextureLocation(RiftSharkEntity entity) {",
        '''@Override
    protected void scale(RiftSharkEntity entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(1.45f, 1.45f, 1.45f);
    }

    @Override
    public ResourceLocation getTextureLocation(RiftSharkEntity entity) {''',
        1
    )
    s = s.replace("@Override\n    @Override", "@Override")
    rr.write_text(s)

me = Path("src/main/java/com/qitb/qitbcommand/ModEntities.java")
s = me.read_text()
s = s.replace('.sized(1.4f, 0.95f)', '.sized(1.9f, 1.3f)')
me.write_text(s)
print("Scaled Rift Shark to 1.45x with 1.9x1.3 hitbox")
PY
