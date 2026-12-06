package com.example.remediocerto.ui.historico

import android.content.Context
import com.example.remediocerto.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val local = Locale.forLanguageTag("pt-BR")
private val formatoDiaMes = DateTimeFormatter.ofPattern("dd/MM", local)
private val formatoDiaSemana = DateTimeFormatter.ofPattern("EEEE, dd/MM", local)
private val formatoDiaSemanaAno = DateTimeFormatter.ofPattern("EEEE, dd/MM/yyyy", local)

/** "Hoje, 20/11", "Ontem, 19/11" ou "Segunda-feira, 16/11" (com o ano, se for de outro ano). */
fun rotuloDoDia(contexto: Context, dia: LocalDate): String {
    val hoje = LocalDate.now()
    return when {
        dia == hoje -> contexto.getString(R.string.historico_hoje, dia.format(formatoDiaMes))
        dia == hoje.minusDays(1) -> contexto.getString(R.string.historico_ontem, dia.format(formatoDiaMes))
        else -> dia.format(if (dia.year == hoje.year) formatoDiaSemana else formatoDiaSemanaAno)
            .replaceFirstChar { it.titlecase(local) }
    }
}

/** Texto do resumo dos últimos 7 dias, igual na tela do histórico e no PDF (a segunda linha só se houve falhas). */
fun textoDoResumo(contexto: Context, resumo: ResumoSemana?): String {
    if (resumo == null) return contexto.getString(R.string.historico_sem_semana)
    val principal = contexto.resources.getQuantityString(R.plurals.historico_semana, resumo.total, resumo.tomadas, resumo.total)
    if (resumo.naoTomadas + resumo.atrasadas == 0) return principal
    return principal + "\n" + contexto.getString(R.string.historico_semana_falhas, resumo.naoTomadas, resumo.atrasadas)
}
