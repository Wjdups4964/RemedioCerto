package com.example.remediocerto.ui.acompanhamento

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.remediocerto.R
import com.example.remediocerto.databinding.FragmentAcompanhamentoBinding
import com.example.remediocerto.ui.hoje.DoseDiaAdapter
import com.example.remediocerto.util.coletar
import com.google.android.material.chip.Chip

/**
 * Visão do familiar: as doses do dia do idoso vinculado, em modo somente leitura. Se acompanha mais de uma
 * pessoa, há uma opção para cada uma no alto da tela.
 * Sem vínculo, a tela explica como vincular (Configurações > Vínculo).
 */
class AcompanhamentoFragment : Fragment() {

    private var _binding: FragmentAcompanhamentoBinding? = null
    private val binding get() = _binding!!

    private val viewModel: AcompanhamentoViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAcompanhamentoBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val adapter = DoseDiaAdapter(somenteLeitura = true)
        binding.rvDoses.layoutManager = LinearLayoutManager(requireContext())
        binding.rvDoses.adapter = adapter

        coletar(viewModel.dosesDeHoje) {
            adapter.submitList(it)
            atualizarVazio()
        }
        coletar(viewModel.idosoAtual) { idoso ->
            val temIdoso = idoso != null
            binding.tvIdoso.isVisible = temIdoso
            binding.tvSomenteLeitura.isVisible = temIdoso
            binding.rvDoses.isVisible = temIdoso
            // Só diz "você não acompanha ninguém" depois que a lista chegou (evita piscar ao abrir a tela).
            binding.grupoSemVinculo.isVisible = !temIdoso && viewModel.idosos.value != null
            if (idoso != null) binding.tvIdoso.text = getString(R.string.acompanhamento_acompanhando, idoso.idosoNome)
            atualizarVazio()
            atualizarSeletor()
        }
        coletar(viewModel.idosos) { lista ->
            binding.grupoSemVinculo.isVisible = lista != null && lista.isEmpty()
            atualizarSeletor()
        }
        binding.btnIrParaVinculo.setOnClickListener {
            findNavController().navigate(R.id.action_acompanhamento_to_vinculo)
        }
    }

    /** Uma opção (chip) por pessoa acompanhada, para trocar de pessoa com um toque. Só aparece com 2 ou mais. */
    private fun atualizarSeletor() {
        val lista = viewModel.idosos.value.orEmpty()
        val atual = viewModel.idosoAtual.value
        val grupo = binding.chipsIdosos
        val mostrar = lista.size > 1
        binding.tvEscolher.isVisible = mostrar
        binding.rolagemIdosos.isVisible = mostrar
        if (!mostrar) return

        // Só refaz as opções se as pessoas mudaram; senão apenas marca a que está na tela.
        val iguais = grupo.childCount == lista.size && lista.withIndex().all { (i, vinculo) ->
            val chip = grupo.getChildAt(i) as Chip
            chip.tag == vinculo.idosoUid && chip.text.toString() == vinculo.idosoNome
        }
        if (!iguais) {
            grupo.setOnCheckedStateChangeListener(null)
            grupo.removeAllViews()
            lista.forEach { vinculo ->
                val chip = layoutInflater.inflate(R.layout.item_chip_idoso, grupo, false) as Chip
                chip.id = View.generateViewId()
                chip.tag = vinculo.idosoUid
                chip.text = vinculo.idosoNome
                grupo.addView(chip)
            }
            grupo.setOnCheckedStateChangeListener { g, ids ->
                val uid = ids.firstOrNull()?.let { g.findViewById<View>(it)?.tag as? String }
                if (uid != null) viewModel.escolher(uid)
            }
        }
        val chipAtual = grupo.children.firstOrNull { it.tag == atual?.idosoUid } as? Chip
        if (chipAtual != null && !chipAtual.isChecked) chipAtual.isChecked = true
    }

    private fun atualizarVazio() {
        val vinculado = viewModel.idosoAtual.value != null
        binding.tvSemDoses.isVisible = vinculado && viewModel.dosesDeHoje.value.isEmpty()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
