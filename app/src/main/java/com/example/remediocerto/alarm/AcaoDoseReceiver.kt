package com.example.remediocerto.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log

/** Recebe os botões "Tomei" e "Adiar" da notificação do alarme (funciona com a tela bloqueada). */
class AcaoDoseReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val lembrete = intent.lerLembrete()
        Log.i(AlarmeScheduler.TAG, "botão da notificação: ${intent.action} (${lembrete?.nome})")
        // Silenciar só para o som: a dose continua esperando Tomei ou Adiar.
        if (intent.action == AcaoDose.ACAO_SILENCIAR) {
            AlarmeService.silenciar()
            return
        }
        if (lembrete == null) return
        // Dá uns segundos para o registro ser gravado antes de o Android encerrar este receptor.
        val pendente = goAsync()
        when (intent.action) {
            AcaoDose.ACAO_TOMEI -> AcaoDose.tomei(context, lembrete)
            AcaoDose.ACAO_ADIAR -> AcaoDose.adiar(context, lembrete, intent.adiamentoMin())
        }
        Handler(Looper.getMainLooper()).postDelayed({ pendente.finish() }, 3_000)
    }
}
