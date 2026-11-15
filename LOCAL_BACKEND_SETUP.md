# Mahila backend connectivity

## Local development

The Android emulator continues to use `http://10.0.2.2:8080/`. A physical phone's debug build uses `http://127.0.0.1:8080/` and reaches the laptop through ADB reverse forwarding. No laptop Wi-Fi address is embedded in the APK.

USB development requires Android platform-tools, USB debugging enabled on the phone, and an authorized ADB connection. With the phone connected and the backend running, use PowerShell from this project directory:

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb devices -l
& $adb reverse tcp:8080 tcp:8080
& $adb reverse --list
Test-NetConnection 127.0.0.1 -Port 8080
```

The device should appear as `device` (not `unauthorized`), and the reverse list should include `tcp:8080 tcp:8080`. ADB reverse must be run again after disconnecting/rebooting the phone. Emulator builds need no reverse command.

Start the backend from PowerShell after setting the existing MySQL details in the current shell. These prompts do not echo credential input:

```powershell
$env:MAHILA_DB_URL = Read-Host 'MySQL JDBC URL'
$env:MAHILA_DB_USERNAME = Read-Host 'MySQL username'
$secureDbPassword = Read-Host 'MySQL password' -AsSecureString
$env:MAHILA_DB_PASSWORD = [System.Net.NetworkCredential]::new('', $secureDbPassword).Password
$secureJwtSecret = Read-Host 'JWT secret (at least 32 random bytes)' -AsSecureString
$env:MAHILA_JWT_SECRET = [System.Net.NetworkCredential]::new('', $secureJwtSecret).Password
$secureGeminiKey = Read-Host 'Gemini API key from Google AI Studio' -AsSecureString
$env:GEMINI_API_KEY = [System.Net.NetworkCredential]::new('', $secureGeminiKey).Password
$env:MAHILA_GEMINI_MODEL = 'gemini-3.5-flash-lite'
Set-Location .\backend
mvn spring-boot:run
```

The local profile retains the project's existing MySQL defaults for URL and username, but requires `MAHILA_DB_PASSWORD`. It also requires `MAHILA_JWT_SECRET` to contain at least 32 random bytes; keep the same secret across backend restarts or existing sessions' tokens will stop validating. The backend validates the key on startup. `GEMINI_API_KEY` is read only by the backend and is not needed for the rest of the app to start; without it, chat returns a clear configuration error. The default model is `gemini-3.5-flash-lite`. The backend binds to `0.0.0.0:8080`. Keep Windows Firewall enabled; for USB reverse testing, laptop-side inbound firewall access is not needed because ADB forwards the phone loopback to the laptop. For laptop-to-phone Wi-Fi access, the phone and laptop must share a network that permits client-to-client traffic, and an appropriately scoped inbound TCP 8080 firewall rule may be needed.

Without ADB reverse or a discovery protocol, a phone cannot automatically determine the laptop's changing Wi-Fi address. College Wi-Fi may also block peer traffic and multicast discovery. This project's stable development path is USB reverse forwarding. Wireless-only laptop-hosted testing needs a reachable laptop address supplied to a development build; there is deliberately no in-app URL control and no address baked into the standard debug APK.

For a wireless-only development session, set a temporary Gradle/environment override to the laptop's current reachable address and rebuild. For example, after confirming the selected adapter is the one shared with the phone:

```powershell
$adapter = Get-NetRoute -DestinationPrefix '0.0.0.0/0' | Sort-Object RouteMetric | Select-Object -First 1 -ExpandProperty InterfaceAlias
$hostIp = Get-NetIPAddress -AddressFamily IPv4 -InterfaceAlias $adapter -AddressState Preferred | Where-Object { $_.IPAddress -notlike '169.254.*' } | Select-Object -First 1 -ExpandProperty IPAddress
$env:MAHILA_DEV_API_BASE_URL = "http://${hostIp}:8080/"
.\gradlew.bat :app:assembleDebug
```

This is an explicit per-build development override, not automatic phone discovery. It needs a shared reachable network and may require the narrowly scoped firewall rule for TCP 8080. Clear the environment override before USB reverse testing to restore the loopback default: `Remove-Item Env:MAHILA_DEV_API_BASE_URL -ErrorAction SilentlyContinue`.

## Release builds and public use

Release APKs use an HTTPS backend URL supplied at build time, and reject cleartext HTTP. Deploy the backend and initialize a private, managed MySQL instance before building a release:

```powershell
$env:MAHILA_API_BASE_URL = 'https://your-deployed-api.example/'
.\gradlew.bat :app:assembleRelease
```

Replace the example with the real HTTPS URL from the hosting provider. This is a build input, not an in-app setting. Release builds fail if it is absent or not HTTPS.

`backend/Dockerfile` packages the backend as a container. Configure the hosting service to run it with `SPRING_PROFILES_ACTIVE=prod`, `PORT`, and secret-store values for `MAHILA_DB_URL`, `MAHILA_DB_USERNAME`, `MAHILA_DB_PASSWORD`, and `MAHILA_JWT_SECRET`; optionally supply `GEMINI_API_KEY` and `MAHILA_GEMINI_MODEL`. The database must not be exposed publicly; allow connections only from the backend service and initialize the schema in advance. The production profile validates the schema and refuses missing database/JWT secrets. No hosting provider has been connected and no public deployment or external connectivity test has been performed.

Native Android clients do not require browser CORS configuration. API authentication and server-side authorization remain necessary; CORS is not an API security measure.
