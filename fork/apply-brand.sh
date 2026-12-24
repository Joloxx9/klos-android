#!/usr/bin/env bash
# Rebrand the checkout as Kłos (fork/brand.env) before a build. It edits the
# working tree only; never commit the result. Every edit checks that it
# matched, so an upstream change it no longer fits fails the build loudly.
#
# Identifiers the server sees stay Silo's (API, X-Silo-* headers, settings
# keys), so the Kłos apps work with Silo and Kłos servers alike.
#
#   fork/apply-brand.sh            # from the repository root
set -euo pipefail
cd "$(dirname "$0")/.."
# shellcheck disable=SC1091
. fork/brand.env
export APP_NAME APP_ID ICON_BACKGROUND

if [ -f fork/.applied ]; then
  echo "brand already applied"
  exit 0
fi

edit() {
  local file=$1 code=$2
  perl -0pi -e "BEGIN { \$n = 0 } \$n += ($code); END { exit(\$n ? 0 : 3) }" "$file" \
    || { echo "apply-brand: '$code' matched nothing in $file" >&2; exit 1; }
}

for app in androidApp androidTvApp; do
  edit "$app/build.gradle.kts" 's/applicationId = "org\.siloserver\.silo"/applicationId = "$ENV{APP_ID}"/'
  edit "$app/src/androidMain/res/values/colors.xml" 's{(<color name="silo_icon_background">)[^<]*(</color>)}{$1$ENV{ICON_BACKGROUND}$2}'
done

# Every translated string, the launcher label (app_name) included: the bare
# word Silo inside string values.
mapfile -t catalogs < <(find . -path '*/build' -prune -o -path '*/src/*/res/values*/*.xml' -print | xargs grep -l '\bSilo\b')
[ "${#catalogs[@]}" -gt 0 ] || { echo "apply-brand: no string resources found" >&2; exit 1; }
perl -pi -e 's{(<string\b[^>]*>|<item\b[^>]*>)([^<]*)}{my ($t, $v) = ($1, $2); $v =~ s/(?<![-\w])Silo(?![-\w])/$ENV{APP_NAME}/g; "$t$v"}ge' "${catalogs[@]}"
grep -q "<string name=\"app_name\">$APP_NAME</string>" android-shared/src/androidMain/res/values/strings_catalog.xml \
  || { echo "apply-brand: app_name was not renamed" >&2; exit 1; }

# The TV app's vector mark and wordmark become bitmaps of the same name.
rm -f androidTvApp/src/androidMain/res/drawable/silo_mark.xml \
      androidTvApp/src/androidMain/res/drawable/silo_wordmark.xml

# Icons, banner, logos and the splash videos.
cp -R fork/overlay/. .

touch fork/.applied
echo "applied brand $APP_NAME ($APP_ID)"
