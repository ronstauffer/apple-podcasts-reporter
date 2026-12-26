# Working on Apple Podcasts Connect Reporter

- Use JDK 17 and run `./tests/run.sh` from the repository root. Keep tests
  offline. Exercise network commands with the stand-in JAR in a temporary
  directory. Only `./reporter getVersion` needs the bundled JAR for a CLI check.
- Keep credentials and account IDs out of the template, examples and logs.
  Never read a developer's `Reporter.properties` or reports for tests.
- Preserve the JDK's TLS defaults. Keep the Apple service URLs in the
  template and launcher in sync.
- Treat `Reporter.jar` as a vendored binary. For an intentional replacement,
  document its origin, check its version and update the checksum in the tests.
- Keep the public timeline in the README and colophon. History dates are UTC.

## Colophon

This project keeps COLOPHON.md at the root: a short, honest record of which
tools and models built it, where they ran, and who directed and reviewed it.

- Update COLOPHON.md in the same commit or pull request as your work, only when
  the tool, model, model setting, or computer changes, a new phase starts, you
  review another tool's work, or before a release. Most PRs leave it alone.
- Never hold up a commit for it. Match the file's style and timezone, put new
  rows at the top of Builder history, and combine same-day rows per builder.
- Write Unknown instead of guessing. Record exact model, setting, mode, and
  source (shown by the tool, configured, or self-reported). Never cite a commit
  hash that doesn't exist yet.
- Keep secrets, private links, computer names, usernames, and local paths out.
- If you can't edit COLOPHON.md, end your reply with a Colophon note (tool,
  model/setting + source, mode, surface, times + timezone, work done, files).
