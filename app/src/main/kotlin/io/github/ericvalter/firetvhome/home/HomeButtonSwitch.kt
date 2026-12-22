package io.github.ericvalter.firetvhome.home

import android.Manifest.permission.WRITE_SECURE_SETTINGS
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.provider.Settings.Secure
import io.github.ericvalter.firetvhome.domain.ServiceList

/** Liga e desliga um serviço de acessibilidade do app, por padrão o do botão Home. */
class HomeButtonSwitch(private val context: Context, serviceClass: Class<*> = HomeButtonService::class.java) {
    private val service = ComponentName(context, serviceClass).flattenToString()

    val isAllowed: Boolean
        get() = context.checkSelfPermission(WRITE_SECURE_SETTINGS) == PERMISSION_GRANTED

    val isOn: Boolean
        get() = ServiceList.contains(current(), service)

    fun set(on: Boolean) {
        val updated = if (on) ServiceList.with(current(), service) else ServiceList.without(current(), service)
        Secure.putString(context.contentResolver, Secure.ENABLED_ACCESSIBILITY_SERVICES, updated)
        if (on) Secure.putInt(context.contentResolver, Secure.ACCESSIBILITY_ENABLED, 1)
    }

    private fun current(): String? =
        Secure.getString(context.contentResolver, Secure.ENABLED_ACCESSIBILITY_SERVICES)
}
