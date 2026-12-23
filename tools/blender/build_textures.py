"""Build mobile-optimized 3D PBR textures, Búnker 17 decals, and CC0 VFX atlas for VECTORFALL.

Sources (all CC0 / project-owned):
- Poly Haven `damaged_concrete_floor` (CC0): https://polyhaven.com/a/damaged_concrete_floor
- ambientCG `Concrete042D` (CC0): https://ambientcg.com/view?id=Concrete042D
- ambientCG `Metal064` (CC0): https://ambientcg.com/view?id=Metal064
- Kenney Particle Pack 1.1 (CC0): https://github.com/Calinou/kenney-particle-pack
- Existing project decals: app/src/main/assets/ground-kit.png

Run:
    python3 tools/blender/build_textures.py --src /path/to/cc0_sources
"""
import argparse
from pathlib import Path

from PIL import Image, ImageChops, ImageEnhance, ImageStat

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "app/src/main/assets/textures3d"
OUT.mkdir(parents=True, exist_ok=True)


def save_jpg(img: Image.Image, path: Path, size: int = 512, quality: int = 84):
    resized = img.convert("RGB").resize((size, size), Image.Resampling.LANCZOS)
    resized.save(path, "JPEG", quality=quality, optimize=True, progressive=False)
    print(f"Wrote {path.relative_to(ROOT)} ({size}x{size}, {path.stat().st_size} B)")


def bake_ao_albedo(diff_path: Path, ao_path: Path | None, target_mean: float, sat: float, ao_strength: float) -> Image.Image:
    diff = Image.open(diff_path).convert("RGB").resize((512, 512), Image.Resampling.LANCZOS)
    if ao_path is not None and ao_path.exists():
        ao = Image.open(ao_path).convert("L").resize((512, 512), Image.Resampling.LANCZOS)
        # Blend AO toward white by (1 - ao_strength) so shadows stay nuanced
        ao_soft = ao.point(lambda v: int(round((1.0 - ao_strength) * 255.0 + ao_strength * v)))
        diff = ImageChops.multiply(diff, ao_soft.convert("RGB"))

    diff = ImageEnhance.Color(diff).enhance(sat)
    cur_mean = ImageStat.Stat(diff.convert("L")).mean[0] / 255.0
    if cur_mean > 1e-3:
        gain = target_mean / cur_mean
        diff = ImageEnhance.Brightness(diff).enhance(gain)
    return diff


def build_bunker_textures(src: Path):
    # 1. Floor concrete: Poly Haven damaged_concrete_floor
    ph = src / "polyhaven"
    floor_albedo = bake_ao_albedo(ph / "diff.jpg", ph / "ao.jpg", target_mean=0.66, sat=0.58, ao_strength=0.45)
    save_jpg(floor_albedo, OUT / "bunker_floor_albedo.jpg", size=512, quality=85)
    save_jpg(Image.open(ph / "nor_gl.jpg"), OUT / "bunker_floor_nrm.jpg", size=512, quality=85)

    # 2. Wall concrete: ambientCG Concrete042D (weathered concrete with subtle rebar rust patina)
    cc = src / "concrete"
    wall_albedo = bake_ao_albedo(
        cc / "Concrete042D_1K-JPG_Color.jpg",
        cc / "Concrete042D_1K-JPG_AmbientOcclusion.jpg",
        target_mean=0.68,
        sat=0.62,
        ao_strength=0.50,
    )
    save_jpg(wall_albedo, OUT / "bunker_wall_albedo.jpg", size=512, quality=85)
    save_jpg(Image.open(cc / "Concrete042D_1K-JPG_NormalGL.jpg"), OUT / "bunker_wall_nrm.jpg", size=512, quality=85)

    # 3. Weathered military metal: ambientCG Metal064 (lifted dark pockets so olive/iron props stay readable)
    mt = src / "metal"
    metal_albedo = bake_ao_albedo(
        mt / "Metal064_1K-JPG_Color.jpg",
        None,
        target_mean=0.76,
        sat=0.50,
        ao_strength=0.0,
    )
    metal_albedo = metal_albedo.point(lambda v: int(min(255, round(72 + v * 0.72))))
    save_jpg(metal_albedo, OUT / "bunker_metal_albedo.jpg", size=512, quality=85)
    save_jpg(Image.open(mt / "Metal064_1K-JPG_NormalGL.jpg"), OUT / "bunker_metal_nrm.jpg", size=512, quality=85)


