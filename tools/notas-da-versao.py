#!/usr/bin/env python3
"""Notas de versão do Perfect Tube a partir das mensagens de commit do push.

Uso: notas-da-versao.py <evento.json> [mensagem de reserva]
Escreve em stdout a seção "### Novidades" que o app mostra no aviso de atualização:
- o título de cada commit vira um item em negrito (sem o "(#N)" do PR);
- os itens "- " do corpo viram subitens, com as linhas quebradas juntadas;
- sem itens "- ", os "* " do corpo (títulos dos commits de um PR) viram os subitens;
- linhas de assinatura (Co-Authored-By, Claude-Session...) e separadores ficam de fora.
Sem commits no evento (execução manual), usa a mensagem de reserva.
"""
import json
import re
import sys

TRAILER = re.compile(r"^(co-authored-by|claude-session|signed-off-by)\s*:", re.I)


def points(lines, mark):
    out = []
    for raw in lines:
        line = raw.strip()
        if line.startswith(mark + " "):
            out.append(line[2:].strip())
        elif out and raw.startswith("  ") and line and not line.startswith(("- ", "* ")):
            out[-1] += " " + line
    return out


def note(message):
    lines = [l for l in message.replace("\r", "").split("\n") if not TRAILER.match(l.strip())]
    lines = [l for l in lines if not re.fullmatch(r"-{3,}", l.strip())]
    if not lines or not lines[0].strip():
        return []
    title = re.sub(r"\s*\(#\d+\)$", "", lines[0].strip())
    body = lines[1:]
    subs = points(body, "-") or [p for p in points(body, "*") if p.lower() != title.lower()]
    return [f"- **{title}**"] + [f"  - {p}" for p in subs]


def main():
    event = json.load(open(sys.argv[1])) if len(sys.argv) > 1 else {}
    messages = [c.get("message", "") for c in event.get("commits") or []]
    if not messages and len(sys.argv) > 2:
        messages = [sys.argv[2]]
    out = [l for m in messages for l in note(m)]
    print("### Novidades")
    print("\n".join(out) if out else "- Melhorias internas")


if __name__ == "__main__":
    main()
