#!/usr/bin/env python3
"""
Generate Paint Mixer app icon: two overlapping paint drops.
Clean flat design. Renders at 4x then downscales for anti-aliasing.
"""

from PIL import Image, ImageDraw, ImageFilter
import math
import os

# === Colors ===
TERRACOTTA = (181, 101, 74)      # #B5654A
TEAL = (74, 138, 181)            # #4A8AB5
CANVAS_BG = (232, 221, 208)      # #E8DDD0


def _srgb_to_linear(c):
    """Convert sRGB 0-255 to linear 0-1."""
    s = c / 255.0
    return s / 12.92 if s <= 0.04045 else ((s + 0.055) / 1.055) ** 2.4


def _linear_to_srgb(c):
    """Convert linear 0-1 to sRGB 0-255."""
    s = c * 12.92 if c <= 0.0031308 else 1.055 * (c ** (1.0 / 2.4)) - 0.055
    return max(0, min(255, int(round(s * 255))))


def subtractive_mix(c1, c2):
    """Mix two colors using weighted geometric mean in linear RGB (equal parts)."""
    eps = 0.005
    result = []
    for a, b in zip(c1, c2):
        la = max(_srgb_to_linear(a), eps)
        lb = max(_srgb_to_linear(b), eps)
        mixed = (la * lb) ** 0.5  # geometric mean (equal weight)
        result.append(_linear_to_srgb(mixed))
    return tuple(result)


BLEND = subtractive_mix(TERRACOTTA, TEAL)

SS = 4  # supersampling


def _cubic_bezier(p0, p1, p2, p3, steps=50):
    """Return points along a cubic bezier curve."""
    pts = []
    for i in range(steps + 1):
        t = i / steps
        u = 1 - t
        x = u**3*p0[0] + 3*u**2*t*p1[0] + 3*u*t**2*p2[0] + t**3*p3[0]
        y = u**3*p0[1] + 3*u**2*t*p1[1] + 3*u*t**2*p2[1] + t**3*p3[1]
        pts.append((x, y))
    return pts


def draw_drop(draw, cx, cy, r, color):
    """
    Draw a teardrop using explicit cubic bezier curves.
    Shape: tip at top, widest about 60% down, rounded bottom.
    Defined in normalized coords (-1..1 x, 0..1 y) then scaled.
    """
    # Drop proportions: width = 2*r, height = 3*r
    w = r       # half-width at widest point
    h = r * 3   # total height

    # Key points (relative to cx, cy as center of bounding box):
    top = cy - h * 0.5        # tip
    bot = cy + h * 0.5        # bottom
    widest_y = cy + h * 0.05  # widest point ~55% down

    # Right side: tip -> widest
    # Rounder tip: first control pulls outward sooner for a smoother,
    # rounder transition. Second control eases into the widest point gently.
    p0 = (cx, top)                               # tip
    p1 = (cx + w * 0.35, top + h * 0.05)         # control: pulls outward early for round tip
    p2 = (cx + w * 0.95, widest_y - h * 0.25)    # control: smooth ease into width
    p3 = (cx + w, widest_y)                       # widest point right

    right_upper = _cubic_bezier(p0, p1, p2, p3, 60)

    # Segment 2: Widest to bottom — true round bottom
    # Use the standard circle approximation: control points at 0.55 * radius from endpoint
    bot_h = bot - widest_y  # height of bottom segment
    p0 = (cx + w, widest_y)                        # widest right
    p1 = (cx + w, widest_y + bot_h * 0.55)        # control: stays at full width
    p2 = (cx + w * 0.55, bot)                      # control: wide at bottom level
    p3 = (cx, bot)                                  # bottom center

    right_lower = _cubic_bezier(p0, p1, p2, p3, 60)

    # Left side: mirror of right (bottom to tip)
    left_lower = [(2 * cx - x, y) for x, y in reversed(right_lower)]
    left_upper = [(2 * cx - x, y) for x, y in reversed(right_upper)]

    # Combine: right upper + right lower + left lower + left upper
    points = right_upper + right_lower[1:] + left_lower[1:] + left_upper[1:]

    draw.polygon(points, fill=color)


