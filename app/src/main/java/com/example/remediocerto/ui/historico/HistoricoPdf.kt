package com.example.remediocerto.ui.historico

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import com.example.remediocerto.R
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Gera o PDF do histórico (A4, quantas páginas forem precisas) com o mesmo conteúdo da tela: o resumo e as
 * doses agrupadas por dia, cada uma com a situação escrita por extenso. Usa só o PdfDocument do Android,
 * sem biblioteca extra. O arquivo fica no cache do app, de onde é compartilhado (FileProvider).
 */
object HistoricoPdf {

    private const val LARGURA = 595 // A4 em pontos (1/72 de polegada)
    private const val ALTURA = 842
    private const val MARGEM = 40f
    private const val TOPO = 50f
    private const val LIMITE = ALTURA - 60f // onde o conteúdo termina; embaixo fica o rodapé

    private val local = Locale.forLanguageTag("pt-BR")
    private val formatoData = DateTimeFormatter.ofPattern("dd/MM/yyyy", local)
    private val formatoHora = DateTimeFormatter.ofPattern("HH:mm", local)

    // No papel o texto é sempre escuro: as cores do tema do app (claro ou escuro) não servem aqui.
    private const val COR_TOMADA = 0xFF1B6B3A.toInt()
    private const val COR_ATENCAO = 0xFF8A5A00.toInt()
    private const val COR_FALHA = 0xFFB3261E.toInt()

    private sealed interface Linha {
        val altura: Float

        class Titulo(val texto: String) : Linha { override val altura = 34f }
        class Texto(val texto: String, val negrito: Boolean = false) : Linha { override val altura = 18f }
        object Espaco : Linha { override val altura = 10f }
        class Dia(val texto: String) : Linha { override val altura = 30f }
        class Dose(val hora: String, val nome: String, val situacao: String, val cor: Int) : Linha { override val altura = 20f }
    }

    /** Cria o arquivo e devolve ele. Roda fora da thread principal. [nome] pode ser vazio. */
    fun gerar(
        contexto: Context,
        nome: String,
        itens: List<ItemHistorico>,
        resumo: ResumoSemana?,
        agora: Long = System.currentTimeMillis(),
    ): File {
        val zona = ZoneId.systemDefault()
        val folhas = paginar(montarLinhas(contexto, nome, itens, resumo, agora, zona))

        val pasta = File(contexto.cacheDir, PASTA).apply { mkdirs() }
        pasta.listFiles()?.forEach { it.delete() } // só o último relatório fica guardado
        val dia = Instant.ofEpochMilli(agora).atZone(zona).toLocalDate()
        val arquivo = File(pasta, "historico-remediocerto-$dia.pdf")

        val pdf = PdfDocument()
        try {
            folhas.forEachIndexed { indice, linhas ->
                val pagina = pdf.startPage(PdfDocument.PageInfo.Builder(LARGURA, ALTURA, indice + 1).create())
                desenhar(contexto, pagina.canvas, linhas, indice + 1, folhas.size)
                pdf.finishPage(pagina)
            }
            FileOutputStream(arquivo).use { pdf.writeTo(it) }
        } finally {
            pdf.close()
        }
        return arquivo
    }

    const val PASTA = "relatorios" // precisa ser o mesmo de res/xml/caminhos_arquivos.xml

    private fun montarLinhas(
        contexto: Context,
        nome: String,
        itens: List<ItemHistorico>,
        resumo: ResumoSemana?,
        agora: Long,
        zona: ZoneId,
    ): List<Linha> {
        val hoje = Instant.ofEpochMilli(agora).atZone(zona).toLocalDate()
        val linhas = mutableListOf<Linha>()
        linhas += Linha.Titulo(contexto.getString(R.string.app_name) + " · " + contexto.getString(R.string.historico_titulo))
        if (nome.isNotBlank()) linhas += Linha.Texto(contexto.getString(R.string.pdf_nome, nome), negrito = true)
        linhas += Linha.Texto(
            contexto.getString(R.string.pdf_periodo, hoje.minusDays(DIAS_HISTORICO - 1L).format(formatoData), hoje.format(formatoData))
        )
        linhas += Linha.Texto(
            contexto.getString(R.string.pdf_gerado, hoje.format(formatoData), Instant.ofEpochMilli(agora).atZone(zona).format(formatoHora))
        )
        linhas += Linha.Espaco
        textoDoResumo(contexto, resumo).lines().forEach { linhas += Linha.Texto(it, negrito = true) }
        linhas += Linha.Espaco

        for (item in itens) {
            when (item) {
                is ItemHistorico.Dia -> linhas += Linha.Dia(rotuloDoDia(contexto, item.dia))
                is ItemHistorico.Dose -> linhas += linhaDaDose(contexto, item.dose, zona)
            }
        }
        return linhas
    }