def build_bunker_decals():
    """Extract 2x2 transparent ground decal atlas from existing repo ground-kit.png."""
    kit = Image.open(ROOT / "app/src/main/assets/ground-kit.png").convert("RGBA")
    cw, ch = kit.width // 4, kit.height // 4
    # Cells: 5 = muddy tire tracks, 6 = sandbags/rubble, 7 = faded stencil arrow, 4 = shell casings/dust
    cells = [5, 6, 7, 4]
    atlas = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
    for i, cell_id in enumerate(cells):
        c, r = cell_id % 4, cell_id // 4
        crop = kit.crop((c * cw + 6, r * ch + 6, (c + 1) * cw - 6, (r + 1) * ch - 6))
        crop = crop.resize((250, 250), Image.Resampling.LANCZOS)
        rgb = ImageEnhance.Color(crop.convert("RGB")).enhance(0.84)
        alpha = crop.getchannel("A")
        merged = Image.merge("RGBA", (*rgb.split(), alpha))
        atlas.paste(merged, ((i % 2) * 256 + 3, (i // 2) * 256 + 3))
    path = OUT / "bunker_decals.png"
    atlas.save(path, "PNG", optimize=True)
    print(f"Wrote {path.relative_to(ROOT)} (512x512, {path.stat().st_size} B)")


def build_vfx_atlas(src: Path):
    """Pack 4x4 CC0 Kenney Particle Pack 1.1 atlas (512x512 RGBA, white RGB + smooth luminance alpha)."""
    kn = src / "kenney"
    tiles = [
        # Row 0: Muzzle flashes & flare
        "muzzle_01.png", "muzzle_02.png", "muzzle_05.png", "flare_01.png",
        # Row 1: Smoke & dust puffs
        "smoke_01.png", "smoke_04.png", "smoke_07.png", "dirt_02.png",
        # Row 2: Fire, flame & scorch
        "fire_01.png", "fire_02.png", "flame_02.png", "scorch_01.png",
        # Row 3: Sparks, tracer streak & ring
        "spark_01.png", "spark_05.png", "trace_01.png", "circle_02.png",
    ]
    atlas = Image.new("RGBA", (512, 512), (255, 255, 255, 0))
    white = Image.new("L", (124, 124), 255)
    for idx, fname in enumerate(tiles):
        im = Image.open(kn / fname).convert("RGBA").resize((124, 124), Image.Resampling.LANCZOS)
        r, g, b, a = im.split()
        lum = ImageChops.lighter(ImageChops.lighter(r, g), b)
        alpha = ImageChops.multiply(lum, a).point(lambda v: 0 if v < 5 else v)
        tile_img = Image.merge("RGBA", (white, white, white, alpha))
        tx = (idx % 4) * 128 + 2
        ty = (idx // 4) * 128 + 2
        atlas.paste(tile_img, (tx, ty))
    path = OUT / "vfx_atlas.png"
    atlas.save(path, "PNG", optimize=True)
    print(f"Wrote {path.relative_to(ROOT)} (512x512, {path.stat().st_size} B)")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--src", required=True, type=Path, help="Folder containing downloaded CC0 sources")
    args = ap.parse_args()
    build_bunker_textures(args.src)
    build_bunker_decals()
    build_vfx_atlas(args.src)


if __name__ == "__main__":
    main()
