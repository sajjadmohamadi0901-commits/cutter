# MDFCut persistent Android release signing

The release key was generated as a long-lived PKCS#12 keystore for the application ID `com.mdfcut.app`.

## Add the repository secrets

In GitHub, open **Settings → Secrets and variables → Actions → New repository secret** and add:

| Secret name | Secret value |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | The complete one-line contents of `ANDROID_KEYSTORE_BASE64.txt` from the private signing backup |
| `ANDROID_KEYSTORE_PASSWORD` | The password in `credentials.txt` from the private signing backup |

The key alias is fixed in the build workflow as `mdfcut-release`. The keystore and key passwords are identical.

## Build a signed APK

After saving both secrets, open **Actions → Android build and tests → Run workflow**. The workflow will run the unit tests, build the debug APK, decode the keystore into the temporary GitHub runner directory, build the Release APK, verify the APK signature with `apksigner`, and upload `MDFCut-release-apk`.

Pushing a version tag matching `v*` (for example, `v0.6.0`) also triggers the signed release build.

## Local signed build

Set these environment variables before running `gradle assembleRelease`:

- `ANDROID_KEYSTORE_FILE`: filesystem path to the private `.p12` file
- `ANDROID_KEYSTORE_PASSWORD`: keystore password
- `ANDROID_KEY_ALIAS`: `mdfcut-release`
- `ANDROID_KEY_PASSWORD`: same value as the keystore password

## Critical key backup notes

- Keep at least two encrypted/offline backups of `mdfcut-release.p12` and its password.
- Never commit the keystore, its password, or its Base64 encoding to Git.
- Anyone who obtains both the keystore and password can sign app packages as MDFCut.
- Do not generate a replacement key for routine updates. Updating the app under the same application ID requires signing with the same key; losing it can prevent ordinary in-place updates.
- The signing certificate is self-signed and used for APK identity, not as a public identity or a Play App Signing upload credential.