def create_drops(size, drop_scale=0.65):
    """Create two overlapping drops at 4x then downscale."""
    hi = size * SS
    img = Image.new('RGBA', (hi, hi), (0, 0, 0, 0))

    center = hi / 2
    drop_r = hi * drop_scale * 0.26
    offset_x = hi * drop_scale * 0.15

    left_cx = center - offset_x
    left_cy = center
    right_cx = center + offset_x
    right_cy = center

    # Masks for overlap
    left_mask = Image.new('L', (hi, hi), 0)
    draw_drop(ImageDraw.Draw(left_mask), left_cx, left_cy, drop_r, 255)

    right_mask = Image.new('L', (hi, hi), 0)
    draw_drop(ImageDraw.Draw(right_mask), right_cx, right_cy, drop_r, 255)

    # Left drop
    layer = Image.new('RGBA', (hi, hi), (0, 0, 0, 0))
    draw_drop(ImageDraw.Draw(layer), left_cx, left_cy, drop_r, (*TERRACOTTA, 255))
    img = Image.alpha_composite(img, layer)

    # Right drop
    layer = Image.new('RGBA', (hi, hi), (0, 0, 0, 0))
    draw_drop(ImageDraw.Draw(layer), right_cx, right_cy, drop_r, (*TEAL, 255))
    img = Image.alpha_composite(img, layer)

    # Overlap blend
    overlap_mask = Image.new('L', (hi, hi), 0)
    lp, rp, op = left_mask.load(), right_mask.load(), overlap_mask.load()
    for y in range(hi):
        for x in range(hi):
            if lp[x, y] > 128 and rp[x, y] > 128:
                op[x, y] = 255

    blend = Image.new('RGBA', (hi, hi), (*BLEND, 255))
    blend.putalpha(overlap_mask)
    img = Image.alpha_composite(img, blend)

    # === Subtle lighting: light from top-left ===
    # Left drop: more highlight (faces light), less shadow
    # Right drop: less highlight (away from light), more shadow

    for dcx, dcy, mask, hl_alpha, sh_alpha in [
        (left_cx, left_cy, left_mask, 18, 10),   # left: subtle highlight, very light shadow
        (right_cx, right_cy, right_mask, 6, 16),  # right: barely there highlight, subtle shadow
    ]:
        # Highlight: soft ellipse offset toward upper-left
        hl = Image.new('RGBA', (hi, hi), (0, 0, 0, 0))
        hd = ImageDraw.Draw(hl)
        hr = drop_r * 0.65
        hcx = dcx - drop_r * 0.3
        hcy = dcy - drop_r * 0.4
        hd.ellipse([hcx - hr, hcy - hr, hcx + hr, hcy + hr],
                    fill=(255, 255, 255, hl_alpha))
        hl = hl.filter(ImageFilter.GaussianBlur(radius=drop_r * 0.25))
        hl_a = hl.getchannel('A')
        clipped_a = Image.composite(hl_a, Image.new('L', (hi, hi), 0), mask)
        hl.putalpha(clipped_a)
        img = Image.alpha_composite(img, hl)

        # Shadow: soft ellipse offset toward lower-right
        sh = Image.new('RGBA', (hi, hi), (0, 0, 0, 0))
        sd = ImageDraw.Draw(sh)
        sr = drop_r * 0.6
        scx = dcx + drop_r * 0.3
        scy = dcy + drop_r * 0.45
        sd.ellipse([scx - sr, scy - sr, scx + sr, scy + sr],
                    fill=(0, 0, 0, sh_alpha))
        sh = sh.filter(ImageFilter.GaussianBlur(radius=drop_r * 0.25))
        sh_a = sh.getchannel('A')
        clipped_a = Image.composite(sh_a, Image.new('L', (hi, hi), 0), mask)
        sh.putalpha(clipped_a)
        img = Image.alpha_composite(img, sh)

    # Downscale
    return img.resize((size, size), Image.LANCZOS)


