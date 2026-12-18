package com.github.kr328.clash

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.util.SparseArray
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.github.kr328.clash.design.Design
import com.github.kr328.clash.design.util.resolveThemedColor
import com.github.kr328.clash.design.util.setOnInsertsChangedListener
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import com.github.kr328.clash.design.R as DesignR
import com.google.android.material.R as MaterialR

enum class MainTab(val label: Int, val icon: Int) {
    Home(DesignR.string.cmod_home, DesignR.drawable.cmod_home),
    Proxy(DesignR.string.proxy, DesignR.drawable.cmod_proxy),
    Profiles(DesignR.string.profiles, DesignR.drawable.cmod_file),
    Settings(DesignR.string.settings, DesignR.drawable.cmod_settings)
}

abstract class TabEntryActivity(private val tab: MainTab) : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(TabActivity.EXTRA_TAB, tab.ordinal)
        })
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}

abstract class TabActivity : BaseActivity<Design<*>>() {
    private val screens by lazy { MainTab.entries.associateWith(::createScreen).toMutableMap() }
    private val startedScreens = mutableSetOf<MainTab>()
    private val frames = mutableMapOf<MainTab, FrameLayout>()
    private val restored = mutableMapOf<MainTab, SparseArray<Parcelable>>()
    private val items = mutableListOf<LinearLayout>()
    private var current = MainTab.Home
    private var pager: ViewPager2? = null
    private var bar: LinearLayout? = null
    private var container: LinearLayout? = null
    private var pagerIdle = true
    private var appearancePages: MutableMap<MainTab, Design<*>>? = null
    private var appearanceOverlay: ImageView? = null
    @Volatile private var homePageReady = false

    private fun createScreen(tab: MainTab): TabScreen<*> = when (tab) {
        MainTab.Home -> HomeScreen(this)
        MainTab.Proxy -> ProxyScreen(this)
        MainTab.Profiles -> ProfilesScreen(this)
        MainTab.Settings -> SettingsScreen(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        current = MainTab.entries.getOrElse(savedInstanceState?.getInt(EXTRA_TAB) ?: intent.getIntExtra(EXTRA_TAB, 0)) { MainTab.Home }
        savedInstanceState?.let { state ->
            MainTab.entries.forEach { tab ->
                @Suppress("DEPRECATION")
                state.getSparseParcelableArray<Parcelable>("tab." + tab.name)?.let { restored[tab] = it }
            }
        }
        val splash = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) installSplashScreen() else null
        splash?.setKeepOnScreenCondition { !homePageReady }
        super.onCreate(savedInstanceState)
        screens.getValue(MainTab.Home).onCreate()
    }

