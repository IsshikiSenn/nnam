# AGENTS.md

nnam is an Asuka app for exporting audio and tags from NCM files.

Use the [documentation index](docs/README.md) to find architecture and testing
guides. Read the [architecture](docs/architecture.md) before changing module
boundaries or the import and export flow.

1. Before editing `.asuka` files, run `asuka guide` for the installed compiler.
2. For source changes, run `asuka check --json`, `asuka test --json` and
   `asuka test --json converter` from the project root. Asuka runs tests
   by package. Use `asuka explain <code>` to look up a diagnostic.

Keep component bodies declarative. Update state in handlers, functions, tasks
or effects, and give changing view lists a `key`.

Keep AES-128-ECB in C and NCM parsing, audio decryption and tag writing in
Asuka. Keep file I/O and decryption in `NcmConverter`'s worker. Write exports
to a temporary file before renaming them into place.

For changes to NCM parsing, tags or export, use the relevant regression tests
in the [development guide](docs/development.md#回归测试).

When behavior, architecture or verification changes, update the relevant
documentation in the same change.

## Commit messages

Follow [Conventional Commits 1.0.0](https://www.conventionalcommits.org/en/v1.0.0/).

- Write the first line as `<type>[(<scope>)][!]: <description>`. Include a type,
  a colon followed by a space, and a short summary.
- Use `feat` for a new feature and `fix` for a bug fix. For other changes, pick
  a type that fits, such as `docs`, `refactor`, `perf`, `test`, `build`, `ci`,
  or `chore`.
- Leave one blank line before the optional body and one before the optional
  footer section. Write footers as `Token: value` or `Token #value`, using
  hyphens in multiword tokens such as `Reviewed-by`.
- Mark any breaking change with `!` immediately before the colon, a
  `BREAKING CHANGE: <description>` footer, or both. If the footer is omitted,
  describe the breaking change in the first line.

### Allowed scopes

Use one scope for the primary area of the change, including its tests and
documentation. Omit the scope for repository-wide changes or changes with no
single primary area.

| Scope | Area |
| --- | --- |
| `workspace` | App UI and interaction flow, including file selection, drag and drop, dialogs, and batch progress and results views. |
| `converter` | NCM parsing, decryption, audio validation, tag writing, streaming file I/O, and shared export publication. |
| `batch` | Batch scheduling, concurrency, progress events, and result aggregation in the converter package. |
| `asuka` | Asuka toolchain requirements, project configuration, and build or packaging setup. |

Examples

```text
fix(workspace): preserve the selected track after canceling export
fix(converter): preserve audio frames on export
feat(batch)!: return absolute paths in batch results
docs(asuka): document the release build command
docs: document the commit message format
```