def create_icon(size):
    """Full icon: background circle + drops."""
    hi = size * SS
    bg = Image.new('RGBA', (hi, hi), (0, 0, 0, 0))
    d = ImageDraw.Draw(bg)
    m = int(hi * 0.01)
    d.ellipse([m, m, hi - m, hi - m], fill=(*CANVAS_BG, 255))
    bg = bg.resize((size, size), Image.LANCZOS)

    drops = create_drops(size)
    return Image.alpha_composite(bg, drops)


def create_ios_icon(size=1024):
    """iOS icon: full square canvas background + larger drops (iOS applies its own mask)."""
    bg = Image.new('RGB', (size, size), CANVAS_BG)
    drops = create_drops(size, drop_scale=0.78)
    bg.paste(drops, (0, 0), drops)
    return bg


def create_adaptive_foreground(size=1024):
    """Android adaptive foreground — drops only, sized for safe zone."""
    return create_drops(size, drop_scale=0.55)


def main():
    project = '/Users/tarikrahmatallah/programming/kmp/pcm'
    android_res = f'{project}/composeApp/src/androidMain/res'
    ios_assets = f'{project}/iosApp/iosApp/Assets.xcassets/AppIcon.appiconset'

    # Android legacy
    for folder, size in {'mipmap-mdpi': 48, 'mipmap-hdpi': 72, 'mipmap-xhdpi': 96,
                          'mipmap-xxhdpi': 144, 'mipmap-xxxhdpi': 192}.items():
        icon = create_icon(size)
        path = f'{android_res}/{folder}'
        os.makedirs(path, exist_ok=True)
        icon.save(f'{path}/ic_launcher.png', 'PNG')
        icon.save(f'{path}/ic_launcher_round.png', 'PNG')
        print(f'  ✓ {folder}: {size}x{size}')

    # Android adaptive foreground
    old_xml = f'{android_res}/drawable-v24/ic_launcher_foreground.xml'
    if os.path.exists(old_xml):
        os.remove(old_xml)
    fg = create_adaptive_foreground(1024)
    fg.save(f'{android_res}/drawable-v24/ic_launcher_foreground.png', 'PNG')
    print(f'  ✓ adaptive foreground: 1024x1024')

    # Background
    with open(f'{android_res}/drawable/ic_launcher_background.xml', 'w') as f:
        f.write('<?xml version="1.0" encoding="utf-8"?>\n')
        f.write('<shape xmlns:android="http://schemas.android.com/apk/res/android">\n')
        f.write('    <solid android:color="#E8DDD0" />\n')
        f.write('</shape>\n')
    print(f'  ✓ adaptive background')

    # Adaptive icon XMLs
    for name in ['ic_launcher.xml', 'ic_launcher_round.xml']:
        with open(f'{android_res}/mipmap-anydpi-v26/{name}', 'w') as f:
            f.write('<?xml version="1.0" encoding="utf-8"?>\n')
            f.write('<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n')
            f.write('    <background android:drawable="@drawable/ic_launcher_background" />\n')
            f.write('    <foreground android:drawable="@drawable/ic_launcher_foreground" />\n')
            f.write('</adaptive-icon>\n')
        print(f'  ✓ {name}')

    # iOS
    ios_icon = create_ios_icon(1024)
    ios_icon.save(f'{ios_assets}/app-icon-1024.png', 'PNG')
    print(f'  ✓ iOS: 1024x1024')

    # Play Store
    store = create_icon(512)
    store_flat = Image.new('RGB', (512, 512), CANVAS_BG)
    store_flat.paste(store, (0, 0), store)
    store_flat.save(f'{project}/playstore-icon-512.png', 'PNG')
    print(f'  ✓ Play Store: 512x512')

    # In-app logo (drops only, transparent background, for top bar)
    common_drawable = f'{project}/composeApp/src/commonMain/composeResources/drawable'
    logo = create_drops(256, drop_scale=0.9)
    logo.save(f'{common_drawable}/ic_app_logo.png', 'PNG')
    print(f'  ✓ In-app logo: 256x256')

    print('\n✅ Done!')


if __name__ == '__main__':
    main()
