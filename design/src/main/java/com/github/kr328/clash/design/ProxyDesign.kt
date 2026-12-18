package com.github.kr328.clash.design

import android.content.Context
import android.view.View
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import android.widget.LinearLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import com.github.kr328.clash.core.model.ProxySort
import com.github.kr328.clash.design.store.ProxyBookmarks
import com.google.android.material.tabs.TabLayout
import androidx.viewpager2.widget.ViewPager2
import com.github.kr328.clash.core.model.Proxy
import com.github.kr328.clash.core.model.TunnelState
import com.github.kr328.clash.design.adapter.ProxyAdapter
import com.github.kr328.clash.design.adapter.ProxyPageAdapter
import com.github.kr328.clash.design.component.ProxyMenu
import com.github.kr328.clash.design.component.ProxyViewConfig
import com.github.kr328.clash.design.databinding.DesignProxyBinding
import com.github.kr328.clash.design.model.ProxyState
import com.github.kr328.clash.design.store.UiStore
import com.github.kr328.clash.design.util.applyFrom
import com.github.kr328.clash.design.util.layoutInflater
import com.github.kr328.clash.design.util.root
import com.google.android.material.tabs.TabLayoutMediator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ProxyDesign(
    context: Context,
    overrideMode: TunnelState.Mode?,
    groupNames: List<String>,
    private val uiStore: UiStore,
    profileId: String,
    private val hasActiveProfile: Boolean,
) : Design<ProxyDesign.Request>(context) {
    sealed class Request {
        object ReloadAll : Request()
        object ReLaunch : Request()
        object StartService : Request()

        data class PatchMode(val mode: TunnelState.Mode?) : Request()
        data class Reload(val index: Int) : Request()
        data class Retry(val index: Int) : Request()
        data class Select(val index: Int, val name: String) : Request()
        data class UrlTest(val index: Int) : Request()
    }

    private val binding = DesignProxyBinding
        .inflate(context.layoutInflater, context.root, false)

    private val bookmarks = ProxyBookmarks(context, profileId)
    private val config = ProxyViewConfig(context, uiStore.proxyLine)
    var isStartPending = false
        private set

    private val menu: ProxyMenu by lazy {
        ProxyMenu(context, overrideMode, uiStore, requests) {
            config.proxyLine = uiStore.proxyLine
            if (binding.pagesView.adapter != null) adapter.adapters.forEach { it.filter() }
        }
    }

    private val adapter: ProxyPageAdapter
        get() = binding.pagesView.adapter!! as ProxyPageAdapter

    private var urlTesting: Boolean
        get() = adapter.states[binding.pagesView.currentItem].urlTesting
        set(value) {
            adapter.states[binding.pagesView.currentItem].urlTesting = value
        }

    override val root: View = binding.root

    suspend fun updateGroup(
        position: Int,
        proxies: List<Proxy>,
        selectable: Boolean,
        parent: ProxyState,
        links: Map<String, ProxyState>
    ) {
        config.sort = uiStore.proxySort
        adapter.updateAdapter(position, proxies, selectable, parent, links)

        adapter.states[position].loading = false
        adapter.states[position].loadFailed = false
        adapter.states[position].urlTesting = false
        refreshSummary()

        updateUrlTestButtonStatus()
    }

    fun beginGroupLoad(position: Int) {
        if (adapter.adapters[position].source != null) return
        adapter.states[position].loading = true
        adapter.states[position].loadFailed = false
        refreshSummary()
    }

    fun failGroupLoad(position: Int) {
        if (adapter.adapters[position].source != null) return
        adapter.states[position].loading = false
        adapter.states[position].loadFailed = true
        refreshSummary()
    }

    suspend fun failUrlTesting(position: Int) {
        if (position !in adapter.states.indices) return
        adapter.states[position].urlTesting = false
        if (binding.pagesView.currentItem == position) updateUrlTestButtonStatus()
        showToast(R.string.cmod_proxy_test_failed, com.github.kr328.clash.design.ui.ToastDuration.Short)
    }

    suspend fun showModeSwitchTips() {
        withContext(Dispatchers.Main) {
            Toast.makeText(context, R.string.mode_switch_tips, Toast.LENGTH_LONG).show()
        }
    }

    init {
        binding.self = this

        binding.activityBarLayout.applyFrom(context)
        val screen = context.resources.configuration
        if (screen.screenWidthDp >= 600) {
            val contentWidth = (minOf(screen.screenWidthDp - 40, 980) * context.resources.displayMetrics.density).toInt()
            for (view in listOf(binding.filters, binding.pagesView, binding.emptyView)) {
                val params = view.layoutParams
                params.width = contentWidth
                if (params is android.view.ViewGroup.MarginLayoutParams) {
                    params.marginStart = 0
                    params.marginEnd = 0
                }
                view.layoutParams = params
            }
        }
        if (screen.screenHeightDp < 500 && screen.screenWidthDp >= 480) {
            binding.searchRow.orientation = LinearLayout.HORIZONTAL
            for (view in listOf(binding.searchContainer, binding.scope)) {
                val params = view.layoutParams as LinearLayout.LayoutParams
                params.width = 0
                params.weight = 1f
                params.topMargin = 0
            }
        }

        binding.menuView.setOnClickListener {
            menu.show()
        }

        if (groupNames.isEmpty()) {
            binding.emptyView.visibility = View.VISIBLE
            binding.emptyView.setText(R.string.cmod_proxy_empty_groups)

            binding.urlTestView.visibility = View.GONE
            binding.tabLayoutView.visibility = View.GONE
            binding.filters.visibility = View.GONE
            binding.pagesView.visibility = View.GONE
        } else {
            binding.pagesView.apply {
                adapter = ProxyPageAdapter(
                    config,
                    List(groupNames.size) { index ->
                        ProxyAdapter(config, bookmarks, ::toggleFavorite) { name ->
                            requests.trySend(Request.Select(index, name))
                        }
                    }
                )

                registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                    override fun onPageSelected(position: Int) {
                        uiStore.proxyLastGroup = groupNames[position]
                        refreshSummary()
                        updateUrlTestButtonStatus()
                    }
                })
            }

            val initialPosition = groupNames.indexOf(uiStore.proxyLastGroup)
            binding.scope.apply {
                for (label in listOf(R.string.cmod_all, R.string.cmod_favorites, R.string.cmod_recent)) {
                    addTab(newTab().setText(label))
                }
                addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
                    override fun onTabSelected(tab: TabLayout.Tab) = applyFilters()
                    override fun onTabUnselected(tab: TabLayout.Tab) = Unit
                    override fun onTabReselected(tab: TabLayout.Tab) = Unit
                })
            }
            adaptSearchKeyboard()
            binding.search.doAfterTextChanged {
                binding.clearSearch.visibility = if (it.isNullOrEmpty()) View.GONE else View.VISIBLE
                applyFilters()
            }
            binding.clearSearch.setOnClickListener { binding.search.text.clear() }
            binding.search.setOnEditorActionListener { view, actionId, _ ->
                if (actionId != EditorInfo.IME_ACTION_SEARCH) return@setOnEditorActionListener false
                (context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                    ?.hideSoftInputFromWindow(view.windowToken, 0)
                true
            }
            binding.locate.setOnClickListener {
                binding.search.text.clear()
                binding.scope.getTabAt(0)?.select()
                binding.pagesView.post { adapter.locate(binding.pagesView.currentItem) }
            }
            binding.emptyView.setOnClickListener {
                val index = binding.pagesView.currentItem
                if (adapter.states.getOrNull(index)?.loadFailed == true) {
                    requests.trySend(Request.Retry(index))
                }
            }
            binding.sortOrder.setOnClickListener {
                val sorts = ProxySort.entries
                uiStore.proxySort = sorts[(uiStore.proxySort.ordinal + 1) % sorts.size]
                refreshSummary()
                requests.trySend(Request.ReloadAll)
            }
            TabLayoutMediator(binding.tabLayoutView, binding.pagesView) { tab, index ->
                tab.text = groupNames[index]
            }.attach()

            binding.pagesView.post {
                if (initialPosition > 0)
                    binding.pagesView.setCurrentItem(initialPosition, false)
            }
        }
    }

    private fun adaptSearchKeyboard() {
        // The tab bar may already consume part of the space covered by the IME.
        val location = IntArray(2)
        var keyboard = 0
        fun resize() {
            if (root.height == 0) return
            root.getLocationInWindow(location)
            val below = root.rootView.height - location[1] - root.height
            val overlap = (keyboard - below).coerceAtLeast(0)
            val compact = keyboard > 0 && root.height - overlap < 380 * root.resources.displayMetrics.density
            val visibility = if (compact) View.GONE else View.VISIBLE
            binding.scope.visibility = visibility
            binding.groupRow.visibility = visibility
            if (root.paddingBottom != overlap) {
                root.setPaddingRelative(root.paddingStart, root.paddingTop, root.paddingEnd, overlap)
            }
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            resize()
            insets
        }
        root.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> resize() }
    }

    private fun applyFilters() {
        val query = binding.search.text.toString().trim()
        adapter.adapters.forEach { it.filter(query, binding.scope.selectedTabPosition) }
        refreshSummary()
    }

    private fun toggleFavorite(name: String) {
        bookmarks.toggle(name)
        applyFilters()
    }

    fun rememberSelection(name: String) {
        bookmarks.remember(name)
        applyFilters()
    }

    private fun refreshSummary() {
        val current = adapter.adapters.getOrNull(binding.pagesView.currentItem) ?: return
        val pageState = adapter.states[binding.pagesView.currentItem]
        binding.sortOrder.setText(when (uiStore.proxySort) {
            ProxySort.Default -> R.string.cmod_default_sort
            ProxySort.Title -> R.string.cmod_sort_name
            ProxySort.Delay -> R.string.cmod_sort_latency
        })
        binding.autoHint.visibility = if (current.source != null && !current.selectable) View.VISIBLE else View.GONE
        binding.count.text = if (current.source == null) "" else context.getString(R.string.cmod_nodes, current.itemCount)
        binding.emptyView.setText(when {
            current.source == null && pageState.loadFailed -> R.string.cmod_proxy_load_failed
            current.source == null && pageState.loading -> R.string.cmod_proxy_loading
            current.source == null -> R.string.cmod_proxy_load_failed
            binding.search.text.isNotBlank() -> R.string.cmod_no_matching_proxies
            binding.scope.selectedTabPosition == 1 -> R.string.cmod_no_favorite_proxies
            binding.scope.selectedTabPosition == 2 -> R.string.cmod_no_recent_proxies
            else -> R.string.cmod_no_nodes
        })
        binding.emptyView.isClickable = current.source == null && pageState.loadFailed
        binding.emptyView.isFocusable = binding.emptyView.isClickable
        binding.emptyView.visibility = if (current.source == null || current.itemCount == 0) View.VISIBLE else View.GONE
        binding.locate.isEnabled = current.source?.any { it.isCurrent } == true
    }

    fun showDirect() {
        binding.menuView.visibility = View.INVISIBLE
        binding.emptyView.visibility = View.GONE
        binding.offline.visibility = View.VISIBLE
        binding.offlineTitle.setText(R.string.direct_mode)
        binding.offlineHint.setText(R.string.cmod_direct_detail)
        binding.returnHome.setText(R.string.cmod_switch_rule)
        binding.returnHome.setOnClickListener { requests.trySend(Request.PatchMode(TunnelState.Mode.Rule)) }
    }

    fun showOffline(hasProfile: Boolean = hasActiveProfile, start: () -> Unit) {
        isStartPending = false
        binding.menuView.visibility = View.GONE
        binding.urlTestView.visibility = View.GONE
        binding.urlTestProgressView.visibility = View.GONE
        binding.startProgress.visibility = View.GONE
        binding.emptyView.visibility = View.GONE
        binding.offline.visibility = View.VISIBLE
        binding.offlineTitle.setText(R.string.cmod_stopped)
        binding.offlineHint.setText(if (hasProfile) R.string.cmod_offline_detail else R.string.cmod_proxy_profile_required)
        binding.returnHome.isEnabled = true
        binding.returnHome.setText(if (hasProfile) R.string.cmod_start_service else R.string.cmod_proxy_choose_profile)
        binding.returnHome.setOnClickListener { start() }
    }

    fun showStarting() {
        isStartPending = true
        binding.offlineTitle.setText(R.string.cmod_proxy_starting)
        binding.offlineHint.setText(R.string.cmod_proxy_starting_hint)
        binding.returnHome.setText(R.string.cmod_proxy_starting)
        binding.returnHome.isEnabled = false
        binding.startProgress.visibility = View.VISIBLE
    }

    fun showStartTimeout(retry: () -> Unit) {
        isStartPending = false
        binding.offlineTitle.setText(R.string.cmod_stopped)
        binding.offlineHint.setText(R.string.cmod_proxy_start_timeout)
        binding.returnHome.setText(R.string.cmod_proxy_start_retry)
        binding.returnHome.isEnabled = true
        binding.startProgress.visibility = View.GONE
        binding.returnHome.setOnClickListener { retry() }
    }

    fun showStartCancelled() {
        showOffline {
            requests.trySend(Request.StartService)
        }
        binding.offlineHint.setText(R.string.cmod_proxy_start_cancelled)
    }

    fun showStartFailed() {
        showOffline {
            requests.trySend(Request.StartService)
        }
        binding.offlineHint.setText(R.string.cmod_proxy_start_failed)
    }

    fun requestUrlTesting() {
        if (binding.pagesView.adapter == null || urlTesting) return
        urlTesting = true

        requests.trySend(Request.UrlTest(binding.pagesView.currentItem))

        updateUrlTestButtonStatus()
    }

    private fun updateUrlTestButtonStatus() {
        if (urlTesting) {
            binding.urlTestView.visibility = View.GONE
            binding.urlTestProgressView.visibility = View.VISIBLE
        } else {
            binding.urlTestView.visibility = View.VISIBLE
            binding.urlTestProgressView.visibility = View.GONE
        }
    }
}
