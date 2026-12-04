package com.liam.lgremote

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())

    private lateinit var tabBar: View
    private lateinit var tabViews: List<TextView>
    private lateinit var statusView: TextView
    private lateinit var remotePage: View
    private lateinit var pointerPage: View
    private lateinit var setupPage: View
    private lateinit var scanList: LinearLayout
    private lateinit var scanStatus: TextView
    private lateinit var ipEdit: EditText
    private lateinit var tvText: EditText

    private val appViews = HashMap<String, Pair<ImageView, TextView>>()
    private val localIcons = HashSet<String>()
    private var current = 0
    private var forceSetup = false
    private var scanning = false

    // ------------------------------------------------------------ small UI helpers

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun dpf(v: Float) = v * resources.displayMetrics.density
    private fun col(hex: String) = Color.parseColor(hex)
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    private fun buzz(v: View) {
        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    private fun rr(color: Int, radius: Float = 10f) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dpf(radius)
    }

    private fun ripple(color: Int, radius: Float = 10f) =
        RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), rr(color, radius), null)

    private fun tv(t: String, size: Float = 15f, color: Int = Color.WHITE) = TextView(this).apply {
        text = t
        textSize = size
        setTextColor(color)
    }

    private fun darkBtn(label: String, size: Float = 15f, bg: String = "#3A3A3A") = Button(this).apply {
        text = label
        isAllCaps = false
        setTextColor(Color.WHITE)
        textSize = size
        stateListAnimator = null
        minHeight = 0
        minimumHeight = 0
        minWidth = 0
        minimumWidth = 0
        setPadding(0, 0, 0, 0)
        background = ripple(col(bg))
    }

    private fun act(label: String, size: Float = 15f, bg: String = "#3A3A3A", action: () -> Unit): Button =
        darkBtn(label, size, bg).also { b ->
            b.setOnClickListener {
                buzz(it)
                action()
            }
        }

    /** Sends a remote button. With [repeat], holding the button keeps pressing it. */
    private fun bindKey(v: View, name: String, repeat: Boolean) {
        if (!repeat) {
            v.setOnClickListener {
                buzz(it)
                TvClient.button(name)
            }
            return
        }
        val again = object : Runnable {
            override fun run() {
                TvClient.button(name)
                handler.postDelayed(this, 110)
            }
        }
        v.setOnTouchListener { view, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    buzz(view)
                    TvClient.button(name)
                    handler.postDelayed(again, 400)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> handler.removeCallbacks(again)
            }
            false
        }
    }

    private fun key(label: String, name: String, size: Float = 15f, repeat: Boolean = false): Button {
        val b = darkBtn(label, size)
        bindKey(b, name, repeat)
        return b
    }

    private fun iconKey(kind: Int, name: String, desc: String, repeat: Boolean = false): View =
        IconButton(this, kind, col("#3A3A3A")).apply {
            contentDescription = desc
            bindKey(this, name, repeat)
        }

    private fun colourBtn(hex: String, name: String, desc: String): View = View(this).apply {
        background = ripple(col(hex))
        contentDescription = desc
        bindKey(this, name, false)
    }

    private fun appBtn(kind: String, mono: String, monoBg: String, monoFg: String, desc: String): View {
        val f = FrameLayout(this)
        f.background = ripple(col("#3A3A3A"))
        f.contentDescription = desc
        val tile = TextView(this).apply {
            text = mono
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(col(monoFg))
            gravity = Gravity.CENTER
            background = rr(col(monoBg), 8f)
        }
        f.addView(tile, FrameLayout.LayoutParams(dp(38), dp(38), Gravity.CENTER))
        val img = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            visibility = View.GONE
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }
        f.addView(img, FrameLayout.LayoutParams(MATCH, MATCH))
        appViews[kind] = Pair(img, tile)
        // Optional: drop icon_iplayer.png, icon_emby.png, icon_netflix.png into res/drawable to use your own artwork.
        val resId = resources.getIdentifier("icon_$kind", "drawable", packageName)
        if (resId != 0) {
            img.setImageResource(resId)
            img.visibility = View.VISIBLE
            tile.visibility = View.GONE
            localIcons.add(kind)
        }
        f.setOnClickListener {
            buzz(it)
            if (!TvClient.launchApp(kind)) {
                toast(if (TvClient.state == TvState.CONNECTED) "That app wasn't found on the TV" else "Not connected yet")
            }
        }
        return f
    }

    private fun cellLp() = LinearLayout.LayoutParams(0, MATCH, 1f).apply { setMargins(dp(5), 0, dp(5), 0) }

    /** One row of buttons. [weight] decides how much of the screen height the row takes. */
    private fun row(weight: Float, vararg cells: View) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        for (c in cells) addView(c, cellLp())
        layoutParams = LinearLayout.LayoutParams(MATCH, 0, weight).apply { setMargins(0, dp(4), 0, dp(4)) }
    }

    private fun rowFixed(heightDp: Int, vararg cells: View) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        for (c in cells) addView(c, cellLp())
        layoutParams = LinearLayout.LayoutParams(MATCH, dp(heightDp)).apply { setMargins(0, dp(4), 0, dp(4)) }
    }

    private fun rocker(vararg buttons: View) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        for (b in buttons) {
            addView(b, LinearLayout.LayoutParams(MATCH, 0, 1f).apply { setMargins(0, dp(4), 0, dp(4)) })
        }
    }

    // ------------------------------------------------------------ lifecycle

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TvClient.setup(this)
        setContentView(buildUi())
        // Lets the "LG Remote is ready" notification show. The connection still works without it.
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        }
    }

    @Suppress("DEPRECATION")
    private fun versionName(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
    } catch (e: Exception) {
        "?"
    }

    /** Starts the foreground service that keeps the TV connection alive while the screen is off. */
    private fun ensureService() {
        if (TvClient.hasTv()) KeepAliveService.start(this)
    }

    override fun onStart() {
        super.onStart()
        TvClient.onChange = { refresh() }
        TvClient.onNotice = { toast(it) }
        ensureService()
        TvClient.start()
        refresh()
    }

    override fun onStop() {
        TvClient.onChange = null
        TvClient.onNotice = null
        // With the service running, keep the connection open; otherwise behave as before.
        if (KeepAliveService.active) TvClient.uiPaused() else TvClient.stop()
        handler.removeCallbacksAndMessages(null)
        super.onStop()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (forceSetup) {
            forceSetup = false
            showPages()
        } else {
            super.onBackPressed()
        }
    }

    // ------------------------------------------------------------ layout

    private fun buildUi(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(col("#262626"))
            setPadding(dp(12), dp(8), dp(12), dp(10))
        }

        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        tabViews = listOf("Remote", "Pointer").mapIndexed { i, n ->
            TextView(this).apply {
                text = n
                textSize = 15f
                gravity = Gravity.CENTER
                setPadding(0, dp(12), 0, dp(12))
                setOnClickListener {
                    current = i
                    showPages()
                }
            }
        }
        for (t in tabViews) bar.addView(t, LinearLayout.LayoutParams(0, WRAP, 1f).apply { setMargins(dp(2), 0, dp(2), 0) })
        tabBar = bar
        root.addView(bar, MATCH, WRAP)

        statusView = TextView(this).apply {
            textSize = 12f
            setTextColor(col("#CFCFCF"))
            gravity = Gravity.END
            setPadding(dp(8), dp(4), dp(8), dp(8))
            setOnClickListener { if (TvClient.recording) finishRecording() else showMenu() }
        }
        root.addView(statusView, 0, LinearLayout.LayoutParams(MATCH, WRAP))

        remotePage = remotePage()
        pointerPage = pointerPage()
        setupPage = setupPage()
        val frame = FrameLayout(this)
        for (p in listOf(remotePage, pointerPage, setupPage)) frame.addView(p, FrameLayout.LayoutParams(MATCH, MATCH))
        root.addView(frame, LinearLayout.LayoutParams(MATCH, 0, 1f))
        return root
    }

    private fun remotePage(): View {
        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val power = IconButton(this, IconButton.POWER, col("#8C2A2A")).apply {
            contentDescription = "Power"
            setOnClickListener {
                buzz(it)
                val hint = TvClient.power()
                if (hint.isNotEmpty()) toast(hint)
            }
        }
        val tvBtn = IconButton(this, IconButton.ANTENNA, col("#3A3A3A")).apply {
            contentDescription = "TV"
            setOnClickListener {
                buzz(it)
                TvClient.launch("com.webos.app.livetv")
            }
        }
        val hpBtn = IconButton(this, IconButton.HEADPHONES, col("#3A3A3A")).apply {
            contentDescription = "Headphones"
            setOnClickListener {
                buzz(it)
                toast(TvClient.runHeadphones())
            }
        }
        page.addView(
            row(
                1f, power, tvBtn,
                act("Input") { chooseInput() },
                hpBtn,
                iconKey(IconButton.SETTINGS, "MENU", "Settings")
            )
        )

        for (digits in listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))) {
            page.addView(row(0.9f, *digits.map { key(it, it, 20f) }.toTypedArray()))
        }
        page.addView(row(0.9f, key("Subs", "CC"), key("0", "0", 20f), key("Info", "INFO")))

        page.addView(
            row(
                1f,
                appBtn("iplayer", "iP", "#F54997", "#1E1E1E", "BBC iPlayer"),
                appBtn("emby", "E", "#52B54B", "#1E1E1E", "Emby"),
                appBtn("netflix", "N", "#E50914", "#FFFFFF", "Netflix")
            )
        )

        page.addView(
            row(
                0.6f,
                colourBtn("#E53935", "RED", "Red"),
                colourBtn("#66BB6A", "GREEN", "Green"),
                colourBtn("#FDD835", "YELLOW", "Yellow"),
                colourBtn("#1E3FA8", "BLUE", "Blue")
            )
        )

        val volume = rocker(
            iconKey(IconButton.VOL_UP, "VOLUMEUP", "Volume up", repeat = true),
            iconKey(IconButton.MUTE, "MUTE", "Mute"),
            iconKey(IconButton.VOL_DOWN, "VOLUMEDOWN", "Volume down", repeat = true)
        )
        val dpad = DpadView(this).apply { onKey = { name -> TvClient.button(name) } }
        val channel = rocker(
            key("Ch +", "CHANNELUP", repeat = true),
            key("Ch -", "CHANNELDOWN", repeat = true)
        )
        val zone = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(volume, LinearLayout.LayoutParams(0, MATCH, 1f).apply { setMargins(dp(5), 0, dp(5), 0) })
            addView(dpad, LinearLayout.LayoutParams(0, MATCH, 3.3f))
            addView(channel, LinearLayout.LayoutParams(0, MATCH, 1f).apply { setMargins(dp(5), 0, dp(5), 0) })
            layoutParams = LinearLayout.LayoutParams(MATCH, 0, 4.4f).apply { setMargins(0, dp(4), 0, dp(4)) }
        }
        page.addView(zone)

        page.addView(row(1f, key("Back", "BACK"), key("Home", "HOME"), key("Guide", "GUIDE"), key("Exit", "EXIT")))

        page.addView(
            row(
                1f,
                iconKey(IconButton.REW, "REWIND", "Rewind"),
                iconKey(IconButton.PLAY, "PLAY", "Play"),
                iconKey(IconButton.PAUSE, "PAUSE", "Pause"),
                iconKey(IconButton.STOP, "STOP", "Stop"),
                iconKey(IconButton.FF, "FASTFORWARD", "Fast forward")
            )
        )
        return page
    }

    private fun pointerPage(): View {
        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val pad = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(TouchpadView(context), LinearLayout.LayoutParams(0, MATCH, 1f).apply { setMargins(dp(5), 0, 0, 0) })
            addView(ScrollStrip(context), LinearLayout.LayoutParams(dp(48), MATCH).apply { setMargins(dp(8), 0, dp(5), 0) })
            layoutParams = LinearLayout.LayoutParams(MATCH, 0, 1f).apply { setMargins(0, dp(4), 0, dp(4)) }
        }
        page.addView(pad)
        tvText = EditText(this).apply {
            hint = "Type here. Enter sends it to the TV"
            setHintTextColor(col("#808080"))
            setTextColor(Color.WHITE)
            textSize = 18f
            setSingleLine()
            imeOptions = EditorInfo.IME_ACTION_SEND
            background = rr(col("#1E1E1E"))
            setPadding(dp(12), dp(10), dp(12), dp(10))
            visibility = View.GONE
            setOnEditorActionListener { _, _, _ ->
                TvClient.sendText(text.toString())
                setText("")
                true
            }
            setOnKeyListener { _, code, ev ->
                if (code == KeyEvent.KEYCODE_DEL && ev.action == KeyEvent.ACTION_DOWN && text.isEmpty()) {
                    TvClient.backspace()
                    true
                } else {
                    false
                }
            }
        }
        page.addView(tvText, LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(dp(5), dp(4), dp(5), dp(4)) })
        val kbBtn = IconButton(this, IconButton.KEYBOARD, col("#3A3A3A")).apply {
            contentDescription = "Keyboard"
            setOnClickListener {
                buzz(it)
                toggleTvKeyboard()
            }
        }
        page.addView(rowFixed(56, kbBtn, key("Back", "BACK", 16f)))
        page.addView(
            rowFixed(
                48,
                key("Home", "HOME"),
                iconKey(IconButton.VOL_DOWN, "VOLUMEDOWN", "Volume down", repeat = true),
                iconKey(IconButton.MUTE, "MUTE", "Mute"),
                iconKey(IconButton.VOL_UP, "VOLUMEUP", "Volume up", repeat = true)
            )
        )
        return page
    }

    private fun setupPage(): View {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(16), dp(8), dp(16))
        }
        c.addView(tv("Set up your TV", 22f).apply { setTypeface(typeface, Typeface.BOLD) })
        c.addView(
            tv("Your phone and TV need to be on the same network. The TV will ask you to accept the connection, once.", 14f, col("#B0B0B0")),
            LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) }
        )
        c.addView(act("Scan for TV", 16f) { scan() }, LinearLayout.LayoutParams(MATCH, dp(52)).apply { topMargin = dp(20) })
        scanStatus = tv("", 13f, col("#9A9A9A"))
        c.addView(scanStatus, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })
        scanList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c.addView(scanList, MATCH, WRAP)

        c.addView(
            tv("Or type the TV's IP address", 14f),
            LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(24) }
        )
        ipEdit = EditText(this).apply {
            hint = "for example 192.168.1.50"
            setHintTextColor(col("#808080"))
            setTextColor(Color.WHITE)
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setSingleLine()
        }
        c.addView(ipEdit, MATCH, WRAP)
        c.addView(
            act("Connect", 16f) {
                val ip = ipEdit.text.toString().trim()
                if (ip.isNotEmpty()) pick(ip)
            },
            LinearLayout.LayoutParams(MATCH, dp(52)).apply { topMargin = dp(10) }
        )
        return ScrollView(this).apply { addView(c) }
    }

    // ------------------------------------------------------------ state

    private fun toggleTvKeyboard() {
        val imm = getSystemService(InputMethodManager::class.java)
        if (tvText.visibility == View.VISIBLE) {
            tvText.visibility = View.GONE
            imm.hideSoftInputFromWindow(tvText.windowToken, 0)
        } else {
            tvText.visibility = View.VISIBLE
            tvText.requestFocus()
            tvText.post { imm.showSoftInput(tvText, InputMethodManager.SHOW_IMPLICIT) }
        }
    }

    private fun showPages() {
        val setup = TvClient.state == TvState.NOT_SET_UP || forceSetup
        if ((setup || current != 1) && ::tvText.isInitialized && tvText.visibility == View.VISIBLE) toggleTvKeyboard()
        setupPage.visibility = if (setup) View.VISIBLE else View.GONE
        remotePage.visibility = if (!setup && current == 0) View.VISIBLE else View.GONE
        pointerPage.visibility = if (!setup && current == 1) View.VISIBLE else View.GONE
        tabBar.visibility = if (setup) View.GONE else View.VISIBLE
        statusView.visibility = if (setup) View.GONE else View.VISIBLE
        tabViews.forEachIndexed { i, t ->
            val selected = i == current
            val r = dpf(10f)
            t.setTextColor(col(if (selected) "#1E1E1E" else "#E6E6E6"))
            t.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
            t.background = GradientDrawable().apply {
                setColor(col(if (selected) "#BDBDBD" else "#5A5A5A"))
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            }
        }
    }

    private fun refresh() {
        val st = TvClient.state
        val model = if (TvClient.modelName.isNotEmpty()) " \u00B7 " + TvClient.modelName else ""
        val (dot, text) = when (st) {
            TvState.CONNECTED -> Pair("#52C41A", "Connected$model")
            TvState.CONNECTING -> Pair("#FAAD14", "Connecting\u2026")
            TvState.PAIRING -> Pair("#FAAD14", TvClient.message)
            TvState.OFFLINE -> Pair("#8C8C8C", TvClient.message + model)
            TvState.NOT_SET_UP -> Pair("#8C8C8C", "")
        }
        val sb = SpannableStringBuilder("\u25CF ")
        sb.setSpan(ForegroundColorSpan(col(dot)), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.append(text)
        if (TvClient.recording) {
            val rb = SpannableStringBuilder("\u25CF Recording: " + TvClient.recordedSteps + " steps. Tap here to finish")
            rb.setSpan(ForegroundColorSpan(col("#FF4D4F")), 0, rb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            statusView.text = rb
        } else {
            statusView.text = sb
        }

        val alpha = if (st == TvState.CONNECTED) 1f else 0.45f
        remotePage.alpha = alpha
        pointerPage.alpha = alpha

        for ((kind, views) in appViews) {
            val bmp = TvClient.icons[kind]
            if (bmp != null && kind !in localIcons) {
                views.first.setImageBitmap(bmp)
                views.first.visibility = View.VISIBLE
                views.second.visibility = View.GONE
            }
        }
        showPages()
    }

    // ------------------------------------------------------------ TV menu and setup

    private val speeds = listOf("Slow" to 3, "Medium" to 5, "Fast" to 10)

    private fun showMenu() {
        val inverted = Prefs.bool(this, "invScroll", false)
        val cur = Prefs.int(this, "scrollUnit", 5)
        val idx = speeds.indexOfFirst { it.second == cur }.coerceAtLeast(0)
        val recLabel = if (TvClient.hasSequence()) "Re-record headphones sequence" else "Record headphones sequence"
        val items = listOf<Pair<String, () -> Unit>>(
            "Reconnect now" to { TvClient.connect() },
            "Wake TV" to { toast(TvClient.wake()) },
            recLabel to { startRecordingUi() },
            "Find / change TV" to {
                forceSetup = true
                showPages()
            },
            "Pair again" to { TvClient.pairAgain() },
            "Scroll speed: " + speeds[idx].first to {
                val n = speeds[(idx + 1) % speeds.size]
                Prefs.setInt(this, "scrollUnit", n.second)
                toast("Scroll speed: " + n.first)
            },
            "Scroll direction: " + (if (inverted) "inverted" else "normal") to {
                Prefs.setBool(this, "invScroll", !inverted)
            },
            "Show log" to { showLog() }
        )
        val title = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(24), dp(18), dp(24), dp(6))
            addView(tv("TV", 20f).apply { setTypeface(typeface, Typeface.BOLD) }, LinearLayout.LayoutParams(0, WRAP, 1f))
            addView(tv("v" + versionName(), 12f, col("#BDBDBD")))
        }
        AlertDialog.Builder(this).setCustomTitle(title).setItems(items.map { it.first }.toTypedArray()) { _, i ->
            items[i].second()
        }.show()
    }

    private fun startRecordingUi() {
        AlertDialog.Builder(this)
            .setTitle("Record headphones sequence")
            .setMessage(
                "Turn your headphones on and start from the TV's home screen or live TV.\n\n" +
                    "Then use the Remote tab to open Settings, go to Sound, Sound Out, Bluetooth device, and connect " +
                    "your headphones. Press one button at a time and let each screen appear before the next press. " +
                    "Use buttons only, not the touchpad.\n\n" +
                    "Tap the red bar at the top when you're done."
            )
            .setPositiveButton("Start") { _, _ ->
                TvClient.startRecording()
                current = 0
                refresh()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun finishRecording() {
        val n = TvClient.stopRecording()
        toast(
            if (n > 0) "Saved $n steps. The headphones button will now replay them."
            else "Nothing was recorded, so nothing was saved."
        )
        refresh()
    }

    private fun showLog() {
        AlertDialog.Builder(this)
            .setTitle("Log")
            .setMessage(TvClient.logText().ifEmpty { "Nothing yet" })
            .setPositiveButton("OK", null)
            .show()
    }

    private fun chooseInput() {
        TvClient.listInputs { inputs ->
            runOnUiThread {
                if (inputs == null) {
                    toast("Couldn't get the input list")
                } else if (inputs.isEmpty()) {
                    toast("The TV reported no inputs")
                } else {
                    val sorted = inputs.sortedByDescending { it.connected }
                    val labels = sorted.map { if (it.connected) it.label else it.label + " (nothing connected)" }.toTypedArray()
                    AlertDialog.Builder(this).setTitle("Input").setItems(labels) { _, i ->
                        TvClient.switchInput(sorted[i].id)
                    }.show()
                }
            }
        }
    }

    private fun scan() {
        if (scanning) return
        scanning = true
        scanList.removeAllViews()
        scanStatus.text = "Scanning\u2026"
        Net.scan(
            this,
            { ip -> runOnUiThread { addFound(ip) } },
            {
                runOnUiThread {
                    scanning = false
                    scanStatus.text = if (scanList.childCount == 0) {
                        "No TV found. Type its IP address below instead."
                    } else {
                        "Tap your TV to pair."
                    }
                }
            }
        )
    }

    private fun addFound(ip: String) {
        scanList.addView(act(ip, 16f) { pick(ip) }, LinearLayout.LayoutParams(MATCH, dp(52)).apply { topMargin = dp(8) })
    }

    private fun pick(ip: String) {
        forceSetup = false
        TvClient.useTv(ip)
        ensureService()
        refresh()
    }
}
