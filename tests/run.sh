#!/bin/sh
set -eu
unset CDPATH
cd "$(dirname "$0")/.."
root=$PWD

fail() { echo "FAIL: $*" >&2; exit 1; }

expect_failure() {
    code=$1
    message=$2
    shift 2
    status=0
    "$@" </dev/null >"$tmp/out" 2>&1 || status=$?
    [ "$status" -eq "$code" ] || fail "expected status $code, got $status for $*"
    if [ -n "$message" ] && ! grep -Fq -- "$message" "$tmp/out"; then
        fail "missing diagnostic '$message' for $*"
    fi
    if grep -Eq 'test-only-value|private response body' "$tmp/out"; then
        fail "private data printed by $*"
    fi
}

sh -n reporter
if [ -n "$(git ls-files -- '*.properties' 'reports/*' 'reporter_output.dat')" ]; then
    fail "local credentials or downloads are tracked"
fi
if [ -z "${JAVA_HOME:-}" ] && [ -x /usr/libexec/java_home ]; then
    JAVA_HOME=$(/usr/libexec/java_home -F -v 17)
    export JAVA_HOME
fi
if [ -n "${JAVA_HOME:-}" ]; then PATH="$JAVA_HOME/bin:$PATH"; fi

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
project="$tmp/checkout with spaces"
mkdir "$project"
cp reporter ReporterLauncher.java Reporter.properties.template Reporter.jar .gitignore "$project/"
cd "$project"
git init -q
for file in Reporter.properties Reporter.properties.bak .Reporter.properties.swp reporter_output.dat reports/run/data; do
    git check-ignore -q "$file" || fail "$file should be ignored"
done
if git check-ignore -q Reporter.properties.template; then fail "template ignored"; fi
[ "$(grep -i '^[[:space:]]*AccessToken' Reporter.properties.template)" = 'AccessToken=' ] || fail "template token must be empty"
[ "$(grep -i '^[[:space:]]*Account' Reporter.properties.template)" = 'Account=' ] || fail "template account must be empty"

echo "Checking bundled Reporter and offline download behavior"
echo 'fa9db77623e2dc3b39d6bf0604203a3e5aa2b111c853470fef8f1b52eb830d97  Reporter.jar' | shasum -a 256 -c -
[ "jar version = $(./reporter getVersion)" = "$(cat "$root/version.txt")" ] || fail "JAR version mismatch"
java -cp Reporter.jar "$root/tests/DownloadTest.java" 2>"$tmp/writer.log" || {
    cat "$tmp/writer.log" >&2
    fail "bundled file writer"
}
javac --release 17 -Xlint:all -Werror -d "$tmp" ReporterLauncher.java "$root/tests/FakeReporter.java"
jar --create --file Reporter.jar --main-class FakeReporter -C "$tmp" FakeReporter.class

echo "Checking setup and private configuration"
cd "$tmp"
run="$project/reporter"
config="$project/Reporter.properties"
expect_failure 2 "Usage" "$run"
expect_failure 1 "JDK 17" env JAVA_HOME="$tmp/missing" "$run" getVersion
expect_failure 1 "Expected Sales.command" "$run" p=wrong.properties Sales.getAccounts
expect_failure 1 "--init" "$run" Sales.getAccounts
"$run" --init
cmp "$config" "$project/Reporter.properties.template"
[ -z "$(find "$config" ! -perm 600)" ] || fail "expected 0600 configuration"
expect_failure 1 AccessToken "$run" Sales.getAccounts
expect_failure 1 "interactive terminal" "$run" Sales.generateToken
sed 's/^AccessToken=$/AccessToken=test-only-value/' "$project/Reporter.properties.template" > "$config"
expect_failure 1 "already exists" "$run" --init
grep -q test-only-value "$config" || fail "configuration overwritten"
chmod 644 "$config"
expect_failure 1 "chmod 600" "$run" Sales.getAccounts
chmod 600 "$config"
cp "$config" "$tmp/valid"
for bad in 'SalesUrl=http://example.invalid' 'financeUrl=https://example.invalid' 'X=extra'; do
    cp "$tmp/valid" "$config"
    echo "$bad" >> "$config"
    expect_failure 1 "Apple service URLs" "$run" Sales.getAccounts
done
cp "$tmp/valid" "$config"
printf '%s\n' 'Account=\uXXXX' >> "$config"
expect_failure 1 "Malformed" "$run" Sales.getAccounts
cp "$tmp/valid" "$config"
echo "Account=invalid" >> "$config"
expect_failure 1 "numeric account" "$run" Sales.getAccounts
cp "$tmp/valid" "$config"
echo "Mode=invalid" >> "$config"
expect_failure 1 "Mode must be" "$run" Sales.getAccounts
cp "$tmp/valid" "$config"
printf '%s\n' 'Account=123' 'Mode=Robot.XML' >> "$config"

echo "Checking argument forwarding, downloads and exit codes"
actual=$("$run" Finance.getReportVersion 'two words,' '*')
[ "$actual" = "$(printf '%s\n' Finance.getReportVersion 'two words,' '*')" ] || fail "arguments changed"
"$run" Sales.getReport success
"$run" Sales.getReport success
[ "$(find "$project/reports" -name sample.gz -size +0c | wc -l)" -eq 2 ] || fail "download overwritten"
expect_failure 1 "no report file" "$run" Sales.getReport missing
expect_failure 1 "no report file" "$run" Sales.getReport empty
expect_failure 47 "service unavailable" "$run" Sales.getReport error
[ -z "$(find "$project/reports" -name '.response-*')" ] || fail "response left on disk"
[ -z "$(find "$project/reports" -type l)" ] || fail "configuration link left in downloads"
mv "$project/Reporter.jar" "$tmp/standin.jar"
expect_failure 1 "Reporter.jar" "$run" getVersion
echo "All offline checks passed"
