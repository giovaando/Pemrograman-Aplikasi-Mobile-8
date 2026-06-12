# Notes App 📝 — Tugas Praktikum Minggu 8

Upgrade **Notes App** dengan **Platform-Specific Features**: Koin Dependency Injection, `expect/actual` pattern untuk DeviceInfo, NetworkMonitor, dan BatteryInfo, serta integrasi UI yang menampilkan informasi perangkat dan status koneksi internet secara real-time. Dibangun dengan **Kotlin Multiplatform + Compose Multiplatform**.

> Tugas Praktikum Minggu 8 — IF25-22017 Pengembangan Aplikasi Mobile  
> Institut Teknologi Sumatera  
> **Nama:** Giovan Lado  
> **NIM:** 123140068  
> **Branch:** `week-8`

---

## Fitur yang Diimplementasikan

| # | Fitur | Bobot | Status |
|---|-------|-------|--------|
| 1 | Koin Dependency Injection untuk seluruh app | 25% | ✅ |
| 2 | `DeviceInfo` dengan `expect/actual` | 25% | ✅ |
| 3 | `NetworkMonitor` dengan `expect/actual` | 25% | ✅ |
| 4 | Device Info di Settings Screen | 20% | ✅ |
| 5 | Network Status Indicator di main screen | 20% | ✅ |
| 6 | Semua dependencies di-inject melalui Koin | 25% | ✅ |
| 7 | **BONUS**: `BatteryInfo` dengan `expect/actual` | +10% | ✅ |

---

## Architecture Diagram

```
┌─────────────────────────────────────────────────────────────┐
│                        Compose UI Layer                      │
│                                                              │
│  App.kt ──► NetworkStatusIndicator (animated banner)         │
│                                                              │
│  NotesScreen   FavoritesScreen   SettingsScreen              │
│       │               │               │                      │
│  koinViewModel() koinViewModel() koinViewModel()             │
│       │               │               │                      │
└───────┼───────────────┼───────────────┼──────────────────────┘
        │               │               │
        ▼               ▼               ▼
┌─────────────────────────────────────────────────────────────┐
│                       ViewModel Layer                        │
│                                                              │
│   NoteViewModel          SettingsViewModel   ProfileViewModel│
│   (NoteRepository,       (SettingsRepository)               │
│    SettingsRepository)                                       │
└───────────────────────────┬─────────────────────────────────┘
                            │ injected by Koin
                            ▼
┌─────────────────────────────────────────────────────────────┐
│                     Data / Repository Layer                  │
│                                                              │
│   NoteRepository          SettingsRepository                 │
│   (NotesDatabase)         (Settings / DataStore)             │
└───────────────────────────┬─────────────────────────────────┘
                            │ injected by Koin
                            ▼
┌─────────────────────────────────────────────────────────────┐
│                    Platform Services Layer                   │
│                                                              │
│   DeviceInfo      NetworkMonitor      BatteryInfo (bonus)   │
│   expect class    expect class        expect class           │
│        │               │                   │                 │
│   ┌────┴───┐      ┌────┴───┐          ┌────┴───┐            │
│   │Android │      │Android │          │Android │            │
│   │Build.* │      │Connect.│          │Battery │            │
│   │        │      │Manager │          │Manager │            │
│   ├────────┤      ├────────┤          ├────────┤            │
│   │  iOS   │      │  iOS   │          │  iOS   │            │
│   │UIDevice│      │ stub   │          │UIDevice│            │
│   ├────────┤      ├────────┤          ├────────┤            │
│   │  JVM   │      │  JVM   │          │  JVM   │            │
│   │os.name │      │ stub   │          │  stub  │            │
│   └────────┘      └────────┘          └────────┘            │
└─────────────────────────────────────────────────────────────┘
                            │
                            ▼
┌─────────────────────────────────────────────────────────────┐
│                      Koin DI Graph                           │
│                                                              │
│  commonModule                platformModule (expect/actual)  │
│  ├─ NotesDatabase             ├─ DatabaseDriverFactory       │
│  ├─ Settings                  ├─ DeviceInfo                  │
│  ├─ SettingsRepository        ├─ NetworkMonitor              │
│  ├─ NoteRepository            └─ BatteryInfo                 │
│  ├─ NoteViewModel                                            │
│  ├─ SettingsViewModel                                        │
│  └─ ProfileViewModel                                         │
└─────────────────────────────────────────────────────────────┘
```

---

## Penjelasan Implementasi

### 1. Koin Dependency Injection

Koin digunakan sebagai DI framework karena **pure Kotlin DSL**, tanpa code generation, dan mendukung Kotlin Multiplatform.

