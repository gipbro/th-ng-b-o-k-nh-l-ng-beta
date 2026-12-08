name: Build APK

on: [push, workflow_dispatch]

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - name: Tạo project
        run: |
          mkdir -p app/src/main/java/com/example/dynamicisland

          cat > settings.gradle.kts << 'EOF_SETTINGS'
          pluginManagement {
              repositories {
                  google()
                  mavenCentral()
                  gradlePluginPortal()
              }
          }
          dependencyResolutionManagement {
              repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
              repositories {
                  google()
                  mavenCentral()
              }
          }
          rootProject.name = "DaoDong"
          include(":app")
          EOF_SETTINGS

          cat > build.gradle.kts << 'EOF_ROOT'
          plugins {
              id("com.android.application") version "8.5.2" apply false
              id("org.jetbrains.kotlin.android") version "1.9.24" apply false
          }
          EOF_ROOT

          cat > gradle.properties << 'EOF_PROPS'
          org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
          android.useAndroidX=true
          android.nonTransitiveRClass=true
          kotlin.code.style=official
          EOF_PROPS

          cat > app/build.gradle.kts << 'EOF_APP'
          plugins {
              id("com.android.application")
              id("org.jetbrains.kotlin.android")
          }

          android {
              namespace = "com.example.dynamicisland"
              compileSdk = 34

              defaultConfig {
                  applicationId = "com.example.dynamicisland"
                  minSdk = 30
                  targetSdk = 34
                  versionCode = 2
                  versionName = "1.1"
              }

              compileOptions {
                  sourceCompatibility = JavaVersion.VERSION_17
                  targetCompatibility = JavaVersion.VERSION_17
              }
              kotlinOptions {
                  jvmTarget = "17"
              }
          }

          dependencies {
              implementation("androidx.core:core-ktx:1.13.1")
          }
          EOF_APP

          cat > app/src/main/AndroidManifest.xml << 'EOF_MANIFEST'
          <?xml version="1.0" encoding="utf-8"?>
          <manifest xmlns:android="http://schemas.android.com/apk/res/android">

              <uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW"/>
              <uses-permission android:name="android.permission.FOREGROUND_SERVICE"/>
              <uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE"/>
              <uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>
              <uses-permission android:name="android.permission.QUERY_ALL_PACKAGES"/>

              <application
                  android:label="Đảo Động"
                  android:icon="@android:drawable/ic_dialog_info">

                  <activity
                      android:name=".MainActivity"
                      android:exported="true"
                      android:theme="@android:style/Theme.DeviceDefault.Light.NoActionBar">
                      <intent-filter>
                          <action android:name="android.intent.action.MAIN"/>
                          <category android:name="android.intent.category.LAUNCHER"/>
                      </intent-filter>
                  </activity>

                  <service
                      android:name=".IslandService"
                      android:exported="false"
                      android:foregroundServiceType="specialUse">
                      <property
                          android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
                          android:value="dynamic_island_overlay"/>
                  </service>

                  <service
                      android:name=".NotifListener"
                      android:exported="true"
                      android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE">
                      <intent-filter>
                          <action android:name="android.service.notification.NotificationListenerService"/>
                      </intent-filter>
                  </service>

              </application>
          </manifest>
          EOF_MANIFEST

          cat > app/src/main/java/com/example/dynamicisland/DynamicIsland.kt << 'EOF_KOTLIN'
          package com.example.dynamicisland

          import android.animation.ValueAnimator
          import android.app.Activity
          import android.app.Notification
          import android.app.NotificationChannel
          import android.app.NotificationManager
          import android.app.Service
          import android.content.BroadcastReceiver
          import android.content.ComponentName
          import android.content.Context
          import android.content.Intent
          import android.content.IntentFilter
          import android.graphics.Color
          import android.graphics.PixelFormat
          import android.graphics.Typeface
          import android.graphics.drawable.BitmapDrawable
          import android.graphics.drawable.Drawable
          import android.graphics.drawable.GradientDrawable
          import android.media.MediaMetadata
          import android.media.session.MediaController
          import android.media.session.MediaSessionManager
          import android.net.Uri
          import android.os.BatteryManager
          import android.os.Build
          import android.os.Bundle
          import android.os.Handler
          import android.os.Looper
          import android.provider.Settings
          import android.service.notification.NotificationListenerService
          import android.service.notification.StatusBarNotification
          import android.view.Gravity
          import android.view.View
          import android.view.WindowManager
          import android.view.animation.OvershootInterpolator
          import android.widget.Button
          import android.widget.ImageView
          import android.widget.LinearLayout
          import android.widget.TextView
          import android.widget.Toast
          import androidx.core.app.NotificationManagerCompat
          import androidx.core.content.ContextCompat

          // =====================================================================
          //  1. MÀN HÌNH CHÍNH (tiếng Việt): cấp quyền, bật và tắt đảo
          // =====================================================================
          class MainActivity : Activity() {

              private lateinit var trangThai: TextView

              private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

              private fun coQuyenVeDe() = Settings.canDrawOverlays(this)

              private fun coQuyenDocThongBao() =
                  NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)

              override fun onCreate(savedInstanceState: Bundle?) {
                  super.onCreate(savedInstanceState)

                  // Quyền hiện thông báo của chính app (Android 13 trở lên)
                  if (Build.VERSION.SDK_INT >= 33) {
                      requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
                  }

                  val khung = LinearLayout(this).apply {
                      orientation = LinearLayout.VERTICAL
                      setPadding(dp(24), dp(40), dp(24), dp(24))
                      fitsSystemWindows = true
                  }

                  val tieuDe = TextView(this).apply {
                      text = "Đảo Động"
                      textSize = 26f
                      setTypeface(null, Typeface.BOLD)
                      setTextColor(Color.BLACK)
                  }
                  val moTa = TextView(this).apply {
                      text = "Hiển thị pin, nhạc và tin nhắn trên đảo nổi ở đầu màn hình."
                      textSize = 14f
                      setTextColor(Color.DKGRAY)
                      setPadding(0, dp(6), 0, dp(20))
                  }
                  trangThai = TextView(this).apply {
                      textSize = 15f
                      setTextColor(Color.BLACK)
                      setPadding(0, 0, 0, dp(20))
                  }

                  fun nut(chu: String, hanhDong: () -> Unit) = Button(this).apply {
                      text = chu
                      isAllCaps = false
                      setOnClickListener { hanhDong() }
                  }

                  khung.addView(tieuDe)
                  khung.addView(moTa)
                  khung.addView(trangThai)

                  khung.addView(nut("1. Cấp quyền hiển thị trên ứng dụng khác") {
                      startActivity(
                          Intent(
                              Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                              Uri.parse("package:$packageName")
                          )
                      )
                  })

                  khung.addView(nut("2. Cấp quyền đọc thông báo") {
                      startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                  })

                  khung.addView(nut("3. Bật đảo động") {
                      if (!coQuyenVeDe() || !coQuyenDocThongBao()) {
                          Toast.makeText(this, "Chưa đủ quyền, hãy cấp quyền ở bước 1 và 2 trước", Toast.LENGTH_LONG).show()
                      } else {
                          ContextCompat.startForegroundService(this, Intent(this, IslandService::class.java))
                          Toast.makeText(this, "Đã bật đảo động", Toast.LENGTH_SHORT).show()
                      }
                  })

                  khung.addView(nut("Tắt đảo động") {
                      stopService(Intent(this, IslandService::class.java))
                      Toast.makeText(this, "Đã tắt đảo động", Toast.LENGTH_SHORT).show()
                  })

                  setContentView(khung)
              }

              override fun onResume() {
                  super.onResume()
                  val a = if (coQuyenVeDe()) "✅ Đã cấp" else "❌ Chưa cấp"
                  val b = if (coQuyenDocThongBao()) "✅ Đã cấp" else "❌ Chưa cấp"
                  trangThai.text = "Quyền hiển thị trên ứng dụng khác: $a\nQuyền đọc thông báo: $b"
              }
          }

          // =====================================================================
          //  2. SERVICE CHÍNH: VẼ ĐẢO + PIN + NHẠC
          // =====================================================================
          class IslandService : Service() {

              companion object {
                  var instance: IslandService? = null
              }

              private lateinit var wm: WindowManager
              private lateinit var root: LinearLayout
              private lateinit var icon: ImageView
              private lateinit var textCol: LinearLayout
              private lateinit var title: TextView
              private lateinit var sub: TextView
              private lateinit var lp: WindowManager.LayoutParams

              private val handler = Handler(Looper.getMainLooper())
              private var lastPkg: String? = null
              private var animator: ValueAnimator? = null
              private val daDangKy = HashSet<String>()
              private var boNhanPin: BroadcastReceiver? = null

              private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

              // ====== CẤU HÌNH NHANH (chỉnh ở đây) ======
              private val doTrongSuot = 0x66   // 0x00 = trong suốt hoàn toàn, 0xFF = đen đặc
              private val viTriY = 8           // khoảng cách từ mép trên màn hình (dp), chỉnh cho khớp camera
              private val rongThuGon = 110     // chiều rộng khi thu gọn (dp)
              private val caoThuGon = 30       // chiều cao khi thu gọn (dp)
              private val rongMoRong = 340     // chiều rộng khi mở rộng (dp)
              private val caoMoRong = 64       // chiều cao khi mở rộng (dp)
              private val thoiGianHien = 4000L // thời gian hiện thông báo (ms)

              private val thuGon = Runnable {
                  chayHieuUng(dp(rongThuGon), dp(caoThuGon))
                  hienChu(false)
              }

              override fun onBind(intent: Intent?) = null

              override fun onCreate() {
                  super.onCreate()
                  instance = this
                  startForeground(1, taoThongBaoChay())
                  wm = getSystemService(WINDOW_SERVICE) as WindowManager

                  // ---------- Giao diện ----------
                  root = LinearLayout(this).apply {
                      orientation = LinearLayout.HORIZONTAL
                      gravity = Gravity.CENTER_VERTICAL
                      setPadding(dp(10), 0, dp(14), 0)
                      background = GradientDrawable().apply {
                          setColor(Color.argb(doTrongSuot, 0, 0, 0))
                          cornerRadius = dp(40).toFloat()
                          setStroke(1, Color.argb(40, 255, 255, 255))
                      }
                  }
                  icon = ImageView(this).apply {
                      layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
                  }
                  textCol = LinearLayout(this).apply {
                      orientation = LinearLayout.VERTICAL
                      setPadding(dp(10), 0, 0, 0)
                  }
                  title = TextView(this).apply {
                      setTextColor(Color.WHITE)
                      textSize = 13f
                      maxLines = 1
                      setTypeface(null, Typeface.BOLD)
                  }
                  sub = TextView(this).apply {
                      setTextColor(Color.LTGRAY)
                      textSize = 11f
                      maxLines = 1
                  }
                  textCol.addView(title)
                  textCol.addView(sub)
                  root.addView(icon)
                  root.addView(textCol)
                  hienChu(false)

                  lp = WindowManager.LayoutParams(
                      dp(rongThuGon), dp(caoThuGon),
                      WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                              WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                              WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                              WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                      PixelFormat.TRANSLUCENT
                  ).apply {
                      gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                      y = dp(viTriY)
                      // Làm mờ nền phía sau (Android 12 trở lên, tuỳ máy có hỗ trợ hay không)
                      if (Build.VERSION.SDK_INT >= 31) {
                          flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                          blurBehindRadius = 40
                      }
                  }
                  wm.addView(root, lp)

                  // Bấm vào đảo thì mở app vừa báo
                  root.setOnClickListener {
                      val pkg = lastPkg ?: return@setOnClickListener
                      val i = packageManager.getLaunchIntentForPackage(pkg) ?: return@setOnClickListener
                      i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                      startActivity(i)
                  }

                  dangKyPin()
                  dangKyNhac()
              }

              // ---------- Hiển thị nội dung lên đảo ----------
              fun hien(tieuDe: String, noiDung: String, bieuTuong: Drawable?, pkg: String? = null, thoiGian: Long = thoiGianHien) {
                  handler.post {
                      lastPkg = pkg
                      title.text = tieuDe
                      sub.text = noiDung
                      icon.setImageDrawable(bieuTuong)
                      hienChu(true)
                      chayHieuUng(dp(rongMoRong), dp(caoMoRong))
                      handler.removeCallbacks(thuGon)
                      if (thoiGian > 0) handler.postDelayed(thuGon, thoiGian)
                  }
              }

              private fun hienChu(hien: Boolean) {
                  textCol.visibility = if (hien) View.VISIBLE else View.GONE
                  icon.visibility = if (hien) View.VISIBLE else View.GONE
              }

              private fun chayHieuUng(rongMoi: Int, caoMoi: Int) {
                  animator?.cancel()
                  val w0 = lp.width
                  val h0 = lp.height
                  animator = ValueAnimator.ofFloat(0f, 1f).apply {
                      duration = 350
                      interpolator = OvershootInterpolator(0.8f)
                      addUpdateListener {
                          val t = it.animatedValue as Float
                          lp.width = (w0 + (rongMoi - w0) * t).toInt()
                          lp.height = (h0 + (caoMoi - h0) * t).toInt()
                          runCatching { wm.updateViewLayout(root, lp) }
                      }
                      start()
                  }
              }

              // ---------- PIN ----------
              private fun dangKyPin() {
                  val boLoc = IntentFilter().apply {
                      addAction(Intent.ACTION_POWER_CONNECTED)
                      addAction(Intent.ACTION_POWER_DISCONNECTED)
                      addAction(Intent.ACTION_BATTERY_LOW)
                  }
                  boNhanPin = object : BroadcastReceiver() {
                      override fun onReceive(c: Context, i: Intent) {
                          val bm = getSystemService(BATTERY_SERVICE) as BatteryManager
                          val phanTram = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                          val msg = when (i.action) {
                              Intent.ACTION_POWER_CONNECTED -> "⚡ Đang sạc"
                              Intent.ACTION_POWER_DISCONNECTED -> "Đã rút sạc"
                              else -> "🪫 Pin yếu"
                          }
                          hien(msg, "Pin còn $phanTram%", getDrawable(android.R.drawable.ic_lock_idle_charging))
                      }
                  }
                  ContextCompat.registerReceiver(this, boNhanPin, boLoc, ContextCompat.RECEIVER_NOT_EXPORTED)
              }

              // ---------- NHẠC ----------
              private fun dangKyNhac() {
                  val msm = getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager
                  val cn = ComponentName(this, NotifListener::class.java)

                  val gan = { danhSach: List<MediaController>? ->
                      danhSach?.forEach { mc ->
                          if (daDangKy.add(mc.packageName)) {
                              mc.registerCallback(object : MediaController.Callback() {
                                  override fun onMetadataChanged(m: MediaMetadata?) {
                                      m ?: return
                                      val anh = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                                      hien(
                                          m.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Đang phát nhạc",
                                          m.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "",
                                          anh?.let { BitmapDrawable(resources, it) },
                                          mc.packageName,
                                          5000
                                      )
                                  }
                              })
                          }
                      }
                  }
                  try {
                      gan(msm.getActiveSessions(cn))
                      msm.addOnActiveSessionsChangedListener({ gan(it) }, cn)
                  } catch (e: SecurityException) {
                      // Chưa cấp quyền đọc thông báo, cấp xong hãy bật lại đảo
                  }
              }

              private fun taoThongBaoChay(): Notification {
                  val id = "dao_dong"
                  getSystemService(NotificationManager::class.java).createNotificationChannel(
                      NotificationChannel(id, "Đảo động", NotificationManager.IMPORTANCE_MIN)
                  )
                  return Notification.Builder(this, id)
                      .setSmallIcon(android.R.drawable.ic_dialog_info)
                      .setContentTitle("Đảo động đang chạy")
                      .build()
              }

              override fun onDestroy() {
                  animator?.cancel()
                  boNhanPin?.let { runCatching { unregisterReceiver(it) } }
                  runCatching { wm.removeView(root) }
                  instance = null
                  super.onDestroy()
              }
          }

          // =====================================================================
          //  3. ĐỌC THÔNG BÁO (TIN NHẮN)
          // =====================================================================
          class NotifListener : NotificationListenerService() {
              override fun onNotificationPosted(sbn: StatusBarNotification) {
                  if (sbn.packageName == packageName) return
                  val n = sbn.notification

                  // Bỏ qua thông báo tóm tắt nhóm và thông báo nhạc (nhạc xử lý ở IslandService)
                  if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
                  if (n.category == Notification.CATEGORY_TRANSPORT) return

                  val e = n.extras
                  val tieuDe = e.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: return
                  val noiDung = e.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
                  val bieuTuong = try {
                      packageManager.getApplicationIcon(sbn.packageName)
                  } catch (_: Exception) {
                      null
                  }

                  IslandService.instance?.hien(tieuDe, noiDung, bieuTuong, sbn.packageName)
              }
          }
          EOF_KOTLIN

      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: 17

      - uses: android-actions/setup-android@v3

      - uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: 8.7

      - name: Build APK
        run: gradle assembleDebug --stacktrace

      - uses: actions/upload-artifact@v4
        with:
          name: DaoDong-APK
          path: app/build/outputs/apk/debug/app-debug.apk