# WEATHER 1.0 — public provider review

Reviewed on 2026-12-05. This is a product/engineering review of public provider documentation, not legal advice or acceptance of any provider's terms. Recheck all terms before enabling a network provider in a release.

## Decision for this stage

Do not connect a forecast source. The app has no server, and the requested scope prohibits paid services, required accounts, secrets, and adding network access before suitability is established. Keep a provider interface and an explicit `not configured` result. The WEATHER UI must not manufacture weather values.

## Candidates

### Open-Meteo

Official sources:
- Terms: https://open-meteo.com/en/terms
- Pricing: https://open-meteo.com/en/pricing
- Data licence: https://open-meteo.com/en/licence

The free/open-access API explicitly excludes commercial use. Its published limits are 600 requests/minute, 5,000/hour, fewer than 10,000/day and 300,000/month; rate limits can be applied by IP and application. No key/account is needed for that free tier, but this does not make it suitable for a commercial app. Commercial plans grant a commercial-use licence and API key; the Standard plan is listed at USD 29/month for 1M monthly calls, Professional USD 99/month for 5M, with enterprise/custom options. Weather data are CC BY 4.0: attribution and disclosure of modifications are required. The service provides no uptime guarantee for the free tier and disclaims accuracy/availability warranties; its terms can change. The reviewed pages do not establish a safe indefinite-retention right for all API payloads, so such a right must not be assumed.

**Decision:** reject for this stage: free tier is non-commercial; commercial endpoint requires paid subscription and API key.

### MET Norway Locationforecast 2.0

Official sources:
- Terms of Service (revision 2026-11-05): https://api.met.no/doc/TermsOfService
- Data policy: https://api.met.no/doc/License
- Locationforecast 2.0 documentation: https://api.met.no/weatherapi/locationforecast/2.0/documentation

Forecast data are open under CC BY 4.0 and NLOD 2.0, with source credit to MET Norway. Terms permit data use for any purpose including paid-for apps, subject to attribution and service terms. No account or API key is identified as required by the reviewed forecast documentation. However, requests must identify the application and provide a contact email or contact URL in User-Agent; clients must respect `Expires`, cache responses and use `If-Modified-Since`, limit coordinates to at most four decimals, avoid background refresh while the mobile app is not in use, and stay below 20 requests/second across all app installs (special agreement above that). The provider recommends a proxy for privacy because direct calls disclose the user's IP and requested coordinates in provider logs. The terms disclaim delivery guarantees/SLA and direct mobile access is not the preferred architecture. Forecast cadence is hourly for Nordic locations and every six hours elsewhere; identical requests must not be repeated more frequently than the endpoint's documented intervals (at least 30 minutes Nordic / three hours elsewhere, plus response headers).

**Decision:** promising as a no-key commercial-capable candidate, but not connected. This app currently has no dedicated operator contact address, privacy-reviewed forecast proxy, or network permission; a client-side rollout would disclose location and IP to MET Norway. Terms require identifying contact details and careful caching. Reassess these product/privacy prerequisites before enabling it; do not silently add a backend or use a fictitious contact identity.

### WeatherAPI.com

Official sources:
- Pricing: https://www.weatherapi.com/pricing
- API terms: https://www.weatherapi.com/terms
- Docs: https://www.weatherapi.com/docs/

The current pricing page lists 100,000 calls/month on Free, three-day forecast, prior-day history, real-time weather, and says Free covers commercial apps. Account registration and API key are required. Free users must credit WeatherAPI.com by name or logo according to the API terms. The current API terms permit a single key/subscription for one mobile/online application; keys must be kept confidential and not embedded in client-side code without appropriate access controls. They allow caching for up to 60 minutes for current conditions and 24 hours for forecasts; historical data have no cache limit, but data storage beyond the subscription term is prohibited. A conspicuous end-user uncertainty/safety disclaimer is required. Quota exhaustion pauses service until reset; provider can change limits on notice. Current pricing page says Free has no card, 100K/month, 10 requests/second and 95.5% uptime, but the reviewed terms' versioning/retention language should be verified against the exact agreement before use.

**Decision:** reject for this stage: API key in a distributed Android client cannot be protected by the required confidentiality terms; registration and a provider agreement are needed. Current status and retention wording also require confirmation before production use.

### OpenWeather (self-service)

Official sources:
- Detailed pricing/licence: https://openweathermap.org/full-price
- Guide and licence: https://openweathermap.org/guide#licensing
- FAQ: https://openweathermap.org/faq

Self-service APIs require account/API key. Current price matrix shows paid fixed plans starting at USD 40/month (10M calls); public pages for older Free offers and current One Call offers do not constitute a reason to rely on a permanent free commercial entitlement. The published self-service licence is ODbL and commercial use is permitted, with visible attribution required; the licence explainer describes share-alike conditions for derivative works and storage/redistribution rights depend on the selected licence. One Call advertises 1,000 free calls/day but requires signup/payment details and bills beyond the included allowance. Data delivery/availability and quotas vary by product/tier; terms and product revisions can change.

**Decision:** reject for this stage: account/key and billing controls are required, free availability is product-specific, and the licence's database/share-alike and redistribution conditions need a product-specific legal review before persistent offline caching.

## Implementation boundary

This build only defines a provider contract and a `NotConfigured` provider. It does not issue HTTP requests, add `INTERNET` permission, request/retain API credentials, or persist forecast snapshots. All forecast fields remain absent until a lawful, privacy-reviewed provider implementation is deliberately added. User-authored weather notes remain separate from forecasts and are never labeled as official measurements.
