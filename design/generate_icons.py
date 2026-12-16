#!/usr/bin/env python3
"""Generates the app icons (from design/icons/new-icons.jpg) and the V mark (from the old artwork in
design/icons/). Usage (needs Pillow): python3 design/generate_icons.py An app icon square must reach
the edge (Android and iOS apply their own mask), so the script takes the background to the corners.
In the dark icon the background is redone darker and the light strokes are thinned. Outputs:
web/public/icons/{claro,escuro}/*.png, web/public/logo-full.png, web/src/components/logo-data.ts and
web/src/app/favicon.ico."""
import math
from pathlib import Path
from PIL import Image, ImageChops, ImageDraw, ImageFilter

RAIZ = Path(__file__).resolve().parent.parent
# old artwork (2000x2000): still the source of the V and of the full logo inside the app
ARTES = {"claro": RAIZ / "design/icons/icon-light.jpg", "escuro": RAIZ / "design/icons/icon-dark.jpg"}
# new icon artwork: both versions side by side in a 1600x900 image (icon of ~572 px, with shadow and rounded corners)
ARTE_NOVA = RAIZ / "design/icons/new-icons.jpg"
CAIXA_NOVA = {"claro": (114, 163, 686, 735), "escuro": (914, 163, 1486, 735)}
SAIDA = RAIZ / "web/public/icons"

# Adjustments requested for the dark icon (over the new artwork): much darker wine background and thinner light strokes
FUNDO_ESCURO_CENTRO = (34, 4, 12)   # a arte tinha ~ (75, 13, 28) no alto
FUNDO_ESCURO_BORDA = (12, 1, 5)     # e ~ (48, 7, 15) embaixo
AFINAR_PX = 1.5                     # quanto cada traço claro perde de cada lado, em pixels da arte (traço original: ~21 px)
BRILHO_DA_BORDA = (255, 251, 245)
VINHO_CLARO_FATOR = 0.7             # multiplica a cor do desenho do ícone claro (menor = mais escuro)
SS = 2                              # trabalha com o dobro da resolução e reduz no fim
LADO = 572 * SS


def _recortar(tema: str) -> Image.Image:
    im = Image.open(ARTE_NOVA).convert("RGB").crop(CAIXA_NOVA[tema])
    return im.resize((LADO, LADO), Image.LANCZOS)


def _limitar(v):
    return max(0, min(255, round(v)))


def _erodir(alfa: Image.Image, px: float, sigma: float = 2.5) -> Image.Image:
    """Shrinks the shape by `px` pixels (of the artwork) in every direction, with a soft edge. Blurs and
cuts at the level where a straight edge recedes `px`: the outline recedes equally at any angle."""
    e = px * SS
    nivel = 0.5 * (1 + math.erf(e / (sigma * SS * math.sqrt(2))))
    centro, meia = nivel * 255, 0.06 * 255
    borrada = alfa.filter(ImageFilter.GaussianBlur(sigma * SS))
    return borrada.point(lambda v: _limitar((v - (centro - meia)) * 255 / (2 * meia)))


def _fundo_escuro() -> Image.Image:
    """Very dark wine background: lighter at the top and middle, almost black at the edges (as in the
artwork, only deeper)."""
    base = Image.new("RGB", (LADO, LADO), FUNDO_ESCURO_BORDA)
    brilho = Image.new("RGB", (LADO, LADO), FUNDO_ESCURO_CENTRO)
    raio = Image.radial_gradient("L").resize((int(LADO * 1.7), int(LADO * 1.7)), Image.LANCZOS)  # 0 no centro, 255 na borda
    mascara = Image.new("L", (LADO, LADO), 0)
    mascara.paste(raio.point(lambda v: _limitar(255 * (1 - v / 255) ** 1.5)), (int(LADO * 0.5 - LADO * 0.85), int(LADO * 0.22 - LADO * 0.85)))
    return Image.composite(brilho, base, mascara)


def _glifo_escuro():
    """Separates the light drawing (hanger, ring and V) from the background and thins the strokes. Returns
(colors, alpha, edge highlight)."""
    arte = _recortar("escuro")
    lum = arte.convert("L")
    alfa = lum.point(lambda v: _limitar((v - 60) * 255 / 70))
    # what is near the icon edge is the artwork's own ring/shadow, never drawing
    seguro = Image.new("L", (LADO, LADO), 0)
    ImageDraw.Draw(seguro).rounded_rectangle((14 * SS, 14 * SS, LADO - 14 * SS, LADO - 14 * SS), radius=120 * SS, fill=255)
    alfa = ImageChops.multiply(alfa, seguro)
    fino = _erodir(alfa, AFINAR_PX)
    # the artwork had a line of light on the stroke edge; the line is redone on the new edge, also thin
    interno = _erodir(fino, 1.6)
    fio = ImageChops.subtract(fino, interno).point(lambda v: _limitar(v * 0.65))
    cores = Image.composite(Image.new("RGB", (LADO, LADO), BRILHO_DA_BORDA), arte, fio)
    return cores, fino


