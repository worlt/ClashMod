package com.github.kr328.clash.design

import android.content.Context
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.core.content.getSystemService
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.addTextChangedListener
import com.github.kr328.clash.design.adapter.AppAdapter
import com.github.kr328.clash.design.databinding.DesignAccessControlBinding
import com.github.kr328.clash.design.dialog.SectionHost
import com.github.kr328.clash.design.dialog.scrollable
import com.github.kr328.clash.design.dialog.selectDialog
import com.github.kr328.clash.design.model.AppInfo
import com.github.kr328.clash.design.model.AppInfoSort
import com.github.kr328.clash.design.model.AccessControlBatchAction
import com.github.kr328.clash.design.model.applyLoadedPackageSelection
import com.github.kr328.clash.service.model.AccessControlMode
import com.github.kr328.clash.service.store.ServiceStore
import com.github.kr328.clash.design.preference.*
import com.github.kr328.clash.design.store.UiStore
import com.github.kr328.clash.design.util.applyLinearAdapter
import com.github.kr328.clash.design.util.layoutInflater
import com.github.kr328.clash.design.util.root
import com.github.kr328.clash.design.util.swapDataSet
import kotlinx.coroutines.*
import kotlin.math.roundToInt

class AccessControlDesign(
    context: Context,
    private val uiStore: UiStore,
    serviceStore: ServiceStore,
    serviceRunning: Boolean,
    private val selected: MutableSet<String>,
) : Design<AccessControlDesign.Request>(context) {
    enum class Request {
        ReloadApps,
        SelectAll,
        SelectNone,
        SelectInvert,
        Import,
        Export,
    }

    private val binding = DesignAccessControlBinding
        .inflate(context.layoutInflater, context.root, false)
    private var filterJob: Job? = null
    private var query = ""
    private var compactSearch = false
    private var loadedApps: List<AppInfo> = emptyList()

    private val adapter = AppAdapter(context, selected, ::refreshSelectionCount)
    private lateinit var accessControlModePreference: SelectableListPreference<AccessControlMode>

    val apps: List<AppInfo>
        get() = adapter.apps

    val packagesInCurrentSystemFilter: List<AppInfo>
        get() = loadedApps

    override val root: View
        get() = binding.root

    fun updateServiceState(running: Boolean) {
        val vpnEnabled = uiStore.enableVpn
        accessControlModePreference.enabled = !running && vpnEnabled
        binding.modeNote.setText(when {
            running -> R.string.cmod_access_control_running_note
            !vpnEnabled -> R.string.cmod_access_control_vpn_note
            else -> R.string.cmod_access_control_list_note
        })
    }

    fun refreshSelectionCount() {
        binding.selectionCount.text = context.getString(R.string.cmod_selected_apps, selected.size)
    }

    private fun updateListControls() {
        binding.listControls.isVisible = !compactSearch
        binding.batchActions.isVisible = !compactSearch && adapter.itemCount > 0
    }

    fun showAppsLoading() {
        binding.loadingView.visibility = View.VISIBLE
        binding.emptyApps.visibility = View.GONE
    }

    suspend fun showAppsError() {
        loadedApps = emptyList()
        adapter.swapDataSet(adapter::apps, emptyList(), false)
        withContext(Dispatchers.Main) {
            binding.loadingView.visibility = View.GONE
            updateListControls()
            binding.emptyApps.apply {
                setText(R.string.cmod_app_list_failed)
                isClickable = true
                isFocusable = true
                setOnClickListener { requests.trySend(Request.ReloadApps) }
                visibility = View.VISIBLE
            }
            refreshSelectionCount()
        }
    }

    suspend fun patchApps(apps: List<AppInfo>) {
        loadedApps = apps
        renderApps()
    }

    private suspend fun renderApps() {
        val keyword = query.trim()
        val filtered = withContext(Dispatchers.Default) {
            if (keyword.isEmpty()) loadedApps
            else loadedApps.filter {
                it.label.contains(keyword, ignoreCase = true) ||
                    it.packageName.contains(keyword, ignoreCase = true)
            }
        }

        adapter.swapDataSet(adapter::apps, filtered, false)
        withContext(Dispatchers.Main) {
            binding.loadingView.visibility = View.GONE
            updateListControls()
            binding.emptyApps.apply {
                isClickable = false
                isFocusable = false
                setOnClickListener(null)
                if (loadedApps.isNotEmpty()) {
                    setText(R.string.cmod_no_matching_apps)
                } else {
                    setText(if (uiStore.accessControlSystemApp) R.string.cmod_no_apps else R.string.cmod_no_user_apps)
                }
                visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
            }
            refreshSelectionCount()
        }
    }

    fun selectAllVisible() {
        applyLoadedPackageSelection(selected, loadedApps.map(AppInfo::packageName), AccessControlBatchAction.Select)
        updateSelectedRows()
    }

    fun clearVisible() {
        applyLoadedPackageSelection(selected, loadedApps.map(AppInfo::packageName), AccessControlBatchAction.Clear)
        updateSelectedRows()
    }

    fun invertVisible() {
        applyLoadedPackageSelection(selected, loadedApps.map(AppInfo::packageName), AccessControlBatchAction.Invert)
        updateSelectedRows()
    }

    fun rebindSelection() {
        adapter.rebindAll()
        refreshSelectionCount()
    }

    private fun updateSelectedRows() {
        adapter.rebindAll()
        refreshSelectionCount()
    }

    private fun openOptions() {
        val screen = preferenceScreen(context) {
            switch(
                value = uiStore::accessControlSystemApp,
                title = R.string.system_apps,
            ) {
                listener = OnChangedListener { requests.trySend(Request.ReloadApps) }
            }

            switch(
                value = uiStore::accessControlReverse,
                title = R.string.reverse,
            ) {
                listener = OnChangedListener { requests.trySend(Request.ReloadApps) }
            }

            val sorting = clickable(title = R.string.sort)
            sorting.clicked {
                    val sorts = AppInfoSort.values()
                    context.selectDialog(
                        context.getText(R.string.sort),
                        listOf(R.string.name, R.string.package_name, R.string.install_time, R.string.update_time)
                            .map(context::getText),
                        sorts.indexOf(uiStore.accessControlSort),
                    ) { index ->
                        uiStore.accessControlSort = sorts[index]
                        sorting.summary = context.getText(listOf(R.string.name, R.string.package_name, R.string.install_time, R.string.update_time)[index])
                        requests.trySend(Request.ReloadApps)
                    }.show()
            }
            sorting.summary = context.getText(
                listOf(R.string.name, R.string.package_name, R.string.install_time, R.string.update_time)[
                    AppInfoSort.values().indexOf(uiStore.accessControlSort).coerceAtLeast(0)
                ]
            )

            clickable(title = R.string.import_from_clipboard) {
                clicked { requests.trySend(Request.Import) }
            }
            clickable(title = R.string.export_to_clipboard) {
                clicked { requests.trySend(Request.Export) }
            }
            note(R.string.cmod_apps_selection_note)
        }

        (context as? SectionHost)?.openSection(
            context.getText(R.string.cmod_selection_options),
            screen.root.scrollable(),
        )
    }

    suspend fun rebindAll() {
        adapter.rebindAll()
        withContext(Dispatchers.Main) { refreshSelectionCount() }
    }

    init {
        val modeScreen = preferenceScreen(context) {
            accessControlModePreference = accessControlMode(serviceStore)
        }
        binding.modeContainer.addView(modeScreen.root)
        updateServiceState(serviceRunning)

        // Leave room for the results when the keyboard takes up most of a small screen.
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val ime = WindowInsetsCompat.Type.ime()
            val typing = insets.isVisible(ime)
            val occupied = insets.getInsets(ime or WindowInsetsCompat.Type.systemBars())
            val visibleHeight = view.rootView.height - occupied.top - occupied.bottom
            compactSearch = typing && visibleHeight < 380 * view.resources.displayMetrics.density
            binding.modeHeader.isVisible = !typing
            updateListControls()
            insets
        }
        binding.appsContainer.layoutParams = binding.appsContainer.layoutParams.apply {
            height = (context.resources.configuration.screenHeightDp * .38f)
                .roundToInt().coerceIn(180, 360).times(context.resources.displayMetrics.density).roundToInt()
        }
        binding.recyclerList.applyLinearAdapter(context, adapter)
        updateListControls()
        binding.optionsView.setOnClickListener { openOptions() }
        binding.selectAll.setOnClickListener { requests.trySend(Request.SelectAll) }
        binding.selectNone.setOnClickListener { requests.trySend(Request.SelectNone) }
        binding.selectInvert.setOnClickListener { requests.trySend(Request.SelectInvert) }
        binding.searchClear.setOnClickListener { binding.searchView.text?.clear() }
        binding.searchView.addTextChangedListener { editable ->
            query = editable?.toString().orEmpty()
            binding.searchClear.visibility = if (query.isBlank()) View.GONE else View.VISIBLE
            filterJob?.cancel()
            filterJob = launch { renderApps() }
        }
        binding.searchView.setOnEditorActionListener { view, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                context.getSystemService<InputMethodManager>()?.hideSoftInputFromWindow(view.windowToken, 0)
                view.clearFocus()
                true
            } else {
                false
            }
        }
        refreshSelectionCount()
    }
}
