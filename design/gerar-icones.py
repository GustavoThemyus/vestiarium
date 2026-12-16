#!/usr/bin/env python3
"""
Gera os ícones do app (a partir de design/icones/novos-icones.jpg) e a marca V (a partir das artes antigas em design/icones/).

Uso (precisa do Pillow):  python3 design/gerar-icones.py

Para ícone de app o quadrado tem de ir até a borda (o Android e o iOS aplicam a própria máscara), então o
script leva o fundo até os cantos. No ícone escuro, o fundo é refeito mais escuro e os traços claros são afinados.
Saídas: web/public/icones/{claro,escuro}/*.png, web/public/logo-completa.png, web/src/components/marca-dados.ts\ne web/src/app/favicon.ico.
"""
import math
from pathlib import Path
from PIL import Image, ImageChops, ImageDraw, ImageFilter

RAIZ = Path(__file__).resolve().parent.parent
# arte antiga (2000x2000): ainda é a fonte do V e da logo completa dentro do app
ARTES = {"claro": RAIZ / "design/icones/icone-claro.jpg", "escuro": RAIZ / "design/icones/icone-escuro.jpg"}
# arte nova dos ícones: as duas versões lado a lado numa imagem 1600x900 (ícone de ~572 px, com sombra e cantos arredondados)
ARTE_NOVA = RAIZ / "design/icones/novos-icones.jpg"
CAIXA_NOVA = {"claro": (114, 163, 686, 735), "escuro": (914, 163, 1486, 735)}
SAIDA = RAIZ / "web/public/icones"

# Ajustes pedidos para o ícone escuro (sobre a arte nova): fundo de vinho bem mais escuro e traços de luz mais finos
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
    """Encolhe a forma `px` pixels (da arte) em todas as direções, com borda suave.
    Borra e corta no nível em que a borda de uma reta recua `px`: o contorno recua igual para qualquer ângulo."""
    e = px * SS
    nivel = 0.5 * (1 + math.erf(e / (sigma * SS * math.sqrt(2))))
    centro, meia = nivel * 255, 0.06 * 255
    borrada = alfa.filter(ImageFilter.GaussianBlur(sigma * SS))
    return borrada.point(lambda v: _limitar((v - (centro - meia)) * 255 / (2 * meia)))


def _fundo_escuro() -> Image.Image:
    """Fundo de vinho bem escuro: mais claro no alto e no meio, quase preto nas bordas (como na arte, só mais fundo)."""
    base = Image.new("RGB", (LADO, LADO), FUNDO_ESCURO_BORDA)
    brilho = Image.new("RGB", (LADO, LADO), FUNDO_ESCURO_CENTRO)
    raio = Image.radial_gradient("L").resize((int(LADO * 1.7), int(LADO * 1.7)), Image.LANCZOS)  # 0 no centro, 255 na borda
    mascara = Image.new("L", (LADO, LADO), 0)
    mascara.paste(raio.point(lambda v: _limitar(255 * (1 - v / 255) ** 1.5)), (int(LADO * 0.5 - LADO * 0.85), int(LADO * 0.22 - LADO * 0.85)))
    return Image.composite(brilho, base, mascara)


def _glifo_escuro():
    """Separa o desenho claro (cabide, aro e V) do fundo e afina os traços. Devolve (cores, alfa, brilho da borda)."""
    arte = _recortar("escuro")
    lum = arte.convert("L")
    alfa = lum.point(lambda v: _limitar((v - 60) * 255 / 70))
    # o que fica perto da borda do ícone é aro/sombra da própria arte, nunca desenho
    seguro = Image.new("L", (LADO, LADO), 0)
    ImageDraw.Draw(seguro).rounded_rectangle((14 * SS, 14 * SS, LADO - 14 * SS, LADO - 14 * SS), radius=120 * SS, fill=255)
    alfa = ImageChops.multiply(alfa, seguro)
    fino = _erodir(alfa, AFINAR_PX)
    # a arte tinha um fio de luz na borda do traço; o fio é refeito na borda nova, também fino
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
    """A arte clara já tem fundo liso; só preciso levar a cor até os cantos (o recorte traz sombra e o fundo da página)."""
    im = _recortar("claro")
    face = im.getpixel((60 * SS, 60 * SS))
    dentro = Image.new("L", (LADO, LADO), 0)
    ImageDraw.Draw(dentro).rounded_rectangle((0, 0, LADO - 1, LADO - 1), radius=150 * SS, fill=255)
    im = Image.composite(im, Image.new("RGB", (LADO, LADO), face), dentro)
    # vinho do cabide e do V mais escuro: escurece só o desenho (a face creme e a sombra suave ficam como estão)
    desenho = im.convert("L").point(lambda v: _limitar((190 - v) * 255 / 80))
    return Image.composite(im.point(lambda v: round(v * VINHO_CLARO_FATOR)), im, desenho)


def mascaravel(im: Image.Image, lado: int, escala: float, fundo) -> Image.Image:
    """Logo menor no centro: a máscara redonda do Android corta até 10% de cada borda."""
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
    # favicon: o claro, em vários tamanhos
    # RGBA: o Next recusa .ico com PNG sem canal alfa
    claro.resize((256, 256), Image.LANCZOS).convert("RGBA").save(RAIZ / "web/src/app/favicon.ico", sizes=[(16, 16), (32, 32), (48, 48)])
    print("ícones: fundo escuro", FUNDO_ESCURO_CENTRO, "->", FUNDO_ESCURO_BORDA, "| traço afinado em", AFINAR_PX, "px por lado")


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
