# Commit messages

The [commit-msg hook](../.githooks/commit-msg) checks the title, optional scope,
and blank line before the body. Git-generated merge titles are accepted during
a merge. During review, check that the type and scope fit the change and
that breaking changes are documented. See the [setup guide](development.md#自动检查与-git-hooks).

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

## Allowed scopes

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
