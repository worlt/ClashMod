package com.github.kr328.clash.design

import android.content.Context
import android.view.View
import androidx.core.view.isVisible
import com.github.kr328.clash.design.adapter.ProfileProviderAdapter
import com.github.kr328.clash.design.databinding.DesignNewProfileBinding
import com.github.kr328.clash.design.model.ProfileProvider
import com.github.kr328.clash.design.util.*

class NewProfileDesign(context: Context) : Design<NewProfileDesign.Request>(context) {
    sealed class Request {
        data class Create(val provider: ProfileProvider) : Request()
        data class OpenDetail(val provider: ProfileProvider.External) : Request()
        data class LaunchScanner(val provider: ProfileProvider.QR) : Request()
    }

    private val binding = DesignNewProfileBinding
        .inflate(context.layoutInflater, context.root, false)
    private val primaryAdapter = ProfileProviderAdapter(context, this::requestCreate, this::requestDetail)
    private val externalAdapter = ProfileProviderAdapter(context, this::requestCreate, this::requestDetail)

    override val root: View
        get() = binding.root

    suspend fun patchProviders(providers: List<ProfileProvider>) {
        val primary = providers.filterNot { it is ProfileProvider.External }
        val external = providers.filterIsInstance<ProfileProvider.External>()

        primaryAdapter.apply {
            patchDataSet(this::providers, primary)
        }
        externalAdapter.apply {
            patchDataSet(this::providers, external)
        }
        binding.compatibleHeading.isVisible = external.isNotEmpty()
        binding.compatibleGroup.isVisible = external.isNotEmpty()
    }

    init {
        binding.self = this

        bindProviderList(binding.mainList, primaryAdapter)
        bindProviderList(binding.externalList, externalAdapter)
    }

    private fun bindProviderList(
        list: com.github.kr328.clash.design.view.AppRecyclerView,
        adapter: ProfileProviderAdapter,
    ) {
        list.applyLinearAdapter(context, adapter)
        list.addItemDecoration(androidx.recyclerview.widget.DividerItemDecoration(context, 1).apply {
            setDrawable(requireNotNull(context.getDrawable(R.drawable.cmod_line)))
        })
    }

    private fun requestCreate(provider: ProfileProvider) {
        if (provider is ProfileProvider.QR) {
            requests.trySend(Request.LaunchScanner(provider))
        } else {
            requests.trySend(Request.Create(provider))
        }

    }

    private fun requestDetail(provider: ProfileProvider): Boolean {
        if (provider !is ProfileProvider.External) return false

        requests.trySend(Request.OpenDetail(provider))

        return true
    }
}