    private fun linhaDaDose(contexto: Context, dose: DoseHistorico, zona: ZoneId): Linha.Dose {
        val hora = Instant.ofEpochMilli(dose.previstoEm).atZone(zona).format(formatoHora)
        var situacao = contexto.getString(
            when (dose.situacao) {
                SituacaoDose.TOMADA -> R.string.status_tomada
                SituacaoDose.TOMADA_COM_ATRASO -> R.string.status_tomada_atraso
                SituacaoDose.ADIADA -> R.string.status_adiada
                SituacaoDose.ATRASADA -> R.string.status_atrasada
                SituacaoDose.NAO_TOMADA -> R.string.status_nao_tomada
            }
        )
        if (dose.situacao == SituacaoDose.TOMADA_COM_ATRASO && dose.registradoEm != null) {
            situacao += " (" + Instant.ofEpochMilli(dose.registradoEm).atZone(zona).format(formatoHora) + ")"
        }
        val cor = when (dose.situacao) {
            SituacaoDose.TOMADA -> COR_TOMADA
            SituacaoDose.TOMADA_COM_ATRASO, SituacaoDose.ADIADA -> COR_ATENCAO
            SituacaoDose.ATRASADA, SituacaoDose.NAO_TOMADA -> COR_FALHA
        }
        return Linha.Dose(hora, dose.nome, situacao, cor)
    }

    /** Reparte as linhas em páginas, sem deixar o título de um dia sozinho no fim da página. */
    private fun paginar(linhas: List<Linha>): List<List<Linha>> {
        val folhas = mutableListOf<List<Linha>>()
        var atual = mutableListOf<Linha>()
        var y = TOPO
        for (linha in linhas) {
            val precisa = linha.altura + if (linha is Linha.Dia) 20f else 0f // título + pelo menos uma dose
            if (y + precisa > LIMITE && atual.isNotEmpty()) {
                folhas += atual
                atual = mutableListOf()
                y = TOPO
            }
            if (linha === Linha.Espaco && atual.isEmpty()) continue // sem espaço em branco no topo da página
            atual += linha
            y += linha.altura
        }
        if (atual.isNotEmpty()) folhas += atual
        return folhas
    }

    private fun desenhar(contexto: Context, canvas: Canvas, linhas: List<Linha>, numero: Int, total: Int) {
        fun tinta(tamanho: Float, negrito: Boolean = false, cor: Int = Color.BLACK) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = tamanho
            color = cor
            typeface = if (negrito) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        val titulo = tinta(20f, negrito = true)
        val texto = tinta(12f)
        val textoNegrito = tinta(12f, negrito = true)
        val dia = tinta(13f, negrito = true)
        val dose = tinta(12f)
        val rodape = tinta(9f, cor = 0xFF555555.toInt())
        val fundoDia = Paint().apply { color = 0xFFE8EEEE.toInt() }
        val divisoria = Paint().apply { color = 0xFFDDDDDD.toInt(); strokeWidth = 0.7f }

        var y = TOPO
        for (linha in linhas) {
            when (linha) {
                is Linha.Titulo -> canvas.drawText(linha.texto, MARGEM, y + 22f, titulo)
                is Linha.Texto -> canvas.drawText(linha.texto, MARGEM, y + 13f, if (linha.negrito) textoNegrito else texto)
                Linha.Espaco -> Unit
                is Linha.Dia -> {
                    canvas.drawRect(MARGEM, y + 4f, LARGURA - MARGEM, y + 26f, fundoDia)
                    canvas.drawText(linha.texto, MARGEM + 8f, y + 20f, dia)
                }
                is Linha.Dose -> {
                    val direita = LARGURA - MARGEM - 8f
                    val situacao = tinta(11f, negrito = true, cor = linha.cor)
                    val larguraSituacao = situacao.measureText(linha.situacao)
                    val colunaNome = MARGEM + 62f
                    val larguraNome = (direita - larguraSituacao - 12f - colunaNome).coerceAtLeast(40f)
                    canvas.drawText(linha.hora, MARGEM + 8f, y + 14f, dose)
                    canvas.drawText(TextUtils.ellipsize(linha.nome, dose, larguraNome, TextUtils.TruncateAt.END).toString(), colunaNome, y + 14f, dose)
                    canvas.drawText(linha.situacao, direita - larguraSituacao, y + 14f, situacao)
                    canvas.drawLine(MARGEM, y + 19.5f, LARGURA - MARGEM, y + 19.5f, divisoria)
                }
            }
            y += linha.altura
        }
        canvas.drawText(contexto.getString(R.string.pdf_rodape, numero, total), MARGEM, ALTURA - 30f, rodape)
    }
}
