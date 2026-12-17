package com.github.kr328.clash.design.model

import com.github.kr328.clash.core.model.Provider

class ProviderState(val provider: Provider) {
    var updatedAt = provider.updatedAt
    var updating = false
    var failed = false
    val inline get() = provider.vehicleType == Provider.VehicleType.Inline
    val canUpdate get() = !inline && !updating
}
