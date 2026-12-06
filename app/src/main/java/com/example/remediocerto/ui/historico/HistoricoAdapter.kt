package com.example.remediocerto.ui.historico

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.remediocerto.R
import com.example.remediocerto.databinding.ItemHistoricoBinding
import com.example.remediocerto.util.aplicarSituacao
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class HistoricoAdapter : ListAdapter<ItemHistorico, RecyclerView.ViewHolder>(Comparador) {

    class DiaViewHolder(val texto: TextView) : RecyclerView.ViewHolder(texto)
    class DoseViewHolder(val binding: ItemHistoricoBinding) : RecyclerView.ViewHolder(binding.root)

    private val local = Locale.forLanguageTag("pt-BR")
    private val formatoHora = DateTimeFormatter.ofPattern("HH:mm", local)

    override fun getItemViewType(position: Int) =
        if (getItem(position) is ItemHistorico.Dia) TIPO_DIA else TIPO_DOSE

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TIPO_DIA) {
            val texto = inflater.inflate(R.layout.item_historico_dia, parent, false) as TextView
            ViewCompat.setAccessibilityHeading(texto, true) // leitores de tela pulam de dia em dia
            DiaViewHolder(texto)
        } else {
            DoseViewHolder(ItemHistoricoBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is ItemHistorico.Dia -> (holder as DiaViewHolder).texto.text = rotuloDoDia(holder.itemView.context, item.dia)
            is ItemHistorico.Dose -> {
                val binding = (holder as DoseViewHolder).binding
                val dose = item.dose
                val contexto = binding.root.context
                val zona = ZoneId.systemDefault()
                val hora = Instant.ofEpochMilli(dose.previstoEm).atZone(zona).format(formatoHora)
                binding.tvNome.text = dose.nome
                binding.tvData.text = if (dose.situacao == SituacaoDose.TOMADA_COM_ATRASO && dose.registradoEm != null) {
                    val tomadaAs = Instant.ofEpochMilli(dose.registradoEm).atZone(zona).format(formatoHora)
                    contexto.getString(R.string.historico_dose_tomada_as, hora, tomadaAs)
                } else {
                    contexto.getString(R.string.historico_dose_das, hora)
                }
                binding.tvStatus.aplicarSituacao(dose.situacao)
            }
        }
    }

    private companion object {
        const val TIPO_DIA = 0
        const val TIPO_DOSE = 1
    }

    private object Comparador : DiffUtil.ItemCallback<ItemHistorico>() {
        override fun areItemsTheSame(a: ItemHistorico, b: ItemHistorico) = when {
            a is ItemHistorico.Dia && b is ItemHistorico.Dia -> a.dia == b.dia
            a is ItemHistorico.Dose && b is ItemHistorico.Dose -> a.dose.chave == b.dose.chave
            else -> false
        }

        override fun areContentsTheSame(a: ItemHistorico, b: ItemHistorico) = a == b
    }
}