**`di/AppModule.kt`** (commonMain):
```kotlin
val commonModule = module {
    // Database
    single { NotesDatabase(get<DatabaseDriverFactory>().createDriver()) }

    // Settings & Repositories
    single { Settings() }
    single { SettingsRepository(get()) }
    single { NoteRepository(get()) }

    // ViewModels — Koin inject semua dependencies otomatis
    viewModelOf(::NoteViewModel)
    viewModelOf(::SettingsViewModel)
    viewModelOf(::ProfileViewModel)
}

// expect: setiap platform punya platformModule sendiri
expect val platformModule: Module

val appModules get() = listOf(commonModule, platformModule)
```

**Android** — Koin diinisialisasi di `MyApplication`:
```kotlin
class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidLogger(Level.DEBUG)
            androidContext(this@MyApplication)
            modules(appModules)
        }
    }
}
```

**iOS** — `initKoin()` dipanggil dari `MainViewController`:
```kotlin
fun MainViewController() = ComposeUIViewController(
    configure = { initKoin() }
) { App() }
```

**Inject di Composable** menggunakan `koinViewModel()` dan `koinInject()`:
```kotlin
// AppNavigation.kt — ViewModels otomatis di-inject
val noteViewModel: NoteViewModel = koinViewModel()

// SettingsScreen.kt — Platform services di-inject
val deviceInfo: DeviceInfo = koinInject()
val batteryInfo: BatteryInfo = koinInject()

// App.kt — Network monitor di-inject
val networkMonitor: NetworkMonitor = koinInject()
```

---

### 2. expect/actual Pattern — DeviceInfo

Menampilkan nama perangkat, versi OS, versi app, dan tipe perangkat (Smartphone/Tablet).

**commonMain** (`platform/DeviceInfo.kt`):
```kotlin
expect class DeviceInfo() {
    fun getDeviceName(): String
    fun getOsVersion(): String
    fun getAppVersion(): String
    fun isTablet(): Boolean
}
```

**androidMain** (`platform/DeviceInfo.android.kt`):
```kotlin
actual class DeviceInfo actual constructor() {
    actual fun getDeviceName() = "${Build.MANUFACTURER} ${Build.MODEL}"
    actual fun getOsVersion()  = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
    actual fun getAppVersion() = "2.0.0"
    actual fun isTablet(): Boolean {
        val metrics = Resources.getSystem().displayMetrics
        val diagonal = sqrt(
            (metrics.widthPixels / metrics.xdpi).pow(2) +
            (metrics.heightPixels / metrics.ydpi).pow(2)
        )
        return diagonal >= 7.0
    }
}
```

**iosMain** (`platform/DeviceInfo.ios.kt`):
```kotlin
actual class DeviceInfo actual constructor() {
    actual fun getDeviceName() = UIDevice.currentDevice.name
    actual fun getOsVersion()  = "iOS ${UIDevice.currentDevice.systemVersion}"
    actual fun getAppVersion() = "2.0.0"
    actual fun isTablet()      = UIDevice.currentDevice.userInterfaceIdiom == UIUserInterfaceIdiomPad
}
```

---

### 3. expect/actual Pattern — NetworkMonitor

Mengamati status koneksi internet secara reaktif menggunakan `Flow<Boolean>`.

**commonMain** (`platform/NetworkMonitor.kt`):
```kotlin
expect class NetworkMonitor() {
    fun isConnected(): Boolean
    fun observeConnectivity(): Flow<Boolean>
}
```

**androidMain** (`platform/NetworkMonitor.android.kt`):
```kotlin
actual class NetworkMonitor actual constructor() : KoinComponent {
    private val context: Context by inject()
    private val cm: ConnectivityManager by lazy { ... }

    actual fun isConnected(): Boolean {
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NET_CAPABILITY_INTERNET) &&
               caps.hasCapability(NET_CAPABILITY_VALIDATED)
    }

    actual fun observeConnectivity(): Flow<Boolean> = callbackFlow {
        trySend(isConnected())
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(true) }
            override fun onLost(network: Network)      { trySend(false) }
        }
        cm.registerNetworkCallback(request, callback)
        awaitClose { cm.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()
}
```

**Network Status Indicator** (animated, di `App.kt`):
```kotlin
val isConnected by networkMonitor.observeConnectivity().collectAsState(initial = true)

AnimatedVisibility(visible = !isConnected) {
    Surface(color = MaterialTheme.colorScheme.error) {
        Row {
            Icon(Icons.Default.CloudOff, "Offline")
            Text("Tidak ada koneksi internet")
        }
    }
}
```

---

### 4. expect/actual Pattern — BatteryInfo (BONUS +10%)

Menampilkan persentase baterai dan status pengisian daya.

