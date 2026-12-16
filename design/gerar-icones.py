#!/usr/bin/env python3
"""
Gera os ícones do app e a marca V a partir das duas artes em design/icones/.

Uso (precisa do Pillow):  python3 design/gerar-icones.py

As artes vêm com os cantos arredondados em branco; para ícone de app o quadrado tem de ir até a borda
(o Android e o iOS aplicam a própria máscara). O script pinta os cantos com a cor de fundo.
Saídas: web/public/icones/{claro,escuro}/*.png, web/public/marca-v.png e web/src/app/favicon.ico.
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


def redesenhar_aro(alfa: Image.Image):
    """Na arte, a barra da arara esconde a metade esquerda do aro. Sem a barra, desenho o aro inteiro:
    elipse medida na arte (x 920-1082, y 933-1170, traço de ~40 px), com supersampling para ficar suave."""
    ss = 4
    px0, py0, larg, alt = 900, 920, 200, 260
    peca = Image.new("L", (larg * ss, alt * ss), 0)
    d = ImageDraw.Draw(peca)
    ext = (920 - px0, 933 - py0, 1082 - px0, 1170 - py0)
    d.ellipse([c * ss for c in ext], fill=255)
    esp = 40
    d.ellipse([(ext[0] + esp) * ss, (ext[1] + esp) * ss, (ext[2] - esp) * ss, (ext[3] - esp) * ss], fill=0)
    peca = peca.resize((larg, alt), Image.LANCZOS)
    alfa.paste(peca, (px0, py0), peca)


def marca_v():
    """Só o V pendurado: aro + V, sem a arara. Vira uma máscara (tinta preta com transparência) para
    o CSS pintar com a cor do tema."""
    im = Image.open(ARTES["claro"]).convert("L")
    tinta, papel = 18, 248  # tom médio do traço e do fundo da arte clara
    alfa = im.point(lambda v: max(0, min(255, round((papel - v) * 255 / (papel - tinta)))))
    px = alfa.load()
    x0, x1, y0, y1 = 590, 1410, 925, 1850  # aro + V
    for y in range(alfa.height):
        for x in range(alfa.width):
            fora = not (x0 <= x <= x1 and y0 <= y <= y1)
            barra = 1005 <= y <= 1082 and not (1014 <= x <= 1099)  # pedaços da arara ao lado do aro
            resto = y < 1170 and not (915 <= x <= 1100)  # nada além do aro acima do V
            anel = y < 1172 and 900 <= x <= 1100  # o aro é redesenhado abaixo
            if fora or barra or resto or anel:
                px[x, y] = 0
    redesenhar_aro(alfa)
    caixa = alfa.getbbox()
    alfa = alfa.crop(caixa)
    altura = 480
    alfa = alfa.resize((round(alfa.width * altura / alfa.height), altura), Image.LANCZOS)
    saida = Image.new("RGBA", alfa.size, (0, 0, 0, 0))
    saida.putalpha(alfa)
    saida.save(RAIZ / "web/public/marca-v.png", optimize=True)
    print("marca-v", saida.size)


if __name__ == "__main__":
    icones()
    marca_v()
