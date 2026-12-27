# code-index (يُولَّد تلقائياً — لا تقرأه كاملاً)

> الاستعمال: `Grep "اسم_الرمز" docs/code-index.md` ثم Read بنطاق أسطر من الملف الناتج.

<!-- repomap:auto:start (tools/repomap.py — لا تعدّل يدوياً) -->
## Code index (auto)
> 164 ملفاً · 20761 سطراً. للتفاصيل: Grep باسم الرمز ثم Read بنطاق أسطر، لا تقرأ الملفات الكبيرة كاملة.
> الأكبر: worker.js 1000 · fixture.json 694 · home-b.html 632 · Kit.kt 585 · home-directions.html 548 · CatImport.kt 471 · BenHome.kt 467 · NatRef.kt 446

### ./
- CLAUDE.md (75)
- README.md (174)
- manifest.json (44)
- sw.js (84)
- version.json (9)
### .github/workflows/
- android.yml (112)
- repomap.yml (41)
- unpack-zip.yml (79)
- worker.yml (42)
### android/
- build.gradle.kts (7)
- settings.gradle.kts (19)
### android/app/
- build.gradle.kts (120)
- google-services.json (30)
### android/app/src/main/
- AndroidManifest.xml (49)
### android/app/src/main/assets/
- gender_lex.json (1)
### android/app/src/main/java/dev/saged/grcs/
- GrcsApp.kt (13): GrcsApp
- MainActivity.kt (109): MainActivity, Fg
### android/app/src/main/java/dev/saged/grcs/auth/
- AuthRepo.kt (139): AuthUser, AuthState, AuthException, AuthRepo
- Http.kt (59): HttpResult, Http
- Pbkdf2.kt (26): Pbkdf2
- SessionStore.kt (63): SessionStore, Session
### android/app/src/main/java/dev/saged/grcs/config/
- Backend.kt (11): Backend
- BrandConfig.kt (147): BrandConfig
### android/app/src/main/java/dev/saged/grcs/data/
- Accounts.kt (110): Accounts
- Aid.kt (88): AidType, Aid
- ArText.kt (34): ArText
- Audit.kt (42): AuditEntry, Audit
- BackgroundJobs.kt (77): SyncWorker, MsgWorker, UpdateWorker, BackgroundJobs
- Backups.kt (77): BackupFile, Backups
- CampAdmin.kt (30): CampInfo, Templates, CampDiag
- CatImport.kt (471): Sig, CatType, CatRow, CatItem, CatApplied, Cat
- Clock.kt (52): Clock
- CrashLog.kt (48): CrashLog
- DataRepo.kt (358): CampSummary, DataRepo
- Derive.kt (55): Derive
- Export.kt (262): ExportResult, Export
- ExportFiles.kt (41): ExFile, ExportFiles
- ExportJobs.kt (97): JobState, ExportJobs, ExportService
- FamCache.kt (145): FamCache
- FamWriter.kt (101): FamWriter
- Fs.kt (265): FsException, FamDoc, Usage, Fs
- GenderInfer.kt (43): GenderInfer
- ImportBatch.kt (89): BatchRow, BatchRec, BatchDiff, UndoResult, ImportBatch
- Importer.kt (228): ImportPreview, Importer
- Maintenance.kt (30): Maintenance
- Merge.kt (101): Merge, CacheTomb
- Messages.kt (155): Messages
- MsgNotifier.kt (111): MsgNotifier
- NatRef.kt (446): RefCols, RefMeta, RefEntry, RefParsed, Cells, NatRef, RcResult +2
- NatStream.kt (155): NatStream
- PFields.kt (19): PFields
- PFilter.kt (60): PFilter
- People.kt (91): People
- Push.kt (92): Push, PushService
- Quality.kt (96): Issue, Quality
- Query.kt (120): Cond, QFieldDef, Preset, Saved, QResult, Query
- Rel.kt (41): Rel, Nid, FormResult
- Similar.kt (82): SimPair, Similar
- Staff.kt (113): Staff
- Stats.kt (69): CampStats, Stats
- Transfer.kt (89): TransferPlan, Transfer
- Trash.kt (107): TrashItem, Trash
- Updater.kt (169): UpInfo, UpState, Updater
- Vuln.kt (95): VulnResult, VulnFamily, Vuln
- Xlsx.kt (129): Xlsx
### android/app/src/main/java/dev/saged/grcs/ui/ben/
- BenHome.kt (467): BenHome
- BenMember.kt (190): BenMemberSheet
### android/app/src/main/java/dev/saged/grcs/ui/camps/
- CampsScreen.kt (210): CampsScreen
- CatsPage.kt (74): CatsPage
### android/app/src/main/java/dev/saged/grcs/ui/components/
- Kit.kt (585): Modifier.cardShadow, QCard, IconTile, Conn, ConnState, ConnBadge, HeaderState +29
- QField.kt (175): QField, QSelect, PickSheet, FilterLabel, FilterLabelPlain, CheckRow, QChip +1
- UpdateBar.kt (91): UpdateBar, UpdatePrompt
### android/app/src/main/java/dev/saged/grcs/ui/home/
- CampHome.kt (113): CampSections, DataEntryBody
- HomeBlocks.kt (271): QuickAction, QuickActions, Demography, CampsBoard, CampInfoCard
- HomeHero.kt (139): HeroStat, HomeHero, HomeSkeleton
- HomeScreen.kt (299): HomeScreen
### android/app/src/main/java/dev/saged/grcs/ui/icons/
- Fa.kt (186): Fa
- QIcons.kt (52): QIcons
- Tatreez.kt (20): tatreezStar
### android/app/src/main/java/dev/saged/grcs/ui/login/
- LoginScreen.kt (191): LoginScreen
### android/app/src/main/java/dev/saged/grcs/ui/messages/
- MessagesScreen.kt (237): MessagesScreen
### android/app/src/main/java/dev/saged/grcs/ui/more/
- AidReportPage.kt (66): AidReportPage
- AidScreen.kt (222): AidScreen
- AuditPage.kt (87): AuditPage
- CampPages.kt (265): CampInfoPage, TransferLogPage, SyncDiagPage, CampDangerPage
- CatImportUi.kt (218): CatImportFlow
- ChangePwPage.kt (65): ChangePwPage
- ExportPage.kt (203): ExportPage
- ImportPage.kt (287): ImportPage
- MoreScreen.kt (379): MoreScreen
- QualityPage.kt (207): QualityPage
- QueryPage.kt (161): QueryPage
- RapidPage.kt (221): RapidPage
- ReconcilePage.kt (249): ReconcilePage
- SimilarPage.kt (119): SimilarPage
- StaffPage.kt (244): StaffPage
- TrashPage.kt (80): TrashPage
- VulnPage.kt (76): VulnPage
### android/app/src/main/java/dev/saged/grcs/ui/motion/
- Haptics.kt (27): Haptics, rememberHaptics
- MotionSpecs.kt (23): MotionSpecs
- PressScale.kt (29): Modifier.pressScale
- ReducedMotion.kt (20): rememberMotionEnabled
- Skeleton.kt (43): Modifier.shimmer
- Staggered.kt (45): Modifier.staggeredEntrance, AutoStagger, Modifier.autoEntrance
### android/app/src/main/java/dev/saged/grcs/ui/opening/
- OpeningScreen.kt (121): OpeningScreen
### android/app/src/main/java/dev/saged/grcs/ui/people/
- AidDialog.kt (74): AidDialog
- PeopleScreen.kt (395): PeopleScreen, TierChip
- PersonDetail.kt (290): PersonDetailBody
- PersonForm.kt (412): NidState, PersonForm, NidInput, AgeChips, IconSwitch, GenderSeg
- TagsDialog.kt (104): TagsDialog
- TransferDialog.kt (74): TransferDialog
### android/app/src/main/java/dev/saged/grcs/ui/shell/
- AppShell.kt (315): ShellState, Immersive, AppShell
- GlobalSearch.kt (178): GlobalSearch
- SystemBars.kt (61): barIcons, SystemBarsFrame
### android/app/src/main/java/dev/saged/grcs/ui/theme/
- Buzz.kt (31): Buzz
- OklchMath.kt (41): OklchMath
- Theme.kt (94): Palette, paletteOf, ThemePref, GrcsTheme
- Type.kt (34): GrcsFonts, rememberReduceMotion
- UiPrefs.kt (25): UiPrefs
### android/app/src/main/res/drawable/
- ic_launcher_background.xml (18)
- ic_launcher_foreground.xml (132)
- ic_launcher_monochrome.xml (13)
- opening_scene.xml (126)
- opening_sun.xml (17)
### android/app/src/main/res/mipmap-anydpi-v26/
- ic_launcher.xml (7)
- ic_launcher_round.xml (7)
### android/app/src/main/res/values/
- colors.xml (5)
- strings.xml (5)
- themes.xml (15)
### android/app/src/main/res/xml/
- update_paths.xml (5)
### android/app/src/test/java/dev/saged/grcs/
- LongShotTest.kt (79): LongShotTest
- PaletteContrastTest.kt (35): PaletteContrastTest
- ShotTest.kt (93): ShotTest
- SystemBarsTest.kt (58): SystemBarsTest
### android/app/src/test/java/dev/saged/grcs/data/
- ArTextTest.kt (44): ArTextTest
- ExportFilesTest.kt (15): ExportFilesTest
- ExportWideTest.kt (38): ExportWideTest
- NatRefTest.kt (181): NatRefTest, CellsTest, MergeTest, ImportBatchTest, ImportEnrichTest, CatImportTest
- NatStreamTest.kt (69): NatStreamTest
- PerfTest.kt (83): PerfTest
### backend/worker/
- push.test.mjs (32): msg
- worker.js (1000): gazaDay, backupClaims, backupAllowed, handleBackupUpload, handleBackupList, handleBackupGet, pruneBackups +63
### docs/
- ARCHITECTURE.md (71)
- NATIVE.md (40)
- README.md (25)
- repo-map.md (142)
### docs/archive/
- NATIVE-PLAN.md (61)
### docs/web-spec/
- INDEX.md (240)
- PORT.md (65)
- extract.py (24)
- fixture.json (694)
- fixture.py (35): ago, fam
- gen-fa.py (17): ident
- patch-font-metrics.py (10)
- shoot-kt.sh (4)
- shoot-web.js (49)
### prototype/
- home-b.html (632)
- home-directions.html (548)
### prototype/brand/
- badges.html (45)
- gen.py (122): hexc, star, leaf, palm, bird, flag, scene +4
- page.py (51): disc_bg, ic
- vd.py (96): num, circ, bbox, attrs, aname, render, parse +1
### tools/
- repomap.py (151): files, symbols, build, main
- ui_audit.py (141): kt_files, audit, system_bars, top, render, main
<!-- repomap:auto:end -->
