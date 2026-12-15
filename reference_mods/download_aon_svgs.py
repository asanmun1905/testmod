#!/usr/bin/env python3
"""
Descarga LOCAL de los SVG de referencia de los Aones (solo para desarrollo).

- Los SVG son reproducciones comunitarias alojadas en Coppermind y conservan sus
  propios derechos. NO los metas en el repositorio ni en el .jar del mod:
  usa esta carpeta solo como material de consulta y para generar plantillas
  derivadas. Antes de publicar el mod, revisa la politica de Dragonsteel y
  los derechos de Coppermind (enlaces en el dossier).
- Anade la carpeta de salida a tu .gitignore.

Uso:  python download_aon_svgs.py [carpeta_salida]
"""
import sys, time, pathlib, urllib.request, urllib.error

URLS = [
    "https://uploads.coppermind.net/Aon_Aan.svg",
    "https://uploads.coppermind.net/Aon_Aeo.svg",
    "https://uploads.coppermind.net/Aon_Aha.svg",
    "https://uploads.coppermind.net/Aon_Ake.svg",
    "https://uploads.coppermind.net/Aon_Ala.svg",
    "https://uploads.coppermind.net/Aon_Aon.svg",
    "https://uploads.coppermind.net/Aon_Are.svg",
    "https://uploads.coppermind.net/Aon_Ashe.svg",
    "https://uploads.coppermind.net/Aon_Ata.svg",
    "https://uploads.coppermind.net/Aon_Ati.svg",
    "https://uploads.coppermind.net/Aon_Ato.svg",
    "https://uploads.coppermind.net/Aon_Daa.svg",
    "https://uploads.coppermind.net/Aon_Dao.svg",
    "https://uploads.coppermind.net/Aon_Deo.svg",
    "https://uploads.coppermind.net/Aon_Dii.svg",
    "https://uploads.coppermind.net/Aon_Dio.svg",
    "https://uploads.coppermind.net/Aon_Eda.svg",
    "https://uploads.coppermind.net/Aon_Edo.svg",
    "https://uploads.coppermind.net/Aon_Ehe.svg",
    "https://uploads.coppermind.net/Aon_Ela.svg",
    "https://uploads.coppermind.net/Aon_Ena.svg",
    "https://uploads.coppermind.net/Aon_Ene.svg",
    "https://uploads.coppermind.net/Aon_Eno.svg",
    "https://uploads.coppermind.net/Aon_Eon.svg",
    "https://uploads.coppermind.net/Aon_Eshe.svg",
    "https://uploads.coppermind.net/Aon_Eto.svg",
    "https://uploads.coppermind.net/Aon_Iad.svg",
    "https://uploads.coppermind.net/Aon_Ial.svg",
    "https://uploads.coppermind.net/Aon_Ido.svg",
    "https://uploads.coppermind.net/Aon_Ien.svg",
    "https://uploads.coppermind.net/Aon_Ire.svg",
    "https://uploads.coppermind.net/Aon_Kae.svg",
    "https://uploads.coppermind.net/Aon_Kai.svg",
    "https://uploads.coppermind.net/Aon_Kii.svg",
    "https://uploads.coppermind.net/Aon_Mai.svg",
    "https://uploads.coppermind.net/Aon_Mea.svg",
    "https://uploads.coppermind.net/Aon_Nae.svg",
    "https://uploads.coppermind.net/Aon_Omi.svg",
    "https://uploads.coppermind.net/Aon_Opa.svg",
    "https://uploads.coppermind.net/Aon_Rao.svg",
    "https://uploads.coppermind.net/Aon_Reo.svg",
    "https://uploads.coppermind.net/Aon_Rii.svg",
    "https://uploads.coppermind.net/Aon_Sao.svg",
    "https://uploads.coppermind.net/Aon_Sea.svg",
    "https://uploads.coppermind.net/Aon_Seo.svg",
    "https://uploads.coppermind.net/Aon_Shao.svg",
    "https://uploads.coppermind.net/Aon_Sheo.svg",
    "https://uploads.coppermind.net/Aon_Soi.svg",
    "https://uploads.coppermind.net/Aon_Soo.svg",
    "https://uploads.coppermind.net/Aon_Tae.svg",
    "https://uploads.coppermind.net/Aon_Teo.svg",
    "https://uploads.coppermind.net/Aon_Toa.svg",
    "https://uploads.coppermind.net/Aon_tia.svg",
]

out = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else "aon_svg")
out.mkdir(parents=True, exist_ok=True)

ok, fail = 0, []
for url in URLS:
    name = url.rsplit("/", 1)[-1]
    dest = out / name
    if dest.exists() and dest.stat().st_size > 0:
        ok += 1
        continue
    try:
        req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0 (aon-dev-script)"})
        with urllib.request.urlopen(req, timeout=30) as r:
            dest.write_bytes(r.read())
        ok += 1
        print("OK  ", name)
    except (urllib.error.URLError, TimeoutError) as e:
        fail.append((name, str(e)))
        print("FALLO", name, e)
    time.sleep(0.6)  # pausa educada entre peticiones

print(f"\nDescargados/ya presentes: {ok}/{len(URLS)}")
if fail:
    print("Fallos:", ", ".join(n for n, _ in fail))
