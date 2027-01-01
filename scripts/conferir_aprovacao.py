#!/usr/bin/env python3
"""Trava de publicação: só passa se o avaliador aprovou exatamente este conteúdo.

A aprovação vale para os hashes git de finance-control/, scripts/ e .github/.
Qualquer mudança depois dela invalida a aprovação.

  conferir_aprovacao.py hashes    mostra o que o avaliador deve registrar
  conferir_aprovacao.py conferir  sai com erro se não houver aprovação válida
"""
import json, re, subprocess, sys
from pathlib import Path

RAIZ = Path(__file__).resolve().parent.parent
PARTES = ["finance-control", "scripts", ".github"]


def git(*a):
    return subprocess.run(["git", "-C", str(RAIZ), *a], check=True, capture_output=True, text=True).stdout.strip()


def versao():
    t = git("show", "HEAD:finance-control/app/build.gradle.kts")
    codigo = re.findall(r"^\s*versionCode = (\d+)\s*$", t, re.M)
    nome = re.findall(r'^\s*versionName = "([^"]+)"\s*$', t, re.M)
    if len(codigo) != 1 or len(nome) != 1:
        sys.exit("ERRO: versionCode/versionName não encontrados")
    return int(codigo[0]), nome[0]


def atual():
    codigo, nome = versao()
    return {"versionCode": codigo, "versionName": nome, "conteudo": {p: git("rev-parse", f"HEAD:{p}") for p in PARTES}}


def conferir():
    a = atual()
    arq = f"aprovacoes/{a['versionCode']}.json"
    try:
        r = json.loads(git("show", f"HEAD:{arq}"))
    except subprocess.CalledProcessError:
        sys.exit(f"BLOQUEADO: falta {arq}. O avaliador ainda não aprovou esta versão.")
    except ValueError:
        sys.exit(f"BLOQUEADO: {arq} ilegível.")
    if not isinstance(r, dict) or r.get("decisao") != "aprovada":
        sys.exit("BLOQUEADO: o avaliador não aprovou esta versão.")
    for k in ("versionCode", "versionName", "conteudo"):
        if r.get(k) != a[k]:
            sys.exit(f"BLOQUEADO: o conteúdo mudou depois da avaliação ({k}). É preciso avaliar de novo.")
    notas = r.get("notas")
    if not (isinstance(notas, list) and notas and all(isinstance(n, str) and n.strip() for n in notas)):
        sys.exit("BLOQUEADO: faltam as novidades da versão (notas).")
    print(f"Aprovada: versão {a['versionName']} ({a['versionCode']})")


if __name__ == "__main__":
    if sys.argv[1:] == ["hashes"]:
        print(json.dumps(atual(), indent=2, ensure_ascii=False))
    elif sys.argv[1:] == ["conferir"]:
        conferir()
    else:
        sys.exit(__doc__)
