# Shared by verify-android and android-qa. The caller owns the temporary directory.
android_sdk() {
  asuka doctor -t android --json | asuka run scripts/tools -- android-sdk > "$tmp/paths"
  {
    IFS= read -r sdk
    IFS= read -r java
    IFS= read -r tools
  } < "$tmp/paths"
  export JAVA_HOME="$java" PATH="$java/bin:$PATH"
  for tool in "$java/bin/keytool" "$tools/aapt2" "$tools/apksigner"; do
    if [[ ! -x "$tool" ]]; then echo "缺少可执行工具  $tool" >&2; exit 1; fi
  done
  printf 'Android SDK / NDK  %s\nJava  %s\nBuild-Tools  %s\n' "$sdk" "$java" "${tools##*/}"
}

copy_android_project() {
  project="$tmp/app"
  mkdir -p "$project/scripts"
  cp ./*.asuka asuka.toml "$project/"
  cp -p scripts/android "$project/scripts/"
  cp -R assets "$project/"
  find converter folders -type f \( -name '*.asuka' -o -name '*.toml' -o -name '*.c' -o -name '*.h' -o -name '*.kt' -o -name '*.kts' \) -print0 |
    while IFS= read -r -d '' source; do
      mkdir -p "$project/${source%/*}"
      cp "$source" "$project/$source"
    done
}

build_android_apk() {
  # Limit the one-time password and signing overrides to the build.
  (
    cd "$project"
    ASUKA_KEYSTORE_PASSWORD=$(od -An -N24 -tx1 /dev/urandom | tr -d '[:space:]')
    export ASUKA_KEYSTORE_PASSWORD ASUKA_KEY_PASSWORD="$ASUKA_KEYSTORE_PASSWORD"
    export ASUKA_KEYSTORE="$tmp/verify.p12" ASUKA_KEY_ALIAS=verify
    keytool -genkeypair -alias "$ASUKA_KEY_ALIAS" -keystore "$ASUKA_KEYSTORE" -storetype PKCS12 \
      -storepass:env ASUKA_KEYSTORE_PASSWORD -keyalg RSA -keysize 2048 -validity 1 \
      -dname 'CN=nnam local verification'
    ./scripts/android build --apk --quiet "$@"
  )

  apk="$project/dist/nnam.apk"
  "$tools/apksigner" verify "$apk"
  "$tools/aapt2" dump badging "$apk" | asuka run scripts/tools -- manifest
}
