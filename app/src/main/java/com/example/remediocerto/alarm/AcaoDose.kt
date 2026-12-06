package com.example.remediocerto.alarm

import android.content.Context
import android.util.Log
import com.example.remediocerto.data.Repositorios
import com.example.remediocerto.data.model.RegistroDose
import com.example.remediocerto.data.model.StatusDose
import com.example.remediocerto.notification.NotificacaoHelper

/**
 * O que acontece quando a pessoa toca em "Tomei" ou "Adiar" no alarme (tela cheia ou botões da notificação).
 * Grava no cache do celular na hora (funciona sem internet) e o Firestore sincroniza depois.
 */
object AcaoDose {
    const val ACAO_TOMEI = "com.example.remediocerto.DOSE_TOMEI"
    const val ACAO_ADIAR = "com.example.remediocerto.DOSE_ADIAR"
    const val ACAO_SILENCIAR = "com.example.remediocerto.DOSE_SILENCIAR"

    fun tomei(context: Context, lembrete: Lembrete) {
        // Primeiro tira o aviso da tela e para o som: a pessoa vê na hora que o toque funcionou, mesmo que
        // o registro da dose demore ou falhe (sem internet o Firestore grava no celular e sincroniza depois).
        NotificacaoHelper.cancelar(context, lembrete.idNotificacao)
        AgendaLocal.marcarRespondido(context, lembrete.codigo)
        AlarmeScheduler.cancelarAdiamento(context, lembrete.idNotificacao)
        registrar(lembrete, StatusDose.TOMADA)
        Log.i(AlarmeScheduler.TAG, "Tomei: ${lembrete.nome} às ${lembrete.hora}")
    }

    /** Registra o adiamento e agenda um novo alarme para daqui a [minutos] minutos. */
    fun adiar(context: Context, lembrete: Lembrete, minutos: Int) {
        NotificacaoHelper.cancelar(context, lembrete.idNotificacao)
        AgendaLocal.marcarRespondido(context, lembrete.codigo)
        // Silenciou e adiou: se a pessoa pediu em Configurações, o alarme repetido só vibra, sem som.
        val semSom = AgendaLocal.manterSilenciadoAoAdiar(context) &&
            (lembrete.semSom || AgendaLocal.foiSilenciado(context, lembrete.idNotificacao))
        AlarmeScheduler.agendarAdiamento(context, lembrete, minutos, semSom)
        registrar(lembrete, StatusDose.ADIADA)
        Log.i(AlarmeScheduler.TAG, "Adiar $minutos min: ${lembrete.nome} às ${lembrete.hora} (sem som: $semSom)")
    }

    private fun registrar(lembrete: Lembrete, status: StatusDose) {
        runCatching {
            Repositorios.doses.registrar(
                RegistroDose(
                    medicamentoId = lembrete.medicamentoId,
                    medicamentoNome = lembrete.nome,
                    previstoEm = lembrete.previstoEm,
                    registradoEm = System.currentTimeMillis(),
                    status = status,
                )
            )
        }.onFailure { Log.e(AlarmeScheduler.TAG, "Não foi possível registrar a dose", it) }
    }
}
