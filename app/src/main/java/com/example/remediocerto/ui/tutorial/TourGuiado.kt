package com.example.remediocerto.ui.tutorial

import android.graphics.RectF
import android.os.Bundle
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.annotation.IdRes
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnLayout
import com.example.remediocerto.R
import com.example.remediocerto.databinding.ViewTourBinding
import com.example.remediocerto.util.Tutorial
import com.google.android.material.bottomnavigation.BottomNavigationView

/**
 * Um passo do tutorial.
 *
 * @param irPara aba que abre antes de mostrar o passo (null: continua na tela em que está).
 * @param destacarAba se a aba [irPara] fica iluminada na barra de baixo.
 */
class PassoDoTour(
    @IdRes val irPara: Int?,
    val destacarAba: Boolean,
    @StringRes val titulo: Int,
    @StringRes val texto: Int,
)

/**
 * Tutorial guiado: passa pelas telas de verdade do app, uma por uma. A cada passo abre a aba, escurece o
 * resto da tela, ilumina a aba da vez e mostra um cartão fixo, no alto, com a explicação.
 *
 * A camada fica por cima da MainActivity (dentro de android.R.id.content), então não é uma tela à parte.
 */
class TourGuiado(
    private val activity: AppCompatActivity,
    private val barraInferior: BottomNavigationView,
    private val passos: List<PassoDoTour>,
) {
    private var camada: ViewTourBinding? = null
    private var passo = 0

    // Aba em que a pessoa estava quando abriu o tutorial; volta para ela ao terminar.
    private var origem = 0

    // Só no primeiro acesso: o que fazer quando o tutorial termina (pedir as permissões dos avisos).
    private var aoTerminar: (() -> Unit)? = null

    // Altura do maior texto do tutorial, medida para a largura atual da tela. A área do texto usa sempre
    // essa altura, então a caixa tem o mesmo tamanho em todos os passos.
    private var alturaDoMaiorTexto = 0
    private var larguraMedida = 0

    val ativo: Boolean get() = camada != null

    // O botão "voltar" do celular volta um passo; no primeiro, fecha o tutorial.
    private val voltarDoCelular = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            if (passo > 0) mostrar(passo - 1) else terminar()
        }
    }

    // Se a barra de baixo mudar de lugar (girar a tela, letras maiores), o destaque acompanha.
    private val seguirBarra = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> posicionar() }

    init {
        activity.onBackPressedDispatcher.addCallback(activity, voltarDoCelular)
    }

    fun iniciar(aoTerminar: (() -> Unit)? = null) {
        if (ativo) return
        // Marca já ao abrir: se a pessoa sair no meio, ele não volta sozinho. Para rever, é só abrir em Ajustes.
        Tutorial.marcarVisto(activity)
        origem = barraInferior.selectedItemId
        this.aoTerminar = aoTerminar
        abrirCamada()
        mostrar(0)
    }

    /** Guarda o passo atual para o tutorial continuar de onde parou se a tela girar. */
    fun salvarEstado(estado: Bundle) {
        if (!ativo) return
        estado.putInt(CHAVE_PASSO, passo)
        estado.putInt(CHAVE_ORIGEM, origem)
        estado.putBoolean(CHAVE_PRIMEIRO_ACESSO, aoTerminar != null)
    }

    fun restaurarEstado(estado: Bundle, aoTerminarNoPrimeiroAcesso: () -> Unit) {
        val salvo = estado.getInt(CHAVE_PASSO, -1)
        if (salvo < 0 || ativo) return
        origem = estado.getInt(CHAVE_ORIGEM, 0)
        aoTerminar = if (estado.getBoolean(CHAVE_PRIMEIRO_ACESSO)) aoTerminarNoPrimeiroAcesso else null
        abrirCamada()
        mostrar(salvo)
    }

    private fun abrirCamada() {
        val conteudo = activity.findViewById<ViewGroup>(android.R.id.content)
        val nova = ViewTourBinding.inflate(activity.layoutInflater, conteudo, false)
        nova.btnProximo.setOnClickListener { if (passo == passos.lastIndex) terminar() else mostrar(passo + 1) }
        nova.btnAnterior.setOnClickListener { mostrar(passo - 1) }
        nova.btnPular.setOnClickListener { terminar() }
        // O cartão fica logo abaixo da barra de status, no mesmo lugar em todos os passos.
        ViewCompat.setOnApplyWindowInsetsListener(nova.root) { _, insets ->
            val margem = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top + dp(16)
            val params = nova.cartao.layoutParams as ViewGroup.MarginLayoutParams
            if (params.topMargin != margem) {
                params.topMargin = margem
                nova.cartao.layoutParams = params
            }
            insets
        }
        conteudo.addView(nova.root)
        camada = nova
        voltarDoCelular.isEnabled = true
        barraInferior.addOnLayoutChangeListener(seguirBarra)
    }

    private fun mostrar(novo: Int) {
        val c = camada ?: return
        passo = novo.coerceIn(0, passos.lastIndex)
        val atual = passos[passo]
        val ultimo = passo == passos.lastIndex

        atual.irPara?.let { barraInferior.selectedItemId = it }

        c.tvPasso.text = activity.getString(R.string.tutorial_passo, passo + 1, passos.size)
        preencherTexto(c, atual)
        // "Pular" fica invisível (e não "gone") no último passo para a linha de cima não mudar de altura.
        // "Voltar" some de vez no primeiro passo: a caixa só encurta por baixo, e o "Próximo" não sai do lugar.
        c.btnPular.visibility = if (ultimo) View.INVISIBLE else View.VISIBLE
        c.btnAnterior.visibility = if (passo > 0) View.VISIBLE else View.GONE
        c.btnProximo.setText(if (ultimo) R.string.tutorial_concluir else R.string.tutorial_proximo)

        // Espera a tela ser medida para saber o tamanho da caixa e onde está a aba.
        c.root.doOnLayout {
            ajustarAlturaDoTexto()
            posicionar()
        }
    }

    private fun preencherTexto(c: ViewTourBinding, passo: PassoDoTour) {
        c.tvTitulo.setText(passo.titulo)
        c.tvTexto.setText(passo.texto)
    }

    /**
     * Mede o título e o texto de todos os passos e fixa a altura da área do texto na do maior. Assim a caixa
     * cabe o maior texto do tutorial e não muda de tamanho (nem move os botões) de um passo para outro.
     * Em telas pequenas ou com letras muito grandes, a área é limitada a 40% da tela e passa a rolar.
     */
    private fun ajustarAlturaDoTexto() {
        val c = camada ?: return
        // Largura do texto: tela, menos as margens do cartão (16dp de cada lado) e o espaço interno (20dp).
        val largura = c.root.width - dp(32) - dp(40)
        if (largura <= 0) return

        if (largura != larguraMedida) {
            var maior = 0
            for (p in passos) {
                preencherTexto(c, p)
                c.conteudoDoTexto.measure(
                    MeasureSpec.makeMeasureSpec(largura, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
                )
                maior = maxOf(maior, c.conteudoDoTexto.measuredHeight)
            }
            preencherTexto(c, passos[passo])
            alturaDoMaiorTexto = maior + dp(2)
            larguraMedida = largura
        }

        val altura = minOf(alturaDoMaiorTexto, (c.root.height * 0.4f).toInt())
        val params = c.areaDoTexto.layoutParams
        if (params.height != altura) {
            params.height = altura
            c.areaDoTexto.layoutParams = params
        }
    }

    /** Põe o destaque em volta da aba do passo (ou tira o destaque, nos passos sem aba). */
    private fun posicionar() {
        val c = camada ?: return
        val atual = passos[passo]
        val aba = if (atual.destacarAba) atual.irPara?.let { barraInferior.findViewById<View>(it) } else null

        if (aba == null || !aba.isShown) {
            c.spotlight.alvo = null
            return
        }
        val naTela = IntArray(2)
        val daCamada = IntArray(2)
        aba.getLocationInWindow(naTela)
        c.root.getLocationInWindow(daCamada)
        val folga = dp(6)
        val esquerda = (naTela[0] - daCamada[0] - folga).toFloat()
        val topo = (naTela[1] - daCamada[1] - folga).toFloat()
        c.spotlight.alvo = RectF(esquerda, topo, esquerda + aba.width + 2 * folga, topo + aba.height + 2 * folga)
    }

    private fun terminar() {
        val c = camada ?: return
        barraInferior.removeOnLayoutChangeListener(seguirBarra)
        voltarDoCelular.isEnabled = false
        (c.root.parent as? ViewGroup)?.removeView(c.root)
        camada = null

        // Volta para a aba em que a pessoa estava.
        if (origem != 0) barraInferior.selectedItemId = origem

        val depois = aoTerminar
        aoTerminar = null
        depois?.invoke()
    }

    private fun dp(valor: Int) = (valor * activity.resources.displayMetrics.density).toInt()

    companion object {
        private const val CHAVE_PASSO = "tour_passo"
        private const val CHAVE_ORIGEM = "tour_origem"
        private const val CHAVE_PRIMEIRO_ACESSO = "tour_primeiro_acesso"

        val PASSOS_USO_PROPRIO = listOf(
            PassoDoTour(R.id.hojeFragment, false, R.string.tour_boas_vindas_titulo, R.string.tour_boas_vindas_texto),
            PassoDoTour(R.id.medicamentosFragment, true, R.string.tour_remedios_titulo, R.string.tour_remedios_texto),
            PassoDoTour(R.id.hojeFragment, true, R.string.tour_hoje_titulo, R.string.tour_hoje_texto),
            PassoDoTour(null, false, R.string.tour_alarme_titulo, R.string.tour_alarme_texto),
            PassoDoTour(R.id.historicoFragment, true, R.string.tour_historico_titulo, R.string.tour_historico_texto),
            PassoDoTour(R.id.configuracoesFragment, true, R.string.tour_ajustes_titulo, R.string.tour_ajustes_texto),
            PassoDoTour(null, false, R.string.tour_acompanhar_titulo, R.string.tour_acompanhar_texto),
        )

        val PASSOS_ACOMPANHANTE = listOf(
            PassoDoTour(R.id.acompanhamentoFragment, false, R.string.tour_boas_vindas_titulo, R.string.tour_boas_vindas_acomp_texto),
            PassoDoTour(R.id.acompanhamentoFragment, true, R.string.tour_acompanhamento_titulo, R.string.tour_acompanhamento_texto),
            PassoDoTour(R.id.configuracoesFragment, true, R.string.tour_ajustes_titulo, R.string.tour_ajustes_acomp_texto),
        )
    }
}
