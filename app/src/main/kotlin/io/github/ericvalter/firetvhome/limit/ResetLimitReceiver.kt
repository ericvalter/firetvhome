package io.github.ericvalter.firetvhome.limit

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Saída de emergência pelo computador, para senha esquecida ou bloqueio com defeito.
 * O manifesto só aceita quem tem a permissão DUMP: o adb e o próprio sistema.
 */
class ResetLimitReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        LimitStore.of(context).turnOffAndForgetPin()
        TimeLimitService.refresh()
        if (isOrderedBroadcast) resultData = "Limite desligado e senha apagada"
    }
}
