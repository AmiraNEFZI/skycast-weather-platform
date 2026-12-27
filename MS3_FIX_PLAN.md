# MS3 Fix Plan - 22 Defects

## Status Legend
- ✅ FIXED - Implemented and tested
- ⏳ IN PROGRESS - Being fixed
- ❌ NOT STARTED
- 🧪 TESTED - Verified in running app

## 1. Login and Navigation (3 items)

### 1.1 Normal user redirect to /dashboard fails
**Status:** ❌ NOT STARTED
**Issue:** post-login-redirect.ts sends normal users to `/dashboard` which doesn't exist
**Fix:** Redirect normal users to `/` instead
**Files:** `Frontend/src/app/core/auth/post-login-redirect.ts`

### 1.2 register() returns wrong URL
**Status:** ❌ NOT STARTED  
**Issue:** After sign-up, should apply role-based redirect, not land on /connexion
**Fix:** Apply same redirect logic as login
**Files:** `Frontend/src/app/core/auth/*.ts`

### 1.3 Reload forces redirect
**Status:** ❌ NOT STARTED
**Issue:** Every token change triggers redirect
**Fix:** Only redirect on actual login events, not on token refresh
**Files:** `Frontend/src/app/core/auth/post-login-redirect.ts`

## 2. Forecasts API (4 items)

### 2.1 Past data returned from API
**Status:** ❌ NOT STARTED
**Issue:** Public endpoints return past rows
**Fix:** Return data from current hour/today forward in city's timezone
**Files:** `Backend/forecast-service/.../ForecastPublicController.java`

### 2.2 Timezone parsing error
**Status:** ❌ NOT STARTED
**Issue:** CurrentWeatherService parses city's local time as UTC
**Fix:** Use offset from Open-Meteo
**Files:** `Backend/forecast-service/.../CurrentWeatherService.java`

### 2.3 Open-Meteo failure returns 500
**Status:** ❌ NOT STARTED
**Issue:** Should return 503/502
**Fix:** Proper error handling and status codes
**Files:** `Backend/forecast-service/.../SynchronisationService.java`

### 2.4 Integer values drop forecast lists
**Status:** ❌ NOT STARTED
**Issue:** Read Open-Meteo numbers as Number type
**Fix:** Handle both Integer and Double parsing
**Files:** `Backend/forecast-service/.../SynchronisationService.java`

## 3. Synchronization (2 items)

### 3.1 sync-all stops at first failure
**Status:** ❌ NOT STARTED
**Issue:** Should continue and return per-city result
**Fix:** Collect results, don't throw on first error
**Files:** `Backend/forecast-service/.../AdminController.java`, `SynchronisationService.java`

### 3.2 Initial sync fails (MS1 not ready)
**Status:** ❌ NOT STARTED
**Issue:** Startup sync fails because MS1 not registered yet
**Fix:** Retry logic with exponential backoff
**Files:** `Backend/forecast-service/.../DataInitializer.java`

## 4. Activities Front Office (3 items)

### 4.1 Missing activity types
**Status:** ❌ NOT STARTED
**Issue:** UI only offers 4 types, missing PLAGE and SPORT_EXTERIEUR
**Fix:** Add missing types to enum/dropdown
**Files:** `Frontend/src/app/features/forecasts/*.ts`, `Backend/.../TypeActivite.java`

### 4.2 Shows city ID instead of name
**Status:** ❌ NOT STARTED
**Issue:** List shows city id, not name; wrong timezone
**Fix:** Fetch city name from MS1, use city's timezone
**Files:** `Frontend/src/app/features/forecasts/*.ts`

### 4.3 Missing CRUD tests
**Status:** ❌ NOT STARTED
**Issue:** Test create, list, edit, delete, limit of 10, 7-day window, errors
**Fix:** Write comprehensive tests
**Files:** `Backend/forecast-service/src/test/...`

## 5. Activities Back Office (4 items)

