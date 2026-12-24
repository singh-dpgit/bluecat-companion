package com.companion.bluecat

import android.animation.ValueAnimator
import android.app.*
import android.content.*
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.view.*
import android.widget.TextView
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.core.app.NotificationCompat
import kotlin.math.abs

class PetOverlayService : Service() {

    companion object {
        const val CHANNEL_ID = "bluecat_overlay_channel"
        const val NOTIF_ID = 1001

        const val ACTION_TEST_WAKE = "com.companion.bluecat.TEST_WAKE"
        const val ACTION_TEST_BYE = "com.companion.bluecat.TEST_BYE"
        const val ACTION_TEST_SLEEP = "com.companion.bluecat.TEST_SLEEP"
        const val ACTION_VIDEO_STATE = "com.companion.bluecat.VIDEO_STATE"
        const val ACTION_RELOAD_PREFS = "com.companion.bluecat.RELOAD_PREFS"
        const val EXTRA_VIDEO_PLAYING = "video_playing"
    }

    private lateinit var windowManager: WindowManager
    private lateinit var petView: PetCanvasView
    private lateinit var petParams: WindowManager.LayoutParams

    private var miniBatteryView: MiniBatteryPetView? = null
    private var miniBatteryParams: WindowManager.LayoutParams? = null

    private val handler = Handler(Looper.getMainLooper())
    private var screenW = 1080
    private var screenH = 2400
    private var activeAnimator: ValueAnimator? = null
    private var lastTapMs = 0L
    private var tapStep = 0
    private var homeX = 0
    private var homeY = 0
    private var isAwayForVideo = false
    private var isStarMode = false
    private var starView: TextView? = null
    private var starParams: WindowManager.LayoutParams? = null
    private var byeWalkRunnable: Runnable? = null

