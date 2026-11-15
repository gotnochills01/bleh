# Mahila Medical Assistance

## OpenStreetMap map

The Google Maps Android SDK and its key/billing requirement are removed. The map uses osmdroid 6.1.20 and the standard HTTPS raster tile URL `https://tile.openstreetmap.org/{z}/{x}/{y}.png`. The app sets a stable, app-specific User-Agent, uses osmdroid's on-device tile cache, requests the visible viewport only (no prefetch/offline download), and shows visible, clickable `© OpenStreetMap contributors` attribution on the map.

The OpenStreetMap Foundation's tile server is community-funded and best-effort, with no availability guarantee. Do not bulk-download, prefetch, or generate unlimited/high-volume traffic. A public rollout should arrange a properly operated OSM-derived tile service or self-hosted tiles, while preserving attribution and license requirements. See the [official tile usage policy](https://operations.osmfoundation.org/policies/tiles/).

The selected osmdroid release is 6.1.20. Its upstream repository is archived, so future maintenance/security updates may require adopting a maintained fork or another actively maintained renderer. It does not require a hosted map API, private key, or payment card.

## Provider search behavior and limitations

- The app uses OpenStreetMap healthcare tags queried through the public Overpass interpreter. It searches a 10 km radius around the GPS location or the coordinates returned by Android's city/locality geocoder.
- Categories query separate mapped tags for gynecology/obstetrics, hospitals, outpatient clinics/doctor offices, and women's health facilities/support organizations. Results with no mapped name or valid object coordinates are omitted rather than assigned invented details.
- Results include OSM object identity and data-snapshot timestamp where available, calculated distance, mapped address/contact/specialty fields, and a link to the source record. The app explicitly labels records as community data that is not independently verified. Missing contact, qualification, specialty, and booking information is called out; a listed booking URL does not prove availability.
- OpenStreetMap/Overpass coverage is incomplete and varies by locality. OSM is not a verified doctor directory: names, specialties, phone numbers, affiliations, qualifications, and appointment information may be missing or stale. Gynecologist searches can only find objects carrying relevant specialty/name tags; they cannot provide a complete list of licensed doctors. A broader directory requires a reputable provider-data API or partnership, with its own coverage, licensing, and credentials.
- Women's-center results can include mapped non-medical support organizations; the result type identifies those separately from medically tagged facilities. This search does not infer treatment, diagnostic, or emergency services.
- Search requests are user-triggered, use POST, and display the nearest 20 results at a time with local load-more pagination over the returned, distance-sorted data. The feature displays rate-limit, timeout, server, parse, empty-result, and retry states. Public Overpass availability and rate limits are not guaranteed. A high-volume public release should use a properly licensed/reliable provider service rather than depend on the shared public endpoint.
- Search coordinates and the query are sent to Overpass. The location is not written to the Mahila backend/MySQL by this feature. OSM attribution in the app links to the ODbL/copyright page.

The public Nominatim API is deliberately not called directly: its public service has strict shared-use requirements. Manual geocoding uses Android's `Geocoder`; availability depends on the device's geocoding provider and internet access. If it returns no match, try a more specific or larger locality name. A production app may need an approved geocoding provider or a managed proxy.

## Testing

Run the Android local tests and debug build from the project root:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

Searches and tiles require device internet. GPS search and display of the device location additionally require location permission and enabled location services; manual city search does not require GPS permission. If tiles fail, check internet and tap **Retry map**. Tile loading, provider listings, GPS, phone calls, and directions still need an on-device/emulator check; compilation and unit tests alone do not prove those services work.
