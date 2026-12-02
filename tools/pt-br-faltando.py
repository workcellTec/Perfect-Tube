#!/usr/bin/env python3
"""Perfect Tube: lista os textos da interface que ainda aparecem em inglês no português.

Junta os textos passados ao tr() no código e os que algum idioma do TubeHaus já traduz, e mostra os que
não estão nem no PT_BR (PtBr.kt) nem no PT (Strings.kt). Também lista as entradas do PT_BR que o código
não usa mais. Nunca falha: só informa. Uso: python3 tools/pt-br-faltando.py [--resumo ARQUIVO]
"""
import os
import re
import sys

RAIZ = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
UI = os.path.join(RAIZ, 'common', 'src', 'app', 'tubehaus', 'ui')
PASTAS = [os.path.join(RAIZ, 'common'), os.path.join(RAIZ, 'android')]
LIT = r'"((?:[^"\\]|\\.)*)"'
IDIOMAS = ['KO', 'ES', 'JA', 'DE', 'ZH', 'PT', 'FR', 'RU', 'HI', 'ID', 'TR', 'BN']


def mapa(texto, nome):
    i = texto.find(f'val {nome} by lazy')
    if i < 0:
        return set()
    j = texto.index('\n) }', i)
    return {chave for chave, _ in re.findall(r'^\s*' + LIT + r'\s+to\s+' + LIT, texto[i:j], re.M)}


def argumentos_do_tr(texto):
    """os textos literais dentro de cada tr(...), inclusive em if/when"""
    for m in re.finditer(r'\btr\(', texto):
        i, nivel, aspas = m.end(), 1, False
        while nivel and i < len(texto):
            c = texto[i]
            if aspas:
                if c == '\\':
                    i += 1
                elif c == '"':
                    aspas = False
            elif c == '"':
                aspas = True
            elif c == '(':
                nivel += 1
            elif c == ')':
                nivel -= 1
            i += 1
        yield from re.findall(LIT, texto[m.end():i])


def main():
    strings = open(os.path.join(UI, 'Strings.kt'), encoding='utf8').read()
    ptbr = open(os.path.join(UI, 'PtBr.kt'), encoding='utf8').read()
    outros = set().union(*(mapa(strings, n) for n in IDIOMAS))
    pt, pt_br = mapa(strings, 'PT'), mapa(ptbr, 'PT_BR')

    no_tr, literais, onde = set(), set(), {}
    for pasta in PASTAS:
        for d, _, arquivos in os.walk(pasta):
            if '/build' in d:
                continue
            for a in arquivos:
                if not a.endswith('.kt') or a in ('Strings.kt', 'PtBr.kt'):
                    continue
                caminho = os.path.join(d, a)
                texto = open(caminho, encoding='utf8').read()
                for s in argumentos_do_tr(texto):
                    no_tr.add(s)
                    onde.setdefault(s, os.path.relpath(caminho, RAIZ))
                for s in re.findall(LIT, texto):
                    literais.add(s)
                    onde.setdefault(s, os.path.relpath(caminho, RAIZ))

    # dentro do tr() também há comparações ("comments", ".msi"): texto de tela tem maiúscula ou espaço
    usados = {s for s in no_tr if re.search(r'[A-Za-z]{2}', s) and re.search(r'[A-Z ]', s) and '$' not in s}
    usados |= literais & outros
    faltando = sorted(s for s in usados if s not in pt_br and s not in pt)
    sobrando = sorted(s for s in pt_br if s not in literais)

    linhas = [f'### Tradução PT-BR: {len(faltando)} texto(s) sem tradução', '']
    linhas += [f'- `{s}` ({onde.get(s, "?")})' for s in faltando]
    if sobrando:
        linhas += ['', f'{len(sobrando)} entrada(s) do PtBr.kt que o código não usa mais:', '']
        linhas += [f'- `{s}`' for s in sobrando]
    saida = '\n'.join(linhas)
    print(saida)
    if '--resumo' in sys.argv:
        with open(sys.argv[sys.argv.index('--resumo') + 1], 'a', encoding='utf8') as f:
            f.write(saida + '\n')


if __name__ == '__main__':
    main()
