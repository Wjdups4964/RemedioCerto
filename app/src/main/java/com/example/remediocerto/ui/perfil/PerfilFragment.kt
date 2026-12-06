package com.example.remediocerto.ui.perfil

import android.content.DialogInterface
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.example.remediocerto.R
import com.example.remediocerto.alarm.AlarmeScheduler
import com.example.remediocerto.data.model.DadosPessoais
import com.example.remediocerto.data.model.Sexo
import com.example.remediocerto.data.repository.AuthRepository
import com.example.remediocerto.data.repository.ErroAuth
import com.example.remediocerto.databinding.FragmentPerfilBinding
import com.example.remediocerto.ui.entrada.EntradaActivity
import com.example.remediocerto.util.coletar
import com.example.remediocerto.util.formatarData
import com.example.remediocerto.util.idadeEm
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointBackward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class PerfilFragment : Fragment() {

    private var _binding: FragmentPerfilBinding? = null
    private val binding get() = _binding!!

    private val viewModel: PerfilViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPerfilBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.tvEmail.text = getString(R.string.perfil_conta, AuthRepository().emailAtual.orEmpty())

        coletar(viewModel.dados) { dados ->
            if (dados != null && !viewModel.formularioPreenchido) {
                preencher(dados)
                viewModel.formularioPreenchido = true
            }
        }
        coletar(viewModel.nascimento) { mostrarNascimento(it) }

        binding.etNome.doAfterTextChanged { binding.tilNome.error = null }
        binding.etNascimento.setOnClickListener { abrirSeletorDeData() }
        binding.btnSalvar.setOnClickListener { salvar() }
        binding.btnExcluirConta.setOnClickListener { confirmarExclusaoDaConta() }
    }

    private fun preencher(d: DadosPessoais) {
        binding.etNome.setText(d.nome)
        binding.etContato.setText(d.contatoEmergencia)
        binding.rgSexo.check(
            when (d.sexo) {
                Sexo.FEMININO -> R.id.rbFeminino
                Sexo.MASCULINO -> R.id.rbMasculino
                Sexo.OUTRO -> R.id.rbOutro
                Sexo.NAO_INFORMADO -> R.id.rbNaoInformar
            }
        )
        viewModel.definirNascimento(d.nascimentoEm)
    }

    private fun mostrarNascimento(utcMs: Long) {
        binding.etNascimento.setText(if (utcMs > 0L) formatarData(utcMs) else "")
        val idade = idadeEm(utcMs)
        binding.tvIdade.isVisible = idade != null
        if (idade != null) binding.tvIdade.text = getString(R.string.perfil_idade, idade)
    }

    // Modo de digitar a data (dd/mm/aaaa): mais fácil que rolar o calendário até o ano de nascimento.
    private fun abrirSeletorDeData() {
        val limite = CalendarConstraints.Builder()
            .setValidator(DateValidatorPointBackward.now())
            .build()
        val selecaoInicial = viewModel.nascimento.value.takeIf { it > 0L }
        val seletor = MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.perfil_nascimento)
            .setInputMode(MaterialDatePicker.INPUT_MODE_TEXT)
            .setCalendarConstraints(limite)
            .setSelection(selecaoInicial)
            .build()
        // O seletor devolve a data como meia-noite UTC, o mesmo formato que guardamos.
        seletor.addOnPositiveButtonClickListener { viewModel.definirNascimento(it) }
        seletor.show(childFragmentManager, "seletor_nascimento")
    }

    private fun salvar() {
        val sexo = when (binding.rgSexo.checkedRadioButtonId) {
            R.id.rbFeminino -> Sexo.FEMININO
            R.id.rbMasculino -> Sexo.MASCULINO
            R.id.rbOutro -> Sexo.OUTRO
            else -> Sexo.NAO_INFORMADO
        }
        val ok = viewModel.salvar(
            nome = binding.etNome.text?.toString().orEmpty(),
            sexo = sexo,
            contatoEmergencia = binding.etContato.text?.toString().orEmpty(),
        )
        if (!ok) {
            binding.tilNome.error = getString(R.string.erro_nome)
            binding.etNome.requestFocus()
            return
        }
        binding.btnSalvar.isEnabled = false // evita toque duplo
        Toast.makeText(requireContext(), R.string.perfil_salvo, Toast.LENGTH_SHORT).show()
        findNavController().popBackStack()
    }

    // Pede a senha e, se estiver certa, apaga a conta e os dados dela. O diálogo só fecha no fim: erro de senha
    // ou de internet aparece no próprio campo, e dá para tentar de novo ou cancelar.
    private fun confirmarExclusaoDaConta() {
        val contexto = requireContext()
        val app = contexto.applicationContext
        val visao = layoutInflater.inflate(R.layout.dialog_excluir_conta, null)
        val campo = visao.findViewById<TextInputLayout>(R.id.tilSenhaExcluir)
        val senha = visao.findViewById<TextInputEditText>(R.id.etSenhaExcluir)

        val dialogo = MaterialAlertDialogBuilder(contexto)
            .setTitle(R.string.excluir_titulo)
            .setView(visao)
            .setNegativeButton(R.string.excluir_cancelar, null)
            .setPositiveButton(R.string.excluir_confirmar, null) // o clique é tratado abaixo, para não fechar sozinho
            .create()

        dialogo.setOnShowListener {
            val confirmar = dialogo.getButton(DialogInterface.BUTTON_POSITIVE)
            val cancelar = dialogo.getButton(DialogInterface.BUTTON_NEGATIVE)
            confirmar.setTextColor(ContextCompat.getColor(contexto, R.color.rc_perdida))
            confirmar.setOnClickListener {
                val digitada = senha.text?.toString().orEmpty()
                if (digitada.isEmpty()) {
                    campo.error = getString(R.string.erro_senha_vazia)
                    return@setOnClickListener
                }
                campo.error = null
                // Enquanto apaga, nada pode ser tocado.
                dialogo.setCancelable(false)
                confirmar.isEnabled = false
                cancelar.isEnabled = false
                senha.isEnabled = false
                confirmar.setText(R.string.excluir_excluindo)

                AuthRepository().excluirConta(digitada) { erro ->
                    if (erro == null) {
                        // A conta sumiu: cancela os alarmes e volta para a tela de entrada.
                        AlarmeScheduler.cancelarTudo(app)
                        NotificationManagerCompat.from(app).cancelAll()
                        Toast.makeText(app, R.string.excluir_feito, Toast.LENGTH_LONG).show()
                        runCatching { dialogo.dismiss() }
                        app.startActivity(
                            Intent(app, EntradaActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        )
                    } else {
                        campo.error = app.getString(mensagemDoErro(erro))
                        dialogo.setCancelable(true)
                        confirmar.isEnabled = true
                        cancelar.isEnabled = true
                        senha.isEnabled = true
                        confirmar.setText(R.string.excluir_confirmar)
                    }
                }
            }
        }
        dialogo.show()
    }

    private fun mensagemDoErro(erro: ErroAuth): Int = when (erro) {
        ErroAuth.CREDENCIAIS -> R.string.excluir_erro_senha
        ErroAuth.REDE -> R.string.erro_rede
        ErroAuth.MUITAS_TENTATIVAS -> R.string.erro_muitas_tentativas
        else -> R.string.erro_generico
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
