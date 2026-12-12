# Archived Modules (Excluded from APK Build)

This folder holds paused or unused features so they do not bloat the APK or break compilation, while keeping every original file ready to restore anytime.

## Contents
- `admin_portal/`
  - `features/admin/` — Full Admin Portal UI & `AdminViewModel` (Overview, Member Insights, Competition Control, Member Engagement, Entrance QR Terminal, Passcode Gate)
  - `database/AdminFirestoreRepository.kt` — Admin Firestore operations
  - `models/AdminModels.kt` — Admin dashboard data models
  - `utils/AdminAnalyticsEngine.kt` & `utils/QrMatrixGenerator.kt` — Admin analytics and reception QR matrix generator
  - `integration/ExternalGymSync.kt` — Admin CSV/JSON export & sync bridge
  - `test/AdminFirestoreRepositoryRuleTest.kt` — Admin Firestore rules test
- `unused_services/` — Legacy Phase 1 mock services (`AttendanceService.kt`, `AuthService.kt`, `GymCommunityServices.kt`, `MembershipService.kt`, `NutritionService.kt`, `SampleGymData.kt`)
- `unused_assets/` — Unused starter JPEG images previously under `src/assets/images/`

## How to Restore Later
1. Move the desired files back to their original paths under `app/src/main/java/com/example/...` and `app/src/test/java/com/example/...`.
2. Search for `// [ARCHIVED: Admin Portal]` in `AppRoutes.kt`, `AppNavHost.kt`, and `GymArchitectureTest.kt` and uncomment those sections.
