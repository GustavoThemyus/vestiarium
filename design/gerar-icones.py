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

# Ajustes sobre a arte nova: fundo escuro de vinho bem mais escuro; desenho (nos dois ícones) com traço mais grosso e chapado, como os ícones de marca (Facebook, Revolut, LinkedIn)
FUNDO_ESCURO_CENTRO = (52, 7, 19)   # a arte tinha ~ (75, 13, 28) no alto
FUNDO_ESCURO_BORDA = (22, 2, 8)     # e ~ (48, 7, 15) embaixo
ENGROSSAR_PX = 5.0                  # cada traço ganha isso de cada lado, em pixels da arte (traço original: ~21 px -> ~33 px)
COR_DO_TRACO_CLARO = (66, 8, 22)    # traço chapado, sem relevo: lê melhor pequeno, como nos ícones de marca grandes
COR_DO_TRACO_ESCURO = (244, 236, 226)
GLIFO_ESCALA = 1.06                 # tamanho do desenho dentro do ícone (1 = como na arte)
BRILHO_DA_BORDA = (255, 251, 245)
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
    if px < 0:  # engrossar: com o desvio padrão pequeno o nível de corte fica perto de zero e vaza ruído; abre o desvio
        sigma = max(sigma, -px / 1.28)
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
    """Separa o desenho claro (cabide, aro e V) do fundo, engrossa os traços e pinta chapado. Devolve (cores, alfa)."""
    arte = _recortar("escuro")
    lum = arte.convert("L")
    alfa = lum.point(lambda v: _limitar((v - 60) * 255 / 70))
    # o que fica perto da borda do ícone é aro/sombra da própria arte, nunca desenho
    seguro = Image.new("L", (LADO, LADO), 0)
    ImageDraw.Draw(seguro).rounded_rectangle((14 * SS, 14 * SS, LADO - 14 * SS, LADO - 14 * SS), radius=120 * SS, fill=255)
    alfa = ImageChops.multiply(alfa, seguro)
    grosso = _erodir(alfa, -ENGROSSAR_PX)
    return Image.new("RGB", (LADO, LADO), COR_DO_TRACO_ESCURO), grosso


def _escuro(escala: float = 1.0) -> Image.Image:
    cores, alfa = _glifo_escuro()
    return _montar(cores, alfa, _fundo_escuro(), FUNDO_ESCURO_BORDA, escala)


def _glifo_claro():
    """Desenho vinho sobre a face creme: separa o traço escuro, engrossa e devolve (cores, alfa)."""
    arte = _recortar("claro")
    lum = arte.convert("L")
    alfa = lum.point(lambda v: _limitar((190 - v) * 255 / 80))
    seguro = Image.new("L", (LADO, LADO), 0)
    ImageDraw.Draw(seguro).rounded_rectangle((14 * SS, 14 * SS, LADO - 14 * SS, LADO - 14 * SS), radius=120 * SS, fill=255)
    alfa = ImageChops.multiply(alfa, seguro)
    grosso = _erodir(alfa, -ENGROSSAR_PX)
    return Image.new("RGB", (LADO, LADO), COR_DO_TRACO_CLARO), grosso


def _claro(escala: float = 1.0) -> Image.Image:
    arte = _recortar("claro")
    face = arte.getpixel((60 * SS, 60 * SS))
    return _montar(*_glifo_claro(), Image.new("RGB", (LADO, LADO), face), face, escala)


def _montar(cores, alfa, fundo, cor_do_fundo, escala):
    """Põe o desenho sobre o fundo. Com escala < 1 o desenho encolhe no centro e o fundo continua cobrindo tudo (maskable)."""
    escala *= GLIFO_ESCALA
    if escala != 1.0:
        lado = round(LADO * escala)
        off = ((LADO - lado) // 2,) * 2
        c2 = Image.new("RGB", (LADO, LADO), cor_do_fundo)
        a2 = Image.new("L", (LADO, LADO), 0)
        c2.paste(cores.resize((lado, lado), Image.LANCZOS), off)
        a2.paste(alfa.resize((lado, lado), Image.LANCZOS), off)
        cores, alfa = c2, a2
    return Image.composite(cores, fundo, alfa)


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
    _claro(0.84).resize((512, 512), Image.LANCZOS).save(SAIDA / "claro/icon-maskable-512.png", optimize=True)
    _escuro(0.84).resize((512, 512), Image.LANCZOS).save(SAIDA / "escuro/icon-maskable-512.png", optimize=True)
    # favicon: o claro, em vários tamanhos
    # RGBA: o Next recusa .ico com PNG sem canal alfa
    claro.resize((256, 256), Image.LANCZOS).convert("RGBA").save(RAIZ / "web/src/app/favicon.ico", sizes=[(16, 16), (32, 32), (48, 48)])
    print("ícones: fundo escuro", FUNDO_ESCURO_CENTRO, "->", FUNDO_ESCURO_BORDA, "| traço engrossado em", ENGROSSAR_PX, "px por lado")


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