    override suspend fun main() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        container = root
        val navigation = LinearLayout(this).apply {
            id = DesignR.id.cmod_bottom_navigation
            setBackgroundColor(resolveThemedColor(MaterialR.attr.colorSurface))
            elevation = resources.displayMetrics.density * 3
        }
        bar = navigation
        MainTab.entries.forEach { tab ->
            val item = layoutInflater.inflate(DesignR.layout.cmod_tab, navigation, false) as LinearLayout
            item.contentDescription = getString(tab.label)
            (item.getChildAt(0) as ImageView).setImageResource(tab.icon)
            (item.getChildAt(1) as TextView).setText(tab.label)
            item.setOnClickListener { navigate(tab) }
            items += item
            navigation.addView(item)
        }
        val pages = ViewPager2(this).apply {
            id = View.generateViewId()
            offscreenPageLimit = MainTab.entries.size - 1
            (getChildAt(0) as RecyclerView).apply {
                itemAnimator = null
                overScrollMode = View.OVER_SCROLL_NEVER
            }
            adapter = object : RecyclerView.Adapter<PageHolder>() {
                override fun getItemCount() = MainTab.entries.size
                override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = PageHolder(
                    FrameLayout(parent.context).apply {
                        layoutParams = RecyclerView.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                )
                override fun onBindViewHolder(holder: PageHolder, position: Int) {
                    val frame = frames.getOrPut(MainTab.entries[position]) { FrameLayout(this@TabActivity) }
                    (frame.parent as? ViewGroup)?.removeView(frame)
                    holder.frame.removeAllViews()
                    holder.frame.addView(frame, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                }
            }
            setCurrentItem(current.ordinal, false)
            registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                override fun onPageScrollStateChanged(state: Int) {
                    pagerIdle = state == ViewPager2.SCROLL_STATE_IDLE
                    if (pagerIdle) select(MainTab.entries[currentItem])
                }
                override fun onPageSelected(position: Int) {
                    if (pagerIdle) select(MainTab.entries[position])
                }
            })
        }
        pager = pages
        root.addView(pages, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(navigation, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setContentView(root)
        applyInsets()
        updateSelection()
        startScreen(MainTab.Home)
        MainTab.entries.filterNot { it == MainTab.Home }.forEachIndexed { index, tab ->
            root.postDelayed({ startScreen(tab) }, (index + 1) * 32L)
        }
        while (isActive) {
            val event = events.receive()
            screens.values.forEach { it.events.trySend(event) }
        }
    }

    private class PageHolder(val frame: FrameLayout) : RecyclerView.ViewHolder(frame)

    private fun startScreen(tab: MainTab) {
        if (!startedScreens.add(tab)) return
        val screen = screens.getValue(tab)
        screen.launch {
            screen.events.trySend(Event.ActivityStart)
            screen.main()
        }
    }

    internal fun isPageStarted(tab: MainTab) = activityStarted && current == tab
    internal fun onScreenNodeChange(changed: Boolean) = maybeTestSitesAfterNodeChange(changed)

    internal fun attachPage(tab: MainTab, page: Design<*>) {
        appearancePages?.let { pages ->
            pages[tab] = page
            if (pages.size == MainTab.entries.size) {
                appearancePages = null
                pages.forEach { (pageTab, newPage) -> attachPageNow(pageTab, newPage) }
                refreshWindowAppearance()
                bar?.setBackgroundColor(resolveThemedColor(MaterialR.attr.colorSurface))
                updateSelection()
                finishAppearanceRefresh()
            }
            return
        }
        attachPageNow(tab, page)
    }

    private fun attachPageNow(tab: MainTab, page: Design<*>) {
        val frame = frames.getOrPut(tab) { FrameLayout(this) }
        page.root.findViewById<View>(DesignR.id.activity_bar_close_view)?.visibility = View.GONE
        page.root.findViewById<TextView>(DesignR.id.activity_bar_title_view)?.apply {
            setText(tab.label)
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setPaddingRelative((20 * resources.displayMetrics.density).toInt(), 0, 0, 0)
        }
        frame.removeAllViews()
        frame.addView(page.root, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        restored.remove(tab)?.let { page.root.restoreHierarchyState(it) }
        if (tab == MainTab.Home) homePageReady = true
        applyInsets()
    }

    private fun applyInsets() {
        val root = container ?: return
        val navigation = bar ?: return
        val decor = window.decorView
        decor.setOnInsertsChangedListener { insets ->
            root.post {
                val origin = IntArray(2)
                root.getLocationInWindow(origin)
                val topGap = origin[1].coerceAtLeast(0)
                val bottomGap = (decor.height - origin[1] - root.height).coerceAtLeast(0)
                val pageInsets = insets.copy(top = (insets.top - topGap).coerceAtLeast(0), bottom = 0)
                screens.values.forEach { it.design?.surface?.insets = pageInsets }
                val gutter = (6 * resources.displayMetrics.density).toInt()
                navigation.setPaddingRelative(insets.start + gutter, 0, insets.end + gutter, (insets.bottom - bottomGap).coerceAtLeast(0))
            }
        }
    }

    fun navigate(tab: MainTab) {
        pager?.let { if (it.currentItem != tab.ordinal) it.setCurrentItem(tab.ordinal, true) }
    }

    private fun select(tab: MainTab) {
        if (current != tab) {
            screens[current]?.apply { events.trySend(Event.ActivityStop); onStop() }
            current = tab
            if (tab in startedScreens) screens[tab]?.events?.trySend(Event.ActivityStart)
            else startScreen(tab)
        }
        updateSelection()
        if (hasWindowFocus()) screens[tab]?.onWindowFocusChanged(true)
    }

    private fun updateSelection() {
        val accent = resolveThemedColor(MaterialR.attr.colorPrimary)
        val idle = resolveThemedColor(DesignR.attr.cmodMuted)
        MainTab.entries.forEachIndexed { index, tab ->
            val item = items.getOrNull(index) ?: return@forEachIndexed
            val selected = tab == current
            val tint = if (selected) accent else idle
            item.isSelected = selected
            (item.getChildAt(0) as ImageView).apply {
                imageTintList = ColorStateList.valueOf(tint)
                background = if (selected) GradientDrawable().apply {
                    cornerRadius = 20 * resources.displayMetrics.density
                    setColor(resolveThemedColor(DesignR.attr.cmodChip))
                } else null
            }
            (item.getChildAt(1) as TextView).apply {
                setTextColor(tint)
                setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
            }
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            val edge = ViewConfiguration.get(this).scaledTouchSlop * 2
            pager?.isUserInputEnabled = event.x > edge && event.x < window.decorView.width - edge &&
                !insideNestedPager(screens[current]?.design?.root, event.rawX.toInt(), event.rawY.toInt())
        }
        return super.dispatchTouchEvent(event)
    }

    private fun insideNestedPager(view: View?, x: Int, y: Int): Boolean {
        if (view == null || view.visibility != View.VISIBLE) return false
        val location = IntArray(2)
        view.getLocationOnScreen(location)
        if (x < location[0] || x >= location[0] + view.width || y < location[1] || y >= location[1] + view.height) return false
        if (view is ViewPager2 && (view.adapter?.itemCount ?: 0) > 0) return true
        if (view is ViewGroup) for (index in 0 until view.childCount) if (insideNestedPager(view.getChildAt(index), x, y)) return true
        return false
    }

    internal fun reloadPage(tab: MainTab) {
        launch {
            screens[tab]?.onDestroy()
            val screen = createScreen(tab)
            screens[tab] = screen
            startedScreens += tab
            screen.events.trySend(Event.ActivityStart)
            screen.launch { screen.main() }
        }
    }

    internal fun refreshAppearance() {
        if (!isEffectiveAppearanceChangePending()) return
        // Keep the current Activity and its window alive. Each old page remains
        // visible until its replacement Design is ready and attached.
        showAppearanceSnapshot()
        MainTab.entries.forEach { tab ->
            screens[tab]?.design?.root?.let { root ->
                restored[tab] = SparseArray<Parcelable>().also(root::saveHierarchyState)
            }
        }
        appearancePages = mutableMapOf()
        applyDayNight(updateWindow = false)
        MainTab.entries.forEach(::reloadPage)
    }

    private fun showAppearanceSnapshot() {
        val decor = window.decorView as? ViewGroup ?: return
        if (decor.width <= 0 || decor.height <= 0) return
        val bitmap = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
        decor.draw(Canvas(bitmap))
        appearanceOverlay?.let { previous ->
            previous.animate().cancel()
            (previous.parent as? ViewGroup)?.removeView(previous)
            (previous.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap?.recycle()
        }
        val overlay = ImageView(this).apply {
            setImageBitmap(bitmap)
            scaleType = ImageView.ScaleType.FIT_XY
            isClickable = true
            elevation = 1000f
            alpha = 1f
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
        }
        appearanceOverlay = overlay
        decor.addView(overlay, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        ))
    }

    private fun finishAppearanceRefresh() {
        val overlay = appearanceOverlay ?: return
        appearanceOverlay = null
        // Let the replacement pages reach the next display frame before revealing
        // them, then ease the snapshot away instead of exposing a partially drawn frame.
        overlay.postOnAnimation {
            overlay.animate()
                .alpha(0f)
                .setDuration(220)
                .setInterpolator(DecelerateInterpolator(1.5f))
                .withEndAction {
                    val bitmap = (overlay.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
                    (overlay.parent as? ViewGroup)?.removeView(overlay)
                    overlay.setImageDrawable(null)
                    overlay.setLayerType(View.LAYER_TYPE_NONE, null)
                    bitmap?.recycle()
                }
                .start()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasExtra(EXTRA_TAB)) navigate(MainTab.entries.getOrElse(intent.getIntExtra(EXTRA_TAB, 0)) { MainTab.Home })
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        screens[current]?.onWindowFocusChanged(hasFocus)
    }

    override fun onStop() { screens[current]?.onStop(); super.onStop() }
    override fun onDestroy() {
        appearanceOverlay?.let { overlay ->
            val bitmap = (overlay.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
            (overlay.parent as? ViewGroup)?.removeView(overlay)
            overlay.setImageDrawable(null)
            bitmap?.recycle()
        }
        appearanceOverlay = null
        screens.values.forEach { it.onDestroy() }
        super.onDestroy()
    }
    override fun onBackPressed() { if (current == MainTab.Home) super.onBackPressed() else screens[current]?.onBackPressed() }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(EXTRA_TAB, current.ordinal)
        screens.forEach { (tab, screen) ->
            screen.design?.root?.let { root ->
                outState.putSparseParcelableArray("tab." + tab.name, SparseArray<Parcelable>().also(root::saveHierarchyState))
            }
        }
        super.onSaveInstanceState(outState)
    }

    override fun onProfileUpdateCompleted(uuid: UUID?) { super.onProfileUpdateCompleted(uuid); screens[MainTab.Profiles]?.onProfileUpdateCompleted(uuid) }
    override fun onProfileUpdateFailed(uuid: UUID?, reason: String?) { super.onProfileUpdateFailed(uuid, reason); screens[MainTab.Profiles]?.onProfileUpdateFailed(uuid, reason) }

    companion object { const val EXTRA_TAB = "clashmod.main_tab" }
}
