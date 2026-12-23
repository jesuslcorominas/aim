#!/usr/bin/env bash
# Decides the CI Gate of pr-checks.yml from the results of the jobs it needs.
#
# Inputs (environment, filled from the `needs` context):
#   SCOPE_RESULT, LINT_RESULT, TESTS_RESULT, BUILD_APPS_RESULT
#
# Rules:
#   - scope, lint, test-and-coverage and build-apps must succeed. Anything else fails,
#     `cancelled` and `skipped` included: none of them is ever skipped on purpose.
#
# ios-build is not part of the gate: it needs a macOS runner, and when none is free it ends
# cancelled and blocked PRs that were otherwise green. It still runs and shows its result on
# the PR. The full `./gradlew build` on macOS runs after the merge, in develop-build.yml.
# Inputs for either (IOS_RESULT, NEEDS_IOS_BUILD, MACOS_RESULT...) are ignored.
#
# Exit 0 when the gate passes, 1 when it fails. Prints one line per job.

set -u

failed=0

fail() {
  echo "❌ $1"
  failed=1
}

require_success() {
  local name="$1" result="$2"
  if [[ "$result" == "success" ]]; then
    echo "✅ $name: success"
  else
    fail "$name: ${result:-missing} (must be success)"
  fi
}

require_success "Detect change scope" "${SCOPE_RESULT:-}"
require_success "Lint (ktlint)" "${LINT_RESULT:-}"
require_success "Tests & Coverage" "${TESTS_RESULT:-}"
require_success "Build apps (Linux)" "${BUILD_APPS_RESULT:-}"

if [[ "$failed" -ne 0 ]]; then
  echo "CI Gate failed"
  exit 1
fi
echo "CI Gate passed"
