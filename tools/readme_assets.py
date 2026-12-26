"""README 배너와 화면 모음 이미지를 만든다.

    python tools/readme_assets.py <스크린샷 폴더> <글꼴 폴더>

스크린샷 폴더에는 light-main.png, light-cmd.png, light-battle.png, light-officers.png 와
같은 이름의 dark-* 파일이 있어야 한다. 결과는 .github/assets 에 쓴다.
"""
import base64
import pathlib
import re
import sys

from playwright.sync_api import sync_playwright

ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT = ROOT / ".github" / "assets"
SHOTS = pathlib.Path(sys.argv[1])
FONTS = pathlib.Path(sys.argv[2])

world = (ROOT / "core/src/main/kotlin/dev/cheonha/core/World.kt").read_text(encoding="utf-8")
theme = (ROOT / "app/src/main/kotlin/dev/cheonha/app/ui/Theme.kt").read_text(encoding="utf-8")


def block(name):
    return re.search(name + r' = """\n(.*?)"""', world, re.S).group(1).strip()


cities = {}
for line in block("CITY_DATA").splitlines():
    p = line.split("|")
    cities[p[0]] = (int(p[1]), int(p[2]))
roads = [(t.replace("~", "-").split("-"), "~" in t) for t in block("ROAD_DATA").split()]
colors = ["#" + c for c in re.findall(r"Color\(0xFF([0-9A-F]{6})\)", theme.split("val FactionColors")[1].split(")\n\n")[0])]
owner = {}
for line in block("SCENARIO_DATA").split("\n\n")[2].splitlines()[1:]:
    p = line.split("|")
    for c in p[3].split():
        owner[c.split(":")[0]] = colors[int(p[1])]

PAL = {
    "light": dict(bg="#F6F5F2", surface="#FFFFFF", ink="#1B1B1B", sub="#75726B", line="#E2DFD8", water="#7FA9C9"),
    "dark": dict(bg="#000000", surface="#111111", ink="#F2F1EE", sub="#8E8B85", line="#2A2A2A", water="#4F7FA3"),
}


def font_css():
    out = []
    for weight, name in [(400, "regular"), (600, "semibold"), (700, "bold")]:
        data = base64.b64encode((FONTS / f"pretendard_{name}.otf").read_bytes()).decode()
        out.append(f"@font-face{{font-family:P;font-weight:{weight};src:url(data:font/otf;base64,{data})}}")
    return "".join(out)


def map_svg(pal, w, h):
    sx, sy = w / 100, h / 112
    s = min(sx, sy)
    ox, oy = (w - 96 * s) / 2, (h - 108 * s) / 2
    pt = lambda n: (ox + cities[n][0] * s, oy + cities[n][1] * s)
    out = [f'<svg width="{w}" height="{h}" viewBox="0 0 {w} {h}">']
    for (a, b), water in roads:
        (x1, y1), (x2, y2) = pt(a), pt(b)
        dash = ' stroke-dasharray="5 4"' if water else ""
        out.append(f'<line x1="{x1:.1f}" y1="{y1:.1f}" x2="{x2:.1f}" y2="{y2:.1f}" stroke="{pal["water"] if water else pal["line"]}" stroke-width="{1.6 if water else 1.3}"{dash}/>')
    for name in cities:
        x, y = pt(name)
        out.append(f'<circle cx="{x:.1f}" cy="{y:.1f}" r="5.2" fill="{owner.get(name, pal["sub"])}"/>')
    out.append("</svg>")
    return "".join(out)


def banner(lang, mode):
    pal = PAL[mode]
    title = "천하일통" if lang == "ko" else "Cheonha"
    line1 = "군주를 골라 성을 키우고 장수를 모아 천하를 통일하는" if lang == "ko" else "Pick a warlord, build your cities, gather officers"
    line2 = "삼국지 턴제 전략 게임" if lang == "ko" else "and unite China. A turn-based Three Kingdoms game."
    meta = "안드로이드 · 오프라인 · 시나리오 3개 · 장수 190여 명" if lang == "ko" else "Android · offline · 3 scenarios · 190+ officers · Korean UI"
    return f"""<html><head><style>{font_css()}
    body{{margin:0;width:1280px;height:400px;background:{pal['bg']};font-family:P;color:{pal['ink']};display:flex;overflow:hidden}}
    .l{{width:640px;padding:0 0 0 72px;display:flex;flex-direction:column;justify-content:center}}
    .dots span{{display:inline-block;width:14px;height:14px;border-radius:50%;margin-right:7px}}
    h1{{font-size:84px;font-weight:700;margin:14px 0 10px;letter-spacing:-2px;line-height:1}}
    p{{font-size:22px;margin:0;line-height:1.45;color:{pal['sub']}}}
    .meta{{font-size:15px;margin-top:22px;color:{pal['sub']};font-feature-settings:'tnum'}}
    .r{{flex:1;display:flex;align-items:center;justify-content:center}}
    </style></head><body><div class="l">
    <div class="dots"><span style="background:#2F5DA8"></span><span style="background:#C8372D"></span><span style="background:#3E8E41"></span></div>
    <h1>{title}</h1><p>{line1}<br>{line2}</p><div class="meta">{meta}</div></div>
    <div class="r">{map_svg(pal, 520, 380)}</div></body></html>"""


CAPTIONS = {
    "ko": [("main", "지도와 도시"), ("cmd", "명령"), ("battle", "전투"), ("officers", "장수")],
    "en": [("main", "Map and city"), ("cmd", "Orders"), ("battle", "Battle"), ("officers", "Officers")],
}


def gallery(lang, mode):
    pal = PAL[mode]
    cells = []
    for key, caption in CAPTIONS[lang]:
        data = base64.b64encode((SHOTS / f"{mode}-{key}.png").read_bytes()).decode()
        cells.append(f'<figure><div class="ph"><img src="data:image/png;base64,{data}"></div><figcaption>{caption}</figcaption></figure>')
    return f"""<html><head><style>{font_css()}
    body{{margin:0;width:1280px;background:{pal['bg']};font-family:P;color:{pal['sub']};display:flex;justify-content:center;gap:28px;padding:36px 0 30px}}
    figure{{margin:0;text-align:center}}
    .ph{{width:270px;height:600px;border-radius:26px;overflow:hidden;border:1px solid {pal['line']};background:{pal['surface']}}}
    img{{width:270px;display:block}}
    figcaption{{font-size:15px;margin-top:12px}}
    </style></head><body>{''.join(cells)}</body></html>"""


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    with sync_playwright() as pw:
        browser = pw.chromium.launch()
        page = browser.new_page(device_scale_factor=2)
        for lang in ("ko", "en"):
            for mode in ("light", "dark"):
                page.set_viewport_size({"width": 1280, "height": 400})
                page.set_content(banner(lang, mode))
                page.screenshot(path=str(OUT / f"banner-{lang}-{mode}.png"))
                page.set_viewport_size({"width": 1280, "height": 700})
                page.set_content(gallery(lang, mode))
                page.screenshot(path=str(OUT / f"gallery-{lang}-{mode}.png"), full_page=True)
        browser.close()


if __name__ == "__main__":
    main()
