# AGENTS.md

nnam is an Asuka app for exporting audio and tags from NCM files.

- Start with the [docs index](docs/README.md). Read the [architecture](docs/architecture.md)
  before changing module boundaries or the import and export flow.
- Keep design specs, plans and temporary research in the ignored `.scratch/`
  directory. Update the relevant project docs alongside behavior, architecture
  or verification changes. Record lasting decisions in `docs/adr/`.
- Before editing `.asuka` files, run `asuka guide` for the installed compiler.
  Use `asuka explain <code>` for diagnostics.
- For source changes, run `./scripts/check` at the root. It checks all targets
  and tests the app, converter and tools. For NCM parsing, tags or exports,
  also follow the [regression guide](docs/development.md#回归测试).
- For Android work, use [the Android commands](docs/development.md#android-音乐库)
  for API 29 builds, disposable APK verification and device testing.
- For commits, follow the [message format and scopes](docs/commits.md).

Keep component bodies declarative. Update state in handlers, functions, tasks
or effects, and give changing view lists a `key`.

Keep AES-128-ECB in C and NCM parsing, audio decryption and tag writing in
Asuka. Keep file I/O and decryption in `NcmConverter`'s worker. Write exports
to a temporary file before renaming them into place.
