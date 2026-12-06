package com.example.remediocerto.ui.historico

import android.content.ClipData
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.remediocerto.R
import com.example.remediocerto.databinding.FragmentHistoricoBinding
import com.example.remediocerto.util.coletar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class HistoricoFragment : Fragment() {

    private var _binding: FragmentHistoricoBinding? = null
    private val binding get() = _binding!!

    private val viewModel: HistoricoViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHistoricoBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val adapter = HistoricoAdapter()
        binding.rvHistorico.layoutManager = LinearLayoutManager(requireContext())
        binding.rvHistorico.adapter = adapter

        coletar(viewModel.itens) { itens ->
            adapter.submitList(itens)
            binding.tvVazio.isVisible = itens.isEmpty()
            binding.btnExportarPdf.isVisible = itens.isNotEmpty()
        }
        coletar(viewModel.resumo) { resumo ->
            binding.tvAdesao.text = textoDoResumo(requireContext(), resumo)
        }
        binding.btnExportarPdf.setOnClickListener { exportarPdf() }
    }

    // Gera o PDF fora da thread principal e abre a folha de compartilhar (WhatsApp, e-mail, Drive...).
    private fun exportarPdf() {
        val itens = viewModel.itens.value
        if (itens.isEmpty()) return
        val resumo = viewModel.resumo.value
        val app = requireContext().applicationContext
        binding.btnExportarPdf.isEnabled = false // evita toque duplo enquanto gera
        viewLifecycleOwner.lifecycleScope.launch {
            val arquivo = try {
                val nome = viewModel.nomeDaPessoa()
                withContext(Dispatchers.IO) { HistoricoPdf.gerar(app, nome, itens, resumo) }
            } catch (e: CancellationException) {
                throw e // a tela foi fechada: não há mais nada a fazer
            } catch (e: Exception) {
                null
            }
            _binding?.btnExportarPdf?.isEnabled = true
            if (!isAdded) return@launch
            if (arquivo == null) {
                Toast.makeText(app, R.string.pdf_erro, Toast.LENGTH_LONG).show()
            } else {
                compartilhar(arquivo)
            }
        }
    }

    private fun compartilhar(arquivo: File) {
        val contexto = requireContext()
        val uri = FileProvider.getUriForFile(contexto, "${contexto.packageName}.fileprovider", arquivo)
        val envio = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.pdf_assunto))
            clipData = ClipData.newRawUri(arquivo.name, uri) // garante a permissão de leitura ao app escolhido
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(envio, getString(R.string.pdf_compartilhar)))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
