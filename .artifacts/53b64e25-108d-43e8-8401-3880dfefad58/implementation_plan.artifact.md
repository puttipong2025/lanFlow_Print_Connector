# Plan to Fix Gradle TLS Certificate Trust Issues

The user is experiencing a `PKIX path building failed` error when Gradle attempts to download `kotlin-build-tools-impl:2.0.21` and `aapt2`. This typically indicates that the Java Runtime Environment (JRE/JDK) used by Gradle does not trust the certificate of the repository (or a proxy intercepting the traffic).

## User Review Required

> [!IMPORTANT]
> This issue is likely caused by a corporate proxy or firewall that performs SSL inspection. To fix this permanently, the proxy's CA certificate usually needs to be imported into the Java truststore.

## Proposed Changes

### 1. Configure Local AAPT2
The user mentioned they have a local `aapt2`. We will configure Gradle to use it to bypass one of the download failures.
*   **Action**: Add `android.aapt2FromMavenOverride=<PATH_TO_AAPT2>` to `gradle.properties`.
*   **Requirement**: Need the absolute path to the local `aapt2` executable.

### 2. Address TLS Trust for Kotlin Build Tools
Since `kotlin-build-tools-impl` is a transitive dependency of the Kotlin plugin, it must be downloaded.
*   **Option A (Recommended)**: Import the required certificate into the Android Studio JBR truststore. I can provide the command for this if the user can identify the certificate.
*   **Option B (Workaround)**: Try to use the Windows native truststore if the certificate is already trusted by Windows.
    *   Add `systemProp.javax.net.ssl.trustStoreType=Windows-ROOT` (or `WINDOWS-ROOT`) to `gradle.properties`.
*   **Option C (Emergency)**: Use an insecure repository (HTTP) with `allowInsecureProtocol = true`. (Already attempted but failed for plugin resolution).

### 3. Verification Plan
*   Run `./gradlew assembleDebug` or `gradle_sync`.
*   Run unit tests once the build succeeds.

## Open Questions
1.  **Where is your local `aapt2` located?** (e.g., `C:\path\to\aapt2.exe`)
2.  **Are you behind a corporate proxy?** If so, does it require specific proxy settings in `gradle.properties`?
3.  **Does your organization provide a `.crt` file for the proxy?**