**commonMain** (`platform/BatteryInfo.kt`):
```kotlin
expect class BatteryInfo() {
    fun getBatteryLevel(): Int  // 0-100, atau -1 jika tidak tersedia
    fun isCharging(): Boolean
}
```

**androidMain** (`platform/BatteryInfo.android.kt`):
```kotlin
actual class BatteryInfo actual constructor() : KoinComponent {
    private val context: Context by inject()
    private val batteryManager: BatteryManager by lazy { ... }

    actual fun getBatteryLevel() =
        batteryManager.getIntProperty(BATTERY_PROPERTY_CAPACITY)

    actual fun isCharging(): Boolean {
        val intent = context.registerReceiver(null, IntentFilter(ACTION_BATTERY_CHANGED))
        val status = intent?.getIntExtra(EXTRA_STATUS, -1) ?: -1
        return status == BATTERY_STATUS_CHARGING || status == BATTERY_STATUS_FULL
    }
}
```

**iosMain** (`platform/BatteryInfo.ios.kt`):
```kotlin
actual class BatteryInfo actual constructor() {
    init { UIDevice.currentDevice.batteryMonitoringEnabled = true }
    actual fun getBatteryLevel() = (UIDevice.currentDevice.batteryLevel * 100).toInt()
    actual fun isCharging()      = UIDevice.currentDevice.batteryState == UIDeviceBatteryStateCharging
}
```

---

## Struktur Folder (Perubahan Minggu 8)

```
composeApp/src/
│
├── commonMain/kotlin/com/example/myprofile/
│   ├── App.kt                          ← Refactor: KoinContext + NetworkStatusIndicator
│   │
│   ├── di/
│   │   ├── AppModule.kt                ← NEW: commonModule + expect platformModule
│   │   └── KoinHelper.kt              ← NEW: initKoin() untuk iOS
│   │
│   ├── platform/
│   │   ├── DeviceInfo.kt              ← NEW: expect class
│   │   ├── NetworkMonitor.kt          ← NEW: expect class
│   │   └── BatteryInfo.kt             ← NEW: expect class (BONUS)
│   │
│   ├── navigation/
│   │   └── AppNavigation.kt           ← UPDATED: koinViewModel() (hapus manual factory)
│   │
│   └── screens/
│       └── SettingsScreen.kt          ← UPDATED: tampilkan DeviceInfo + BatteryInfo
│
├── androidMain/kotlin/com/example/myprofile/
│   ├── MyApplication.kt               ← NEW: startKoin + androidContext
│   ├── MainActivity.kt                ← UPDATED: App() tanpa parameter (Koin handle)
│   │
│   ├── di/
│   │   └── PlatformModule.android.kt  ← NEW: actual platformModule
│   │
│   └── platform/
│       ├── DeviceInfo.android.kt      ← NEW: actual (Build.MODEL, Build.VERSION)
│       ├── NetworkMonitor.android.kt  ← NEW: actual (ConnectivityManager + callbackFlow)
│       └── BatteryInfo.android.kt     ← NEW: actual (BatteryManager) [BONUS]
│
├── iosMain/kotlin/com/example/myprofile/
│   ├── MainViewController.kt          ← UPDATED: initKoin() di configure block
│   │
│   ├── di/
│   │   └── PlatformModule.ios.kt      ← NEW: actual platformModule
│   │
│   └── platform/
│       ├── DeviceInfo.ios.kt          ← NEW: actual (UIDevice)
│       ├── NetworkMonitor.ios.kt      ← NEW: actual stub
│       └── BatteryInfo.ios.kt         ← NEW: actual (UIDevice.batteryLevel) [BONUS]
│
└── jvmMain/kotlin/com/example/myprofile/
    ├── main.kt                         ← UPDATED: startKoin sebelum application {}
    │
    ├── di/
    │   └── PlatformModule.jvm.kt       ← NEW: actual platformModule
    │
    └── platform/
        ├── DeviceInfo.jvm.kt           ← NEW: actual (os.name)
        ├── NetworkMonitor.jvm.kt       ← NEW: actual stub
        └── BatteryInfo.jvm.kt          ← NEW: actual stub
```

---

## Koin Module Summary

| Komponen | Scope | Module |
|----------|-------|--------|
| `NotesDatabase` | `single` | commonModule |
| `Settings` | `single` | commonModule |
| `SettingsRepository` | `single` | commonModule |
| `NoteRepository` | `single` | commonModule |
| `NoteViewModel` | `viewModel` | commonModule |
| `SettingsViewModel` | `viewModel` | commonModule |
| `ProfileViewModel` | `viewModel` | commonModule |
| `DatabaseDriverFactory` | `single` | platformModule |
| `DeviceInfo` | `single` | platformModule |
| `NetworkMonitor` | `single` | platformModule |
| `BatteryInfo` | `single` | platformModule |