### 5.1 No admin activity management screen
**Status:** ❌ NOT STARTED
**Issue:** No UI for /api/admin/activities
**Fix:** Create admin activities page with CRUD
**Files:** `Frontend/src/app/features/admin/activities-admin-page.ts` (NEW)

### 5.2 Admin create/update ignores fields
**Status:** ❌ NOT STARTED
**Issue:** Ignores title, comment, heureDebut, dureeHeures
**Fix:** Accept and store all fields or remove from request
**Files:** `Backend/forecast-service/.../AdminService.java`

### 5.3 Invalid sort field (dateCreation vs creeLe)
**Status:** ❌ NOT STARTED
**Issue:** Default sort uses dateCreation but field is creeLe
**Fix:** Whitelist sort fields, map to correct field names
**Files:** `Backend/forecast-service/.../AdminService.java`

### 5.4 Search escaping and date filter bugs
**Status:** ❌ NOT STARTED
**Issue:** Searching ( returns error; one-date filter broken
**Fix:** Escape regex; handle single date correctly
**Files:** `Backend/forecast-service/.../AdminService.java`

## 6. Synchronization History (1 item)

### 6.1 Sync history never saved
**Status:** ❌ NOT STARTED
**Issue:** Success rate stays at 0
**Fix:** Create HistoriqueSynchronisation entity and save every attempt
**Files:** `Backend/forecast-service/.../document/HistoriqueSynchronisation.java` (NEW)

## 7. Statistics (1 item)

### 7.1 Statistics incomplete/incorrect
**Status:** ❌ NOT STARTED
**Issue:** Empty forecasts by city/source/condition; wrong dates; newest last; loads all docs
**Fix:** Use aggregations; apply period filter; newest first; count correctly
**Files:** `Backend/forecast-service/.../AdminService.java`

## 8. Admin Dashboard (1 item)

### 8.1 Dashboard issues
**Status:** ❌ NOT STARTED
**Issue:** Must display all stats, refresh every 10s, show update time, use MS3 only
**Fix:** Complete dashboard implementation
**Files:** `Frontend/src/app/features/admin/forecast-dashboard-admin.ts`

## 9. Build Issues (2 items)

### 9.1 ng build exceeds 8kB budget
**Status:** ❌ NOT STARTED
**Issue:** login-page.ts styles too large
**Fix:** Extract styles to separate .css file
**Files:** `Frontend/src/app/features/auth/login-page.ts`, `.css`

### 9.2 ng test fails to compile
**Status:** ❌ NOT STARTED
**Issue:** Irrigation and shared specs errors
**Fix:** List errors; make MS3 tests run
**Files:** Test files

## 10. Alerts/RabbitMQ (1 item)

### 10.1 Prove RabbitMQ event publishing
**Status:** ❌ NOT STARTED
**Issue:** Verify previsions.actualisees event is published
**Fix:** Create test queue; write MS3_POUR_MS5.md integration doc
**Files:** Test, `MS3_POUR_MS5.md` (NEW)

---

## Implementation Order (Priority)

1. **Critical Navigation Fixes** (1.1, 1.2, 1.3) - Users can't navigate
2. **API Data Correctness** (2.1, 2.2) - Wrong data returned
3. **Build Fixes** (9.1, 9.2) - Can't build/test
4. **Activity Types** (4.1) - Missing functionality
5. **Admin Activity Screen** (5.1) - Core missing feature
6. **Sync Improvements** (3.1, 3.2) - Reliability
7. **Statistics/Dashboard** (7.1, 8.1) - Admin experience
8. **Polish** (All remaining items)

## Shared Files Requiring Team Coordination

- `Frontend/src/app/core/auth/*.ts` - Shared auth logic
- `Frontend/src/app/app.routes.ts` - Application routing
- `docker-compose.yml` - If database changes needed
- `Backend/Getway/Getway/application.yml` - If routes change

