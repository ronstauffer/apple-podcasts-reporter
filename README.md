# Apple Podcasts Connect Reporter (macOS Setup)

<a href="https://colophon.md/timeline?repo=ronstauffer/apple-podcasts-reporter"><picture><source media="(prefers-color-scheme: dark)" srcset="https://colophon.md/svg/ronstauffer/apple-podcasts-reporter?theme=dark"><source media="(prefers-color-scheme: light)" srcset="https://colophon.md/svg/ronstauffer/apple-podcasts-reporter"><img alt="Timeline of how Apple Podcasts Connect Reporter was made" src="https://colophon.md/svg/ronstauffer/apple-podcasts-reporter"></picture></a>

Use Apple's Reporter 2.2 on macOS to download Apple Podcasts subscription,
listening and financial reports. This repository includes a previously patched
`Reporter.jar` and a launcher that checks your local setup. For general
audience analytics, use [Apple Podcasts Connect](https://podcastsconnect.apple.com/).
See Apple's [report eligibility and roles](https://podcasters.apple.com/support/5387-subscription-reports-fields-definitions)
and [Podcasts Reporter guide](https://help.apple.com/itc/podcastsreporterguide/en.lproj/static.html).

## Set up on macOS

Run these commands in the checkout. The launcher also works when invoked by
path from another directory.

1. **Install a JDK 17** if needed. The patched class in this JAR requires at
   least Java 17. The launcher targets JDK 17 and uses its source-file runner.

   ```sh
   brew install --cask temurin@17
   ./reporter getVersion
   ```

   The second command works offline and should print `2.2`. The launcher
   checks `JAVA_HOME` first, then macOS's `java_home` registry, then `PATH`.
   If your default points to another version, select 17 for this shell.

   ```sh
   export JAVA_HOME="$(/usr/libexec/java_home -F -v 17)"
   ```

2. **Create your private configuration.**

   ```sh
   ./reporter --init
   ```

   This copies [the template](Reporter.properties.template) to
   `Reporter.properties` with owner-only permissions. It refuses to overwrite
   an existing file. If you're upgrading, keep your file and run
   `chmod 600 Reporter.properties`. Keep the five keys and both Apple URLs.
   The launcher accepts `Mode=Normal` or `Mode=Robot.XML`.

3. **Get an access token** in an interactive terminal. Skip generation if
   you already have a token. Generating another immediately invalidates the
   previous one for that Apple Account, including for other scripts.

   ```sh
   ./reporter Sales.generateToken
   ```

   Follow the prompts. For an account with two-factor authentication, use
   an [app-specific password](https://support.apple.com/en-us/102654) at the
   password prompt. Paste the returned token after `AccessToken=` in your
   local file. Tokens expire after 180 days. `./reporter Sales.viewToken`
   displays the token and expiration date.

   **Keep credentials private.** Never put them in commands, screenshots,
   logs, CI or the template. Token commands display secrets. Git ignores the
   local file and downloads, but that does not protect files you share.

4. **Find your account and vendor numbers.**

   ```sh
   ./reporter Sales.getAccounts
   ./reporter Sales.getVendors
   ```

   If you have several accounts, enter the numeric ID after `Account=`
   before running `Sales.getVendors`. Use the vendor number for downloads.

## Download a daily sales summary

Replace `80012345` with your vendor number and `20260301` with an available
date in `YYYYMMDD` format. Keep the commas. If several versions exist, append
the version returned by the first command as the last comma-separated field.

```sh
./reporter Sales.getReportVersion apSubscriptionsSales, Summary
./reporter Sales.getReport 80012345, apSubscriptionsSales, Summary, Daily, 20260301
```

The launcher supplies `p=Reporter.properties` and forwards the command and
its arguments. Each `Sales.getReport` or `Finance.getReport` runs in a fresh
directory under `reports/` so repeated filenames don't overwrite earlier
downloads. The launcher temporarily links the configuration there because
Reporter expects it in its working directory. Check the exit status before
using any files. A failed download can leave a partial file.

## Troubleshooting and trust

- **No report file or an empty file.** Check the vendor, date, report version
  and account permissions. The patched file writer uses `reporter_output.dat`
  for a blank filename. A completely absent header can send the response down
  Reporter's text path instead. If Reporter exits successfully without a
  nonempty file, the launcher suppresses that response and exits with an error.
- **TLS errors.** Use an updated JDK 17 and check your proxy and certificate
  trust settings. Remove the old `-Djava.security.properties=custom.security`
  flag from existing scripts. It replaced the entire disabled-algorithms
  list, dropping newer protections. The launcher uses the
  [JDK's default security policy](https://docs.oracle.com/en/java/javase/17/security/security-properties-file.html).
- **Binary provenance.** This repository does not include the source for
  the JAR patch. The offline checksum detects changes to the bundled file,
  but cannot establish its origin. Reporter uses server-supplied filenames
  and can print filenames and local paths to standard error. Use a trusted
  checkout, keep logs private and run without elevated privileges. The
  download directory separates runs but cannot contain arbitrary paths.

## Offline checks

Run `./tests/run.sh` with JDK 17 and Git. It checks the bundled JAR, configuration
and launcher in a temporary checkout. Network commands use a stand-in JAR.
No Apple account or local `Reporter.properties` is needed. GitHub Actions
runs the same checks on pull requests and pushes to `main`.

See [COLOPHON.md](COLOPHON.md) for project history.