---

## expect/actual Summary per Platform

| Kelas | commonMain | androidMain | iosMain | jvmMain |
|-------|-----------|-------------|---------|---------|
| `DeviceInfo` | `expect` | `Build.*` | `UIDevice` | `System.getProperty` |
| `NetworkMonitor` | `expect` | `ConnectivityManager` + `callbackFlow` | stub `MutableStateFlow` | stub |
| `BatteryInfo` | `expect` | `BatteryManager` | `UIDevice.batteryLevel` | stub `-1` |
| `DatabaseDriverFactory` | `expect` | `AndroidSqliteDriver` | `NativeSqliteDriver` | `JdbcSqliteDriver` |
| `platformModule` | `expect val` | actual Android | actual iOS | actual JVM |

---

## Permissions (AndroidManifest.xml)

```xml
<!-- Dibutuhkan oleh NetworkMonitor -->
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
<uses-permission android:name="android.permission.INTERNET" />
```

Kedua permission ini tergolong **Normal Permissions** — granted otomatis saat install, tidak memerlukan runtime request.

---

## Dependencies Baru (Minggu 8)

```toml
# gradle/libs.versions.toml
koin = "4.0.0"
```

```kotlin
// build.gradle.kts — commonMain
implementation(libs.koin.core)
implementation(libs.koin.compose)
implementation(libs.koin.compose.viewmodel)

// androidMain
implementation(libs.koin.android)  // sudah include koin-core internals
```

---

## Cara Build & Menjalankan

### Android
```bash
./gradlew :composeApp:assembleDebug
```
Atau klik **Run** di Android Studio dengan target device/emulator.

> **Tip uji Network Indicator:** Aktifkan *Airplane Mode* di device/emulator → banner merah muncul otomatis. Matikan kembali → banner menghilang dengan animasi.

### Desktop (JVM)
```bash
./gradlew :composeApp:run
```

---

## Screenshot

### ⚙️ Settings Screen — Device Info & Battery
> Menampilkan nama perangkat, versi OS, versi app, tipe perangkat, dan status baterai (bonus).

![Settings Screen](screenshots/screen_settings_week8.png)

### 📡 Network Status Indicator — Offline
> Banner merah muncul di bagian atas layar saat tidak ada koneksi internet.

![Network Offline](screenshots/screen_network_offline.png)

### 📡 Network Status Indicator — Online
> Banner menghilang dengan animasi saat koneksi kembali.

![Network Online](screenshots/screen_notes.png)

---

## Video Demo (45 detik)

_(Tambahkan link YouTube / Google Drive di sini)_

Video menunjukkan:
1. App launch → Koin DI bekerja (tidak ada crash)
2. Settings Screen → Device Info (nama perangkat, OS, versi app, tipe)
3. Settings Screen → Battery Info (level baterai & status charging)
4. Main Screen → aktifkan Airplane Mode → banner "Tidak ada koneksi" muncul
5. Matikan Airplane Mode → banner menghilang dengan animasi

---

## Perubahan dari Minggu 7 → Minggu 8

| Aspek | Minggu 7 | Minggu 8 |
|-------|----------|----------|
| Dependency Injection | Manual wiring di `App.kt` | **Koin** — `koinViewModel()`, `koinInject()` |
| `App()` signature | `App(driverFactory: DatabaseDriverFactory)` | `App()` — Koin handle semua |
| Platform info | Tidak ada | `DeviceInfo` expect/actual |
| Network status | Tidak ada | `NetworkMonitor` expect/actual + animated UI |
| Battery info | Tidak ada | `BatteryInfo` expect/actual (bonus) |
| Settings Screen | Hanya tema & sort order | + Device info card + Battery card |
| Inisialisasi Android | `MainActivity` langsung buat `DatabaseDriverFactory` | `MyApplication` → `startKoin` |

---

## Checklist Pengumpulan

- [x] Koin DI Setup — semua dependencies di-inject melalui Koin
- [x] `expect/actual` — `DeviceInfo` (Android + iOS + JVM)
- [x] `expect/actual` — `NetworkMonitor` (Android + iOS + JVM)
- [x] `expect/actual` — `BatteryInfo` (Android + iOS + JVM) **[BONUS]**
- [x] Settings Screen menampilkan Device Info & Battery
- [x] Network Status Indicator di main screen dengan animasi
- [x] `platformModule` expect/actual per platform
- [x] `MyApplication` untuk Android Koin init
- [x] Permissions `ACCESS_NETWORK_STATE` di `AndroidManifest.xml`
- [ ] Push ke GitHub repository (branch: `week-8`)
- [ ] Screenshot Settings screen (device info + battery) & network indicator (on/off)
- [ ] Video demo 45 detik
