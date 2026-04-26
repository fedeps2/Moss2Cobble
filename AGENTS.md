## Moss2Cobble

Moss2Cobble es un *proximo* mod para minecraft 1.21.1 neoforge, es un mod muy sencillo.
Permite que bonemeal usada en mossblocks, permita expandirse a mas bloques de los que normalmente deja, Ejemplos:

Andesite
Cave Vines
Coarse Dirt
Deepslate
Diorite
Dirt
Granite
Grass Block
Mud‌[Java Edition only]
Mycelium
Podzol
Polished Andesite‌[Bedrock Edition only]
Polished Diorite‌[Bedrock Edition only]
Polished Granite‌[Bedrock Edition only]
Rooted Dirt
Stone
Tuff

Mediante un archivo de configuración y por defecto, permitiendo que la cobblestone sea convertida mediante esta transicion.

## Formato y reglas:
* Ante falta de información o documentación, preguntar al usuario para ayuda o aclaraciones.
* El codigo debe tener anotaciones escritas en ingles para facilitar entendimiento del codigo.
* El idioma del mod debe ser en ingles.
* Seguir la integracion del h5i.


## h5i Integration

This repository uses **h5i** (a Git sidecar for AI-era version control).

Codex should use `h5i context` as shared cross-session memory and `h5i commit` to record AI provenance on code commits.

### Required workflow

At the start of a non-trivial task:
```bash
h5i codex prelude
# If no workspace exists yet, initialize it once:
h5i context init --goal "<one-line task summary>"
```

While working:
```bash
h5i context relevant <file>   # before editing a file when relevant
h5i codex sync                # after a burst of reads/edits to backfill OBSERVE/ACT traces
h5i context trace --kind THINK "<chosen approach> over <rejected alternative> because <reason>"
h5i context trace --kind NOTE "TODO: … / LIMITATION: … / RISK: …"
```

After pinning down a non-obvious fact a future session would otherwise re-derive
(where a helper lives, which module owns a concern, a subtle invariant), record
a content-addressed claim pointing at the files that back it:
```bash
h5i claims add "<fact>" --path <file1> --path <file2>
h5i claims list         # live / stale badges; stale = evidence blobs changed
h5i claims prune        # drop stale claims
```
Live claims are injected into `h5i codex prelude` / `h5i context prompt`, so the
next session treats them as pre-verified. Trust them; don't re-read the files.

After a logical milestone:
```bash
h5i codex finish --summary "<milestone summary>"
```

For code commits:
```bash
git add <exact paths>
h5i commit -m "…" --agent codex --prompt "…"
```

