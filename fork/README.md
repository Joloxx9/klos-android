# Kłos for Android and Android TV

Upstream: [Silo-Server/silo-android](https://github.com/Silo-Server/silo-android),
merged into `main` through pull requests from the `upstream` branch
(`Joloxx9/klos-sync`).

`fork/apply-brand.sh` rebrands the tree at build time: name Kłos,
applicationId `com.joloxx9.klos`, launcher icons, TV banner, mark, wordmark,
splash videos and every translated "Silo". Never commit the branded tree.
`.github/workflows/klos-android.yml` builds signed sideload APKs on each push.

The release key is in the repository secrets (`SILO_RELEASE_KEYSTORE_*`);
a backup stays with the owner. Push needs a Firebase project
(`SILO_GOOGLE_SERVICES_JSON_B64`) and the Kłos relay.
