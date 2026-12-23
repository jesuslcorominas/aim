#!/usr/bin/env bash
# Table test for ci-gate.sh. Runs in the CI Gate job before the real decision, and locally:
#   bash .github/scripts/ci-gate-test.sh
#
# Each case: expected exit code, a description and the environment for ci-gate.sh. The
# environment starts from an all-green PR; a case overrides keys.

set -u

GATE="$(dirname "$0")/ci-gate.sh"
passed=0
failed=0

check() {
  local expected="$1" description="$2"
  shift 2
  local actual output
  output=$(env -i PATH="$PATH" \
    SCOPE_RESULT=success \
    LINT_RESULT=success TESTS_RESULT=success BUILD_APPS_RESULT=success \
    "$@" bash "$GATE" 2>&1)
  actual=$?
  if [[ "$actual" == "$expected" ]]; then
    passed=$((passed + 1))
  else
    failed=$((failed + 1))
    echo "FAIL: $description (expected exit $expected, got $actual)"
    echo "$output" | sed 's/^/    /'
  fi
}

# Passing gates.
check 0 "everything green"
# The full build on macOS is no longer part of the gate: stale inputs are ignored.
check 0 "full build result is ignored" NEEDS_FULL_BUILD=true MACOS_RESULT=failure

# scope.
for result in failure cancelled skipped; do
  check 1 "scope $result" SCOPE_RESULT=$result
done
check 1 "scope with no result" SCOPE_RESULT=

# Jobs that must always succeed.
for job in LINT_RESULT TESTS_RESULT BUILD_APPS_RESULT; do
  for result in failure cancelled skipped ""; do
    check 1 "$job=${result:-empty}" "$job=$result"
  done
done

# iOS is not part of the gate: whatever it did, a PR with the required jobs green passes.
for result in success failure cancelled skipped ""; do
  check 0 "iOS ${result:-empty} is ignored" IOS_RESULT=$result NEEDS_IOS_BUILD=true
done
check 1 "iOS green does not save a red lint" IOS_RESULT=success LINT_RESULT=failure

echo "ci-gate-test: $passed passed, $failed failed"
[[ "$failed" -eq 0 ]]