def _escuro(escala: float = 1.0) -> Image.Image:
    cores, alfa = _glifo_escuro()
    fundo = _fundo_escuro()
    if escala != 1.0:  # versão "maskable": o desenho encolhe e o fundo continua cobrindo tudo
        lado = round(LADO * escala)
        off = ((LADO - lado) // 2,) * 2
        c2 = Image.new("RGB", (LADO, LADO), FUNDO_ESCURO_BORDA)
        a2 = Image.new("L", (LADO, LADO), 0)
        c2.paste(cores.resize((lado, lado), Image.LANCZOS), off)
        a2.paste(alfa.resize((lado, lado), Image.LANCZOS), off)
        cores, alfa = c2, a2
    return Image.composite(cores, fundo, alfa)


def _claro() -> Image.Image:
    """The light artwork already has a flat background; only the color needs to reach the corners (the crop
brings shadow and page background)."""
    im = _recortar("claro")
    face = im.getpixel((60 * SS, 60 * SS))
    dentro = Image.new("L", (LADO, LADO), 0)
    ImageDraw.Draw(dentro).rounded_rectangle((0, 0, LADO - 1, LADO - 1), radius=150 * SS, fill=255)
    im = Image.composite(im, Image.new("RGB", (LADO, LADO), face), dentro)
    # darker wine for the hanger and the V: darkens only the drawing (the cream face and soft shadow stay as they are)
    desenho = im.convert("L").point(lambda v: _limitar((190 - v) * 255 / 80))
    return Image.composite(im.point(lambda v: round(v * VINHO_CLARO_FATOR)), im, desenho)


def mascaravel(im: Image.Image, lado: int, escala: float, fundo) -> Image.Image:
    """Smaller logo in the middle: Android's round mask cuts up to 10% of each edge."""
    tela = Image.new("RGB", (lado, lado), fundo)
    miolo = int(lado * escala)
    tela.paste(im.resize((miolo, miolo), Image.LANCZOS), ((lado - miolo) // 2, (lado - miolo) // 2))
    return tela


def icones():
    claro, escuro = _claro(), _escuro()
    for tema, im in (("claro", claro), ("escuro", escuro)):
        pasta = SAIDA / tema
        pasta.mkdir(parents=True, exist_ok=True)
        for lado in (192, 512):
            im.resize((lado, lado), Image.LANCZOS).save(pasta / f"icon-{lado}.png", optimize=True)
        im.resize((180, 180), Image.LANCZOS).save(pasta / "apple-180.png", optimize=True)
    face = claro.getpixel((8, 8))
    mascaravel(claro, 512, 0.84, face).save(SAIDA / "claro/icon-maskable-512.png", optimize=True)
    _escuro(0.84).resize((512, 512), Image.LANCZOS).save(SAIDA / "escuro/icon-maskable-512.png", optimize=True)
    # favicon: the light one, in several sizes
    # RGBA: Next rejects a .ico with a PNG without alpha channel
    claro.resize((256, 256), Image.LANCZOS).convert("RGBA").save(RAIZ / "web/src/app/favicon.ico", sizes=[(16, 16), (32, 32), (48, 48)])
    print("ícones: fundo escuro", FUNDO_ESCURO_CENTRO, "->", FUNDO_ESCURO_BORDA, "| traço afinado em", AFINAR_PX, "px por lado")


PREENCHER_MIOLO = True  # True: V todo cheio (triângulo de cabeça pra baixo, sem buracos). False: mantém o vão interno.


def _simplifica(pts, eps):
    """Ramer-Douglas-Peucker: removes points the straight line already describes (the artwork edge has JPEG
noise)."""
    if len(pts) < 3:
        return pts
    (x1, y1), (x2, y2) = pts[0], pts[-1]
    dx, dy = x2 - x1, y2 - y1
    norma = (dx * dx + dy * dy) ** 0.5 or 1.0
    pior, k = 0.0, 0
    for n in range(1, len(pts) - 1):
        d = abs(dy * pts[n][0] - dx * pts[n][1] + x2 * y1 - y2 * x1) / norma
        if d > pior:
            pior, k = d, n
    if pior <= eps:
        return [pts[0], pts[-1]]
    return _simplifica(pts[: k + 1], eps)[:-1] + _simplifica(pts[k:], eps)


def marca_v():
    """Just the V, without ring or rack, as a two-part SVG path: the outer contour and the inner gap of the
V. In the artwork the ring leaves a slit in the top bar; here the slit is closed (the top is smooth)
and the gap of the V stays open, as in the original. A path of only the gap also comes out, used by
the loading animation as its container."""
    im = Image.open(ARTES["claro"]).convert("L")
    x0, x1, y0, y1 = 560, 1440, 1181, 1850  # só o V: começa abaixo da fresta/haste do aro
    tinta = im.crop((x0, y0, x1, y1)).point(lambda v: 255 if v < 128 else 0)
    larg, alt = tinta.size
    dados = tinta.load()

    def trechos(y):
        t, dentro = [], False
        for x in range(larg):
            if dados[x, y] and not dentro:
                ini, dentro = x, True
            elif not dados[x, y] and dentro:
                t.append((ini, x))
                dentro = False
        if dentro:
            t.append((ini, larg))
        return t

    linhas = {y: trechos(y) for y in range(alt)}
    util = [y for y, t in linhas.items() if t]
    ymin, ymax = util[0], util[-1] + 1
    # the gap starts at the first row where the hole between the arms is over 100 px; above it there is only the slit
    topo_vao = next(y for y in util if len(linhas[y]) >= 2 and linhas[y][1][0] - linhas[y][0][1] > 100)

    ext_e, ext_d, vao_e, vao_d = [], [], [], []
    for y in util:
        t = linhas[y]
        ext_e.append((t[0][0], y))
        ext_d.append((t[-1][1], y))
        if y >= topo_vao and len(t) >= 2 and t[1][0] - t[0][1] >= 3:
            vao_e.append((t[0][1], y))
            vao_d.append((t[1][0], y))

    def suave(pts):
        # moving average of 5 rows removes the 1 px JPEG noise; samples every 3 rows
        por_y = {y: x for x, y in pts}
        ys = sorted(por_y)
        out = []
        for k in range(0, len(ys), 3):
            viz = [por_y[v] for v in ys[max(0, k - 2): k + 3]]
            out.append((sum(viz) / len(viz), ys[k]))
        if out[-1][1] != ys[-1]:
            out.append((por_y[ys[-1]], ys[-1]))
        return out

    ext = _simplifica(suave(ext_e), 1.1) + _simplifica(list(reversed(suave(ext_d))), 1.1)
    vao = _simplifica(suave(vao_e), 1.1) + _simplifica(list(reversed(suave(vao_d))), 1.1)
    # the gap ends in a point: the last left and right rows meet
    xs = [p[0] for p in ext]
    ys = [p[1] for p in ext]
    ox, oy = min(xs), min(ys)
    w, h = max(xs) - ox, max(ys) - oy

    def caminho(pts):
        return "M" + " L".join(f"{round(x - ox, 1):g} {round(y - oy, 1):g}" for x, y in pts) + " Z"

    destino = RAIZ / "web/src/components/logo-data.ts"
    destino.write_text(
        "// Gerado por design/generate_icons.py a partir da arte do ícone claro. Não edite à mão.\n"
        f"export const V_WIDTH = {round(w)};\n"
        f"export const V_HEIGHT = {round(h)};\n"
        f'/** Contorno externo + vão do V. Use com fillRule="evenodd". */\n'
        f'export const V_PATH = "{caminho(ext)} {caminho(vao)}";\n'
        f'/** Só o vão do V (o recipiente do carregamento). */\n'
        f'export const V_GAP = "{caminho(vao)}";\n',
        encoding="utf-8",
    )
    print("marca V:", round(w), "x", round(h), "| externo", len(ext), "pts | vão", len(vao), "pts")


def logo_completa():
    """Rack + ring + V, as a mask (black ink with transparency), for the account picker screen."""
    im = Image.open(ARTES["claro"]).convert("L")
    tinta, papel = 18, 248
    # below ~6% is JPEG noise on the paper: becomes transparent (otherwise the mask shows a haze)
    alfa = im.point(lambda v: 0 if (papel - v) * 255 / (papel - tinta) < 16 else max(0, min(255, round((papel - v) * 255 / (papel - tinta)))))
    alfa = alfa.crop((230, 150, 1770, 1850))
    altura = 640
    alfa = alfa.resize((round(alfa.width * altura / alfa.height), altura), Image.LANCZOS)
    saida = Image.new("RGBA", alfa.size, (0, 0, 0, 0))
    saida.putalpha(alfa)
    saida.save(RAIZ / "web/public/logo-full.png", optimize=True)
    print("logo completa", saida.size)


if __name__ == "__main__":
    icones()
    marca_v()
    logo_completa()
