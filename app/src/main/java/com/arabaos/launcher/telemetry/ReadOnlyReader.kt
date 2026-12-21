package com.arabaos.launcher.telemetry

import android.os.SystemClock

/** Araç özelliklerine salt okunur erişim. Bilerek yazma yöntemi yoktur. */
interface ReadOnlyVehicleBackend {
    /** Değer yoksa null; özellik araçta yoksa UnsupportedOperationException */
    fun read(propertyId: Int, areaId: Int): Any?
}

class ReadOnlyReader(
    private val backend: ReadOnlyVehicleBackend,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
    /** Teşhis ekranındaki hata açıklaması için */
    private val onError: (Int, Throwable) -> Unit = { _, _ -> },
) {
    fun read(propertyId: Int, areaId: Int = 0, sourceStatus: DataStatus): VehicleValue<Any> {
        val now = clock()
        fun fail(e: Throwable, s: DataStatus): VehicleValue<Any> { onError(propertyId, e); return VehicleValue(null, s, now) }
        return try {
            val result = backend.read(propertyId, areaId)
            VehicleValue(result, if (result == null) DataStatus.UNAVAILABLE else sourceStatus, now)
        } catch (e: SecurityException) { fail(e, DataStatus.PERMISSION_DENIED)
        } catch (e: UnsupportedOperationException) { fail(e, DataStatus.UNSUPPORTED)
        } catch (e: Exception) { fail(e, DataStatus.UNAVAILABLE) }
    }
}
