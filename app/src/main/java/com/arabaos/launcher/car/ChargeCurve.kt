package com.arabaos.launcher.car

import com.arabaos.launcher.telemetry.DataStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Session-only power observations. Nothing interpolated across missing SOC points. */
internal data class CurvePoint(val soc: Int, val kw: Float)
internal data class CurveState(val current: List<CurvePoint> = emptyList(), val previous: List<CurvePoint> = emptyList(), val active: Boolean = false)
internal object CurvePolicy {
    fun step(state: CurveState, status: DataStatus, plugged: Boolean?, soc: Int?, kw: Float?): CurveState {
        if (status != DataStatus.LIVE) return state
        if (plugged == false) return if (state.active) state.copy(active = false) else state
        if (plugged != true || soc == null || soc !in 0..100 || kw == null || !kw.isFinite() || kw !in 0.1f..400f) return state
        val base = if (!state.active) CurveState(previous = state.current.ifEmpty { state.previous }, active = true) else state
        val points = (base.current.filterNot { it.soc == soc } + CurvePoint(soc, kw)).sortedBy { it.soc }
        return base.copy(current = points)
    }
}
internal object ChargeCurve {
    private val _state = MutableStateFlow(CurveState())
    val state = _state.asStateFlow()
    private var lastAt: Long? = null

    fun onVehicle(v: VehicleRepo.Vehicle) {
        val status = VehicleRepo.dataStatus(v)
        if (status != DataStatus.LIVE) return
        val prev = lastAt
        if (v.chargePortConnected != false && prev != null && v.readAt - prev in 0L..9_999L) return
        val old = _state.value
        val next = CurvePolicy.step(old, status, v.chargePortConnected, v.socPct, v.chargeKw)
        if (next != old) {
            _state.value = next
            lastAt = if (next.active) v.readAt else null
        }
    }
}
