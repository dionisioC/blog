#!/usr/bin/env bash
# Scan images with Trivy and Grype, both run from digest-pinned images, and print the number of
# findings per severity. Needs only Docker. Usage: ./scan.sh minimal-jre:distroless [image...]
#
# The first run downloads the vulnerability databases into $CACHE (several GB, mostly Trivy's
# Java index and Grype's database). Later runs reuse them and refresh them when they are stale.
set -euo pipefail

TRIVY=aquasec/trivy:0.77.0@sha256:6c905f47039ccead7e05e9c452b9a880e02d5a410d7eb6b70fa71fd9f7f54a36
GRYPE=anchore/grype:v0.124.0@sha256:4a04a5aa499cf7b31034a7a64adc098d642ab35b76535db878503dfacf8e9a77
CACHE=${CACHE:-${XDG_CACHE_HOME:-$HOME/.cache}/image-scanners}
WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
mkdir -p "$CACHE/tmp"

# One line per finding, "SEVERITY package@version"; sort and uniq do the counting.
printf '%s\n' \
  '{{- range .Matches }}{{ .Vulnerability.Severity }} {{ .Artifact.Name }}@{{ .Artifact.Version }}{{ "\n" }}{{- end }}' \
  > "$WORK/grype.tmpl"
TRIVY_TMPL='{{- range . }}{{- range .Vulnerabilities }}{{ .Severity }} {{ .PkgName }}@{{ .InstalledVersion }}{{ "\n" }}{{- end }}{{- end }}'

run() {
  docker run --rm -u "$(id -u):$(id -g)" -v "$CACHE:/cache" -v "$WORK:/work" \
    -e TMPDIR=/cache/tmp -e TRIVY_CACHE_DIR=/cache/trivy -e GRYPE_DB_CACHE_DIR=/cache/grype "$@"
}
# Findings per severity, then the three packages that carry the most of them.
summarize() {
  awk 'NF' "$1" | cut -d' ' -f1 | sort | uniq -c | sort -rn |
    awk '{ line = line (NR > 1 ? "  " : "") $1 " " $2 } END { print (NR ? line : "no findings") }'
  awk 'NF' "$1" | cut -d' ' -f2 | sort | uniq -c | sort -rn |
    awk 'NR <= 3 { printf "          %4s on %s\n", $1, $2 }'
}

for image in "$@"; do
  # `docker save` with a bare repository name saves every tag in it: name one image.
  [[ $image == *@* || ${image##*/} == *:* ]] || image="$image:latest"
  # Scan a saved copy: the scanners get no access to the Docker socket and pull nothing.
  docker save -o "$WORK/image.tar" "$image"
  echo "== $image"
  run "$TRIVY" image --quiet --scanners vuln --format template --template "$TRIVY_TMPL" \
    --input /work/image.tar > "$WORK/trivy.txt"
  run "$GRYPE" docker-archive:/work/image.tar -q -o template -t /work/grype.tmpl > "$WORK/grype.txt"
  printf '   trivy: '; summarize "$WORK/trivy.txt"
  printf '   grype: '; summarize "$WORK/grype.txt"
  rm -f "$WORK/image.tar"
done
