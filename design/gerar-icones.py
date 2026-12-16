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
    """Só o V, sem aro nem arara, como caminho SVG de duas partes: o contorno externo e o vão interno do V.
    Na arte, o aro deixa uma fresta na barra de cima; aqui a fresta é fechada (o topo fica liso) e o vão do V
    continua aberto, igual ao original. Também sai um caminho só do vão, que o carregamento usa como recipiente."""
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
    # o vão começa na primeira linha em que o buraco entre os braços passa de 100 px; acima dele só há a fresta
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
        # média móvel de 5 linhas tira o ruído de 1 px do JPEG; amostra de 3 em 3 linhas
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
    # o vão acaba em ponta: a última linha esquerda e direita se encontram
    xs = [p[0] for p in ext]
    ys = [p[1] for p in ext]
    ox, oy = min(xs), min(ys)
    w, h = max(xs) - ox, max(ys) - oy

    def caminho(pts):
        return "M" + " L".join(f"{round(x - ox, 1):g} {round(y - oy, 1):g}" for x, y in pts) + " Z"

    destino = RAIZ / "web/src/components/marca-dados.ts"
    destino.write_text(
        "// Gerado por design/gerar-icones.py a partir da arte do ícone claro. Não edite à mão.\n"
        f"export const V_LARGURA = {round(w)};\n"
        f"export const V_ALTURA = {round(h)};\n"
        f'/** Contorno externo + vão do V. Use com fillRule="evenodd". */\n'
        f'export const V_CAMINHO = "{caminho(ext)} {caminho(vao)}";\n'
        f'/** Só o vão do V (o recipiente do carregamento). */\n'
        f'export const V_VAO = "{caminho(vao)}";\n',
        encoding="utf-8",
    )
    print("marca V:", round(w), "x", round(h), "| externo", len(ext), "pts | vão", len(vao), "pts")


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
