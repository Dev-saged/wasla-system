# code-index (يُولَّد تلقائياً — لا تقرأه كاملاً)

> الاستعمال: `Grep "اسم_الرمز" docs/code-index.md` ثم Read بنطاق أسطر من الملف الناتج.

<!-- repomap:auto:start (tools/repomap.py — لا تعدّل يدوياً) -->
## Code index (auto)
> 143 ملفاً · 18074 سطراً. للتفاصيل: Grep باسم الرمز ثم Read بنطاق أسطر، لا تقرأ الملفات الكبيرة كاملة.
> الأكبر: fixture.json 694 · home-b.html 632 · home-directions.html 548 · Kit.kt 484 · CatImport.kt 471 · NatRef.kt 446 · BenHome.kt 446 · PersonForm.kt 397

### ./
- CLAUDE.md (54)
- README.md (248)
- manifest.json (44)
- sw.js (82)
- version.json (8)
### .github/workflows/
- android.yml (112)
- repomap.yml (41)
- unpack-zip.yml (79)
### android/
- build.gradle.kts (7)
- settings.gradle.kts (19)
### android/app/
- build.gradle.kts (118)
- google-services.json (30)
### android/app/src/main/
- AndroidManifest.xml (44)
### android/app/src/main/assets/
- gender_lex.json (1)
### android/app/src/main/java/dev/saged/grcs/
- MainActivity.kt (105): MainActivity, Fg
### android/app/src/main/java/dev/saged/grcs/auth/
- AuthRepo.kt (139): AuthUser, AuthState, AuthException, AuthRepo
- Http.kt (59): HttpResult, Http
- Pbkdf2.kt (26): Pbkdf2
- SessionStore.kt (63): SessionStore, Session
### android/app/src/main/java/dev/saged/grcs/config/
- Backend.kt (11): Backend
- BrandConfig.kt (99): BrandConfig
### android/app/src/main/java/dev/saged/grcs/data/
- Accounts.kt (105): Accounts
- Aid.kt (88): AidType, Aid
- Audit.kt (42): AuditEntry, Audit
- BackgroundJobs.kt (77): SyncWorker, MsgWorker, UpdateWorker, BackgroundJobs
- Backups.kt (75): BackupFile, Backups
- CampAdmin.kt (30): CampInfo, Templates, CampDiag
- CatImport.kt (471): Sig, CatType, CatRow, CatItem, CatApplied, Cat
- Clock.kt (52): Clock
- DataRepo.kt (320): CampSummary, DataRepo
- Derive.kt (55): Derive
- Export.kt (262): ExportResult, Export
- ExportFiles.kt (41): ExFile, ExportFiles
- ExportJobs.kt (97): JobState, ExportJobs, ExportService
- FamCache.kt (125): FamCache
- FamWriter.kt (89): FamWriter
- Fs.kt (265): FsException, FamDoc, Usage, Fs
- GenderInfer.kt (41): GenderInfer
- ImportBatch.kt (89): BatchRow, BatchRec, BatchDiff, UndoResult, ImportBatch
- Importer.kt (228): ImportPreview, Importer
- Maintenance.kt (30): Maintenance
- Merge.kt (101): Merge, CacheTomb
- Messages.kt (153): Messages
- MsgNotifier.kt (94): MsgNotifier
- NatRef.kt (446): RefCols, RefMeta, RefEntry, RefParsed, Cells, NatRef, RcResult +2
- NatStream.kt (155): NatStream
- PFields.kt (19): PFields
- PFilter.kt (60): PFilter
- People.kt (66): People
- Quality.kt (96): Issue, Quality
- Query.kt (120): Cond, QFieldDef, Preset, Saved, QResult, Query
- Rel.kt (41): Rel, Nid, FormResult
- Similar.kt (82): SimPair, Similar
- Staff.kt (113): Staff
- Stats.kt (69): CampStats, Stats
- Transfer.kt (89): TransferPlan, Transfer
- Trash.kt (107): TrashItem, Trash
- Updater.kt (169): UpInfo, UpState, Updater
- Vuln.kt (91): VulnResult, VulnFamily, Vuln
- Xlsx.kt (129): Xlsx
### android/app/src/main/java/dev/saged/grcs/ui/ben/
- BenHome.kt (446): BenHome
- BenMember.kt (190): BenMemberSheet
### android/app/src/main/java/dev/saged/grcs/ui/camps/
- CampsScreen.kt (172): CampsScreen
- CatsPage.kt (73): CatsPage
### android/app/src/main/java/dev/saged/grcs/ui/components/
- Kit.kt (484): Modifier.cardShadow, QCard, IconTile, Conn, ConnState, ConnBadge, AppHeader +26
- QField.kt (170): QField, QSelect, PickSheet, FilterLabel, FilterLabelPlain, CheckRow, QChip +1
- UpdateBar.kt (88): UpdateBar, UpdatePrompt
### android/app/src/main/java/dev/saged/grcs/ui/home/
- CampHome.kt (163): CampSections, DataEntryBody
- HomeCharts.kt (91): HomeCharts, Pyramid
- HomeScreen.kt (316): HomeScreen
### android/app/src/main/java/dev/saged/grcs/ui/icons/
- Fa.kt (186): Fa
- QIcons.kt (52): QIcons
- Tatreez.kt (20): tatreezStar
### android/app/src/main/java/dev/saged/grcs/ui/login/
- LoginScreen.kt (187): LoginScreen
### android/app/src/main/java/dev/saged/grcs/ui/messages/
- MessagesScreen.kt (232): MessagesScreen
### android/app/src/main/java/dev/saged/grcs/ui/more/
- AidReportPage.kt (66): AidReportPage
- AidScreen.kt (220): AidScreen
- AuditPage.kt (86): AuditPage
- CampPages.kt (265): CampInfoPage, TransferLogPage, SyncDiagPage, CampDangerPage
- CatImportUi.kt (218): CatImportFlow
- ChangePwPage.kt (65): ChangePwPage
- ExportPage.kt (203): ExportPage
- ImportPage.kt (286): ImportPage
- MoreScreen.kt (364): MoreScreen
- QualityPage.kt (206): QualityPage
- QueryPage.kt (158): QueryPage
- RapidPage.kt (221): RapidPage
- ReconcilePage.kt (249): ReconcilePage
- SimilarPage.kt (119): SimilarPage
- StaffPage.kt (244): StaffPage
- TrashPage.kt (80): TrashPage
- VulnPage.kt (76): VulnPage
### android/app/src/main/java/dev/saged/grcs/ui/opening/
- OpeningScreen.kt (120): OpeningScreen
### android/app/src/main/java/dev/saged/grcs/ui/people/
- AidDialog.kt (74): AidDialog
- PeopleScreen.kt (351): PeopleScreen, TierChip
- PersonDetail.kt (289): PersonDetailBody
- PersonForm.kt (397): NidState, PersonForm, NidInput, AgeChips, IconSwitch, GenderSeg
- TagsDialog.kt (104): TagsDialog
- TransferDialog.kt (74): TransferDialog
### android/app/src/main/java/dev/saged/grcs/ui/shell/
- AppShell.kt (251): ShellState, Immersive, AppShell
- GlobalSearch.kt (175): GlobalSearch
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
- PaletteContrastTest.kt (35): PaletteContrastTest
- ShotTest.kt (84): ShotTest
### android/app/src/test/java/dev/saged/grcs/data/
- ExportFilesTest.kt (15): ExportFilesTest
- ExportWideTest.kt (38): ExportWideTest
- NatRefTest.kt (181): NatRefTest, CellsTest, MergeTest, ImportBatchTest, ImportEnrichTest, CatImportTest
- NatStreamTest.kt (69): NatStreamTest
### docs/
- ARCHITECTURE.md (71)
- NATIVE-PLAN.md (61)
- NATIVE.md (40)
- repo-map.md (122)
### docs/web-spec/
- INDEX.md (240)
- PORT.md (65)
- extract.py (24)
- fixture.json (694)
- fixture.py (35): ago, fam
- gen-fa.py (17): ident
- patch-font-metrics.py (10)
- shoot-kt.sh (4)
- shoot-web.js (47)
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
<!-- repomap:auto:end -->
