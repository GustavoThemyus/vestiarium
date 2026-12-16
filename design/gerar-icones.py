#!/usr/bin/env python3
"""
Gera os ícones do app e a marca V a partir das duas artes em design/icones/.

Uso (precisa do Pillow):  python3 design/gerar-icones.py

As artes vêm com os cantos arredondados em branco; para ícone de app o quadrado tem de ir até a borda
(o Android e o iOS aplicam a própria máscara). O script pinta os cantos com a cor de fundo.
Saídas: web/public/icones/{claro,escuro}/*.png, web/public/logo-completa.png, web/src/components/marca-dados.ts\ne web/src/app/favicon.ico.
"""
from pathlib import Path
from PIL import Image, ImageDraw

RAIZ = Path(__file__).resolve().parent.parent
ARTES = {"claro": RAIZ / "design/icones/icone-claro.jpg", "escuro": RAIZ / "design/icones/icone-escuro.jpg"}
FUNDO = {"claro": (0xF8, 0xF9, 0xF3), "escuro": (0x2B, 0x06, 0x0D)}
CANTO = 460  # lado do quadrado de canto que contém só o arredondado branco (medido: o arco começa em ~130 na diagonal)
SAIDA = RAIZ / "web/public/icones"


def quadrado(tema: str) -> Image.Image:
    im = Image.open(ARTES[tema]).convert("RGB")
    d = ImageDraw.Draw(im)
    w, h = im.size
    for x0, y0 in ((0, 0), (w - CANTO, 0), (0, h - CANTO), (w - CANTO, h - CANTO)):
        d.rectangle((x0, y0, x0 + CANTO - 1, y0 + CANTO - 1), fill=FUNDO[tema])
    return im


def mascaravel(im: Image.Image, lado: int, escala: float, fundo) -> Image.Image:
    """Logo menor no centro: a máscara redonda do Android corta até 10% de cada borda."""
    tela = Image.new("RGB", (lado, lado), fundo)
    miolo = int(lado * escala)
    tela.paste(im.resize((miolo, miolo), Image.LANCZOS), ((lado - miolo) // 2, (lado - miolo) // 2))
    return tela


def icones():
    for tema in ARTES:
        im = quadrado(tema)
        pasta = SAIDA / tema
        pasta.mkdir(parents=True, exist_ok=True)
        for lado in (192, 512):
            im.resize((lado, lado), Image.LANCZOS).save(pasta / f"icon-{lado}.png", optimize=True)
        mascaravel(im, 512, 0.84, FUNDO[tema]).save(pasta / "icon-maskable-512.png", optimize=True)
        im.resize((180, 180), Image.LANCZOS).save(pasta / "apple-180.png", optimize=True)
    # favicon: o claro, em vários tamanhos
    # RGBA: o Next recusa .ico com PNG sem canal alfa
    quadrado("claro").convert("RGBA").save(RAIZ / "web/src/app/favicon.ico", sizes=[(16, 16), (32, 32), (48, 48)])


PREENCHER_MIOLO = True  # True: V todo cheio (triângulo de cabeça pra baixo, sem buracos). False: mantém o vão interno.


def _simplifica(pts, eps):
    """Ramer-Douglas-Peucker: tira pontos que a reta já descreve (a borda da arte tem ruído de JPEG)."""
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
    """Só o V, sem aro nem arara, como caminho SVG. A arte vira uma silhueta: em cada linha vale do primeiro ao
    último pixel de tinta, então a fenda do aro e o vão interno somem. O SVG serve ao cabeçalho, ao login e à
    animação de carregamento (o traço percorre o contorno)."""
    im = Image.open(ARTES["claro"]).convert("L")
    x0, x1, y0, y1 = 560, 1440, 1172, 1850  # só o V (abaixo do aro)
    tinta = im.crop((x0, y0, x1, y1)).point(lambda v: 255 if v < 128 else 0)
    larg, alt = tinta.size
    dados = tinta.load()
    esq, dir_ = [], []
    for y in range(alt):
        xs = [x for x in range(larg) if dados[x, y]]
        if not xs:
            esq.append(None)
            dir_.append(None)
            continue
        esq.append(xs[0])
        dir_.append(xs[-1] + 1)
        if not PREENCHER_MIOLO:
            raise SystemExit("PREENCHER_MIOLO=False ainda não implementado: use o contorno com vão")
    linhas = [y for y in range(alt) if esq[y] is not None]
    ymin, ymax = linhas[0], linhas[-1] + 1
    # suaviza o ruído de 1 px da borda (média de 5 linhas) e amostra de 3 em 3 linhas
    def media(v, y):
        viz = [v[k] for k in range(max(ymin, y - 2), min(ymax, y + 3)) if v[k] is not None]
        return sum(viz) / len(viz)
    amostra = list(range(ymin, ymax, 3)) + [ymax - 1]
    lado_e = [(media(esq, y), y) for y in amostra]
    lado_d = [(media(dir_, y), y) for y in amostra]
    contorno = _simplifica(lado_e, 1.1) + _simplifica(list(reversed(lado_d)), 1.1)
    xs = [p[0] for p in contorno]
    ys = [p[1] for p in contorno]
    ox, oy = min(xs), min(ys)
    w, h = max(xs) - ox, max(ys) - oy
    pts = [(round(x - ox, 1), round(y - oy, 1)) for x, y in contorno]
    d = "M" + " L".join(f"{x:g} {y:g}" for x, y in pts) + " Z"
    destino = RAIZ / "web/src/components/marca-dados.ts"
    destino.write_text(
        "// Gerado por design/gerar-icones.py a partir da arte do ícone claro. Não edite à mão.\n"
        f"export const V_LARGURA = {round(w)};\n"
        f"export const V_ALTURA = {round(h)};\n"
        f'export const V_CAMINHO = "{d}";\n',
        encoding="utf-8",
    )
    print("marca V:", round(w), "x", round(h), "|", len(pts), "pontos")


def logo_completa():
    """Arara + aro + V, como máscara (tinta preta com transparência), para a tela de escolher a conta."""
    im = Image.open(ARTES["claro"]).convert("L")
    tinta, papel = 18, 248
    # abaixo de ~6% é ruído de JPEG no papel: vira transparente (senão a máscara mostra uma névoa)
    alfa = im.point(lambda v: 0 if (papel - v) * 255 / (papel - tinta) < 16 else max(0, min(255, round((papel - v) * 255 / (papel - tinta)))))
    alfa = alfa.crop((230, 150, 1770, 1850))
    altura = 640
    alfa = alfa.resize((round(alfa.width * altura / alfa.height), altura), Image.LANCZOS)
    saida = Image.new("RGBA", alfa.size, (0, 0, 0, 0))
    saida.putalpha(alfa)
    saida.save(RAIZ / "web/public/logo-completa.png", optimize=True)
    print("logo completa", saida.size)


if __name__ == "__main__":
    icones()
    marca_v()
    logo_completa()