    private val sysReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            eventReceiver.onReceive(context, intent)
        }
    }

    private val eventReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> onPhoneWakeUp()
                Intent.ACTION_SCREEN_OFF -> onPhoneSleep()
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, 100)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                    val pct = (level * 100f / scale.coerceAtLeast(1)).toInt()
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL
                    miniBatteryView?.batteryPercent = pct
                    miniBatteryView?.isCharging = charging
                    petView.lowBatteryMode = (pct <= 20)
                }
                ACTION_VIDEO_STATE -> {
                    val playing = intent.getBooleanExtra(EXTRA_VIDEO_PLAYING, false)
                    if (playing) startByeWalkOff() else startWalkBackIn()
                }
                ACTION_TEST_WAKE -> onPhoneWakeUp()
                ACTION_TEST_BYE -> startByeWalkOff()
                ACTION_TEST_SLEEP -> enterBedSleep()
                ACTION_RELOAD_PREFS -> applyPreferences()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        createNotificationChannel()
        startForeground(NOTIF_ID, buildNotification())
        PetPreferences.setRunning(this, true)

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        updateScreenSize()

        setupMainPet()
        setupStarView()
                registerReceivers()
        applyPreferences()

        // Always start sleeping -> immediately wake up nicely on service launch
        enterBedSleep()
        handler.postDelayed({ onPhoneWakeUp() }, 650L)
    }

    private fun updateScreenSize() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            screenW = bounds.width()
            screenH = bounds.height()
        } else {
            @Suppress("DEPRECATION")
            val dm = resources.displayMetrics
            screenW = dm.widthPixels
            screenH = dm.heightPixels
        }
    }

    private fun setupMainPet() {
        val density = resources.displayMetrics.density
        val sizePx = (136f * density * PetPreferences.getScale(this)).toInt()

        petView = PetCanvasView(this)
        petParams = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenW - sizePx - (12 * density).toInt()
            y = (screenH * 0.62f).toInt()
        }

        var dX = 0f
        var dY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        var longPressed = false
        val longPressRunnable = Runnable {
            if (!moved && !isStarMode) {
                longPressed = true
                shrinkToStar()
            }
        }

        petView.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    activeAnimator?.cancel()
                    dX = event.rawX
                    dY = event.rawY
                    startX = petParams.x
                    startY = petParams.y
                    moved = false
                    longPressed = false
                    handler.postDelayed(longPressRunnable, 550L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val mx = (event.rawX - dX).toInt()
                    val my = (event.rawY - dY).toInt()
                    if (abs(mx) > 10 || abs(my) > 10) {
                        moved = true
                        handler.removeCallbacks(longPressRunnable)
                    }
                    petParams.x = (startX + mx).coerceIn(-petParams.width / 4, screenW - (petParams.width * 3 / 4))
                    petParams.y = (startY + my).coerceIn(60, screenH - petParams.height - 80)
                    windowManager.updateViewLayout(petView, petParams)
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPressRunnable)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    handler.removeCallbacks(longPressRunnable)
                    if (longPressed) {
                        true
                    } else if (!moved) {
                        val now = SystemClock.uptimeMillis()
                        if (now - lastTapMs < 320L) {
                            // Double tap: open Google Gemini app!
                            openGeminiApp()
                        } else {
                            // Single-tap 6-step fun loop:
                            // 1) Wish -> 2) Dance -> 3) Heart -> 4) Moonwalk -> 5) Disappear & Peek other side -> 6) Walk back & "bas kar"!
                            runNextTapAction()
                        }
                        lastTapMs = now
                    } else {
                        snapToNearestEdge()
                    }
                    true
                }
                else -> false
            }
        }

        windowManager.addView(petView, petParams)
    }

    private fun setupStarView() {
        val d = resources.displayMetrics.density
        val sz = (36f * d).toInt()
        val star = TextView(this).apply {
            text = "★"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            visibility = View.GONE
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(215, 0, 149, 217))
                setStroke((2f * d).toInt(), Color.parseColor("#FFD23F"))
            }
        }
        val params = WindowManager.LayoutParams(
            sz, sz,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenW - sz - (10 * d).toInt()
            y = (screenH * 0.62f).toInt()
        }

        var dx = 0f; var dy = 0f; var sx = 0; var sy = 0; var moved = false; var expanded = false
        val expandRunnable = Runnable {
            if (!moved && isStarMode) {
                expanded = true
                expandFromStar()
            }
        }

        star.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    dx = event.rawX; dy = event.rawY; sx = params.x; sy = params.y
                    moved = false; expanded = false
                    handler.postDelayed(expandRunnable, 550L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val mx = (event.rawX - dx).toInt()
                    val my = (event.rawY - dy).toInt()
                    if (abs(mx) > 10 || abs(my) > 10) {
                        moved = true
                        handler.removeCallbacks(expandRunnable)
                    }
                    params.x = (sx + mx).coerceIn(0, screenW - sz)
                    params.y = (sy + my).coerceIn(60, screenH - sz - 60)
                    windowManager.updateViewLayout(star, params)
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(expandRunnable)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    handler.removeCallbacks(expandRunnable)
                    if (!expanded && moved) {
                        val margin = (8f * d).toInt()
                        params.x = if (params.x + sz / 2 < screenW / 2) margin else screenW - sz - margin
                        windowManager.updateViewLayout(star, params)
                    }
                    true
                }
                else -> false
            }
        }

        starView = star
        starParams = params
        windowManager.addView(star, params)
    }

    private fun shrinkToStar() {
        val star = starView ?: return
        val sp = starParams ?: return
        isStarMode = true
        activeAnimator?.cancel()
        handler.removeCallbacks(idleRunnable)
        byeWalkRunnable?.let { handler.removeCallbacks(it) }

        // Place the little star right where BlueCat's center was!
        sp.x = (petParams.x + petParams.width / 2 - sp.width / 2).coerceIn(0, screenW - sp.width)
        sp.y = (petParams.y + petParams.height / 2 - sp.height / 2).coerceIn(60, screenH - sp.height - 60)
        petView.visibility = View.GONE
        star.visibility = View.VISIBLE
        windowManager.updateViewLayout(star, sp)
    }

    private fun expandFromStar() {
        val star = starView ?: return
        val sp = starParams ?: return
        isStarMode = false
        isAwayForVideo = false

        // Pop BlueCat right back out of the Star at the Star's current position!
        petParams.x = (sp.x + sp.width / 2 - petParams.width / 2).coerceIn(0, (screenW - petParams.width).coerceAtLeast(0))
        petParams.y = (sp.y + sp.height / 2 - petParams.height / 2).coerceIn(60, (screenH - petParams.height - 60).coerceAtLeast(60))
        star.visibility = View.GONE
        petView.customBubbleText = null
        petView.visibility = View.VISIBLE
        petView.state = PetState.WAVING_HI
        windowManager.updateViewLayout(petView, petParams)
        handler.postDelayed(idleRunnable, 2400L)
    }

    private fun setupMiniBatteryPet() {
        val density = resources.displayMetrics.density
        val mw = (68 * density).toInt()
        val mh = (42 * density).toInt()
        val view = MiniBatteryPetView(this)
        val params = WindowManager.LayoutParams(
            mw,
            mh,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = (10 * density).toInt()
            y = (34 * density).toInt() // Right beneath the Pixel battery icon corner
        }
        miniBatteryView = view
        miniBatteryParams = params
        windowManager.addView(view, params)
    }

    private fun registerReceivers() {
        val sysFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        val appFilter = IntentFilter().apply {
            addAction(ACTION_VIDEO_STATE)
            addAction(ACTION_TEST_WAKE)
            addAction(ACTION_TEST_BYE)
            addAction(ACTION_TEST_SLEEP)
            addAction(ACTION_RELOAD_PREFS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(sysReceiver, sysFilter, RECEIVER_EXPORTED)
            registerReceiver(eventReceiver, appFilter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(sysReceiver, sysFilter)
            registerReceiver(eventReceiver, appFilter)
        }
    }

    private val idleRunnable = Runnable {
        if (petView.state != PetState.HIDDEN_FOR_VIDEO &&
            petView.state != PetState.WALKING_OFF &&
            petView.state != PetState.SLEEPING_ON_BED
        ) {
            petView.state = PetState.IDLE_WATCH
            PetPreferences.saveLastState(this, PetState.IDLE_WATCH)
        }
    }

    private fun onPhoneWakeUp() {
        if (isStarMode) return
        handler.removeCallbacks(idleRunnable)
        activeAnimator?.cancel()
        petView.visibility = View.VISIBLE
        // Put gently on screen edge if previously hidden
        if (petParams.x < -petParams.width / 2 || petParams.x > screenW - petParams.width / 2) {
            petParams.x = screenW - petParams.width - 16
            windowManager.updateViewLayout(petView, petParams)
        }
        petView.customBubbleText = null
        isAwayForVideo = false
        petView.state = PetState.WAKING_ON_BED
        PetPreferences.saveLastState(this, PetState.WAKING_ON_BED)
        handler.postDelayed(idleRunnable, 3200L)
    }

    private fun onPhoneSleep() {
        handler.removeCallbacks(idleRunnable)
        activeAnimator?.cancel()
        enterBedSleep()
    }

    private fun runNextTapAction() {
        handler.removeCallbacks(idleRunnable)
        activeAnimator?.cancel()
        petView.customBubbleText = null
        val step = tapStep % 6
        tapStep = (tapStep + 1) % 6

        when (step) {
            0 -> {
                // Step 1: Wish (greeting wave!)
                petView.state = PetState.WAVING_HI
                handler.postDelayed(idleRunnable, 2600L)
            }
            1 -> {
                // Step 2: Dance!
                petView.state = PetState.DANCING
                handler.postDelayed(idleRunnable, 2800L)
            }
            2 -> {
                // Step 3: Show Heart!
                petView.state = PetState.HEART_SHOW
                handler.postDelayed(idleRunnable, 2800L)
            }
            3 -> {
                // Step 4: Moonwalk with little feet!
                val startX = petParams.x
                val onRight = (startX + petParams.width / 2) >= screenW / 2
                val slideDist = (130f * resources.displayMetrics.density).toInt()
                val midX = if (onRight) (startX - slideDist).coerceAtLeast(10) else (startX + slideDist).coerceAtMost(screenW - petParams.width - 10)
                // Moonwalk faces opposite of travel direction!
                petView.facingRight = onRight
                petView.state = PetState.MOONWALK
                activeAnimator = ValueAnimator.ofInt(startX, midX, startX).apply {
                    duration = 2600L
                    interpolator = AccelerateDecelerateInterpolator()
                    addUpdateListener { va ->
                        petParams.x = va.animatedValue as Int
                        if (petView.isAttachedToWindow) windowManager.updateViewLayout(petView, petParams)
                    }
                    addListener(object : android.animation.AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: android.animation.Animator) {
                            petView.facingRight = !onRight
                            if (petView.state == PetState.MOONWALK) petView.state = PetState.IDLE_WATCH
                        }
                    })
                    start()
                }
            }
            4 -> {
                // Step 5: Disappear from current corner & sneakily peek from the OPPOSITE side!
                homeX = petParams.x
                homeY = petParams.y
                val onRight = (petParams.x + petParams.width / 2) >= screenW / 2
                val exitX = if (onRight) screenW + 40 else -petParams.width - 40
                val peekX = if (onRight) -(petParams.width * 0.42f).toInt() else screenW - (petParams.width * 0.58f).toInt()

                petView.facingRight = onRight
                petView.state = PetState.WALKING_OFF
                activeAnimator = ValueAnimator.ofInt(petParams.x, exitX).apply {
                    duration = 950L
                    interpolator = AccelerateDecelerateInterpolator()
                    addUpdateListener { va ->
                        petParams.x = va.animatedValue as Int
                        if (petView.isAttachedToWindow) windowManager.updateViewLayout(petView, petParams)
                    }
                    addListener(object : android.animation.AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: android.animation.Animator) {
                            petParams.x = if (onRight) -petParams.width - 20 else screenW + 20
                            petView.facingRight = onRight
                            petView.state = PetState.PEEKING
                            windowManager.updateViewLayout(petView, petParams)
                            activeAnimator = ValueAnimator.ofInt(petParams.x, peekX).apply {
                                duration = 700L
                                interpolator = AccelerateDecelerateInterpolator()
                                addUpdateListener { va2 ->
                                    petParams.x = va2.animatedValue as Int
                                    if (petView.isAttachedToWindow) windowManager.updateViewLayout(petView, petParams)
                                }
                                start()
                            }
                        }
                    })
                    start()
                }
            }
            5 -> {
                // Step 6: Walk back to home spot & playfully say "bas kar"!
                val targetX = homeX.coerceIn(0, (screenW - petParams.width).coerceAtLeast(0))
                petView.facingRight = targetX >= petParams.x
                petView.state = PetState.WALKING_IN
                activeAnimator = ValueAnimator.ofInt(petParams.x, targetX).apply {
                    duration = 1350L
                    interpolator = AccelerateDecelerateInterpolator()
                    addUpdateListener { va ->
                        petParams.x = va.animatedValue as Int
                        if (petView.isAttachedToWindow) windowManager.updateViewLayout(petView, petParams)
                    }
                    addListener(object : android.animation.AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: android.animation.Animator) {
                            petView.facingRight = targetX < screenW / 2
                            petView.customBubbleText = "bas kar"
                            petView.state = PetState.IDLE_WATCH
                            handler.postDelayed({
                                if (petView.customBubbleText == "bas kar") petView.customBubbleText = null
                            }, 2800L)
                        }
                    })
                    start()
                }
            }
        }
    }

    private fun openGeminiApp() {
        petView.customBubbleText = "Opening ChatGPT!"
        petView.state = PetState.WAVING_HI
        handler.postDelayed({
            petView.customBubbleText = null
            if (petView.state == PetState.WAVING_HI) petView.state = PetState.IDLE_WATCH
        }, 1600L)
        try {
            val geminiIntent = packageManager.getLaunchIntentForPackage("com.openai.chatgpt")
            if (geminiIntent != null) {
                geminiIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(geminiIntent)
            } else {
                val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://chatgpt.com")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(webIntent)
            }
        } catch (_: Exception) {
        }
    }

    private fun enterBedSleep() {
        handler.removeCallbacks(idleRunnable)
        activeAnimator?.cancel()
        isStarMode = false
        isAwayForVideo = false
        starView?.visibility = View.GONE
        petView.visibility = View.VISIBLE
        petView.state = PetState.SLEEPING_ON_BED
        PetPreferences.saveLastState(this, PetState.SLEEPING_ON_BED)
    }

    private fun startByeWalkOff() {
        if (isAwayForVideo || isStarMode) return
        isAwayForVideo = true
        handler.removeCallbacks(idleRunnable)
        byeWalkRunnable?.let { handler.removeCallbacks(it) }
        activeAnimator?.cancel()

        // Step 1: Wave Bye-Bye cutely
        petView.customBubbleText = null
        petView.facingRight = true
        petView.state = PetState.WAVING_BYE

        // Step 2: Walk smoothly off edge
        val run = Runnable {
            if (!isAwayForVideo) return@Runnable
            val onRightHalf = (petParams.x + petParams.width / 2) >= screenW / 2
            val targetX = if (onRightHalf) screenW + 40 else -petParams.width - 40
            petView.facingRight = onRightHalf
            petView.state = PetState.WALKING_OFF

            val startX = petParams.x
            activeAnimator = ValueAnimator.ofInt(startX, targetX).apply {
                duration = 1600L
                interpolator = AccelerateDecelerateInterpolator()
                addUpdateListener { va ->
                    petParams.x = va.animatedValue as Int
                    if (petView.isAttachedToWindow) {
                        windowManager.updateViewLayout(petView, petParams)
                    }
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        if (isAwayForVideo) {
                            petView.state = PetState.HIDDEN_FOR_VIDEO
                            petView.visibility = View.GONE
                        }
                    }
                })
                start()
            }
        }
        byeWalkRunnable = run
        handler.postDelayed(run, 1000L)
    }

    private fun startWalkBackIn() {
        if (!isAwayForVideo || isStarMode) return
        isAwayForVideo = false
        byeWalkRunnable?.let { handler.removeCallbacks(it) }
        handler.removeCallbacks(idleRunnable)
        activeAnimator?.cancel()

        val density = resources.displayMetrics.density
        val targetX = screenW - petParams.width - (12 * density).toInt()
        if (petView.visibility != View.VISIBLE) {
            petParams.x = screenW + 20
            petView.visibility = View.VISIBLE
            windowManager.updateViewLayout(petView, petParams)
        }
        petView.customBubbleText = null
        petView.facingRight = targetX >= petParams.x
        petView.state = PetState.WALKING_IN

        activeAnimator = ValueAnimator.ofInt(petParams.x, targetX).apply {
            duration = 1300L
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { va ->
                petParams.x = va.animatedValue as Int
                if (petView.isAttachedToWindow) {
                    windowManager.updateViewLayout(petView, petParams)
                }
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    if (!isAwayForVideo) {
                        petView.facingRight = false
                        petView.state = PetState.WAVING_HI
                        handler.postDelayed(idleRunnable, 2000L)
                    }
                }
            })
            start()
        }
    }

    private fun snapToNearestEdge() {
        val density = resources.displayMetrics.density
        val margin = (10 * density).toInt()
        val center = petParams.x + petParams.width / 2
        val targetX = if (center < screenW / 2) margin else screenW - petParams.width - margin
        petView.facingRight = center < screenW / 2
        activeAnimator?.cancel()
        activeAnimator = ValueAnimator.ofInt(petParams.x, targetX).apply {
            duration = 260L
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { va ->
                petParams.x = va.animatedValue as Int
                if (petView.isAttachedToWindow) {
                    windowManager.updateViewLayout(petView, petParams)
                }
            }
            start()
        }
    }

    private fun applyPreferences() {
        val density = resources.displayMetrics.density
        val sizePx = (136f * density * PetPreferences.getScale(this)).toInt()
        petParams.width = sizePx
        petParams.height = sizePx
        petView.showBubbles = PetPreferences.isBubblesEnabled(this)
        if (petView.isAttachedToWindow) {
            windowManager.updateViewLayout(petView, petParams)
        }
        miniBatteryView?.visibility = View.GONE
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateScreenSize()
        // Clamp pet cleanly on rotation
        petParams.x = petParams.x.coerceIn(0, (screenW - petParams.width).coerceAtLeast(0))
        petParams.y = petParams.y.coerceIn(60, (screenH - petParams.height - 60).coerceAtLeast(60))
        if (petView.isAttachedToWindow) {
            windowManager.updateViewLayout(petView, petParams)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "BlueCat Companion",
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("BlueCat Companion active")
            .setContentText("Tap to customize size, battery pet & sleep mode")
            .setContentIntent(openApp)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        PetPreferences.setRunning(this, false)
        activeAnimator?.cancel()
        handler.removeCallbacksAndMessages(null)
        runCatching { unregisterReceiver(eventReceiver) }
        runCatching { unregisterReceiver(sysReceiver) }
        runCatching { if (::petView.isInitialized && petView.isAttachedToWindow) windowManager.removeView(petView) }
        runCatching { miniBatteryView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) } }
        runCatching { starView?.let { if (it.isAttachedToWindow) windowManager.removeView(it) } }
        super.onDestroy()
    }
}
