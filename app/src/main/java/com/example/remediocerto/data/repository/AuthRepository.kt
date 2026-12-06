package com.example.remediocerto.data.repository

import com.example.remediocerto.data.model.Perfil
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.example.remediocerto.util.aguardar
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/** Motivos de falha que a tela sabe explicar em português. */
enum class ErroAuth { CREDENCIAIS, EMAIL_EM_USO, SENHA_FRACA, REDE, MUITAS_TENTATIVAS, OUTRO }

/**
 * Conta do usuário: cadastro e login com e-mail e senha (Firebase Authentication).
 * O e-mail só é considerado válido depois que a pessoa toca no link enviado para a caixa de entrada.
 * Os callbacks rodam na thread principal; "null" no erro significa sucesso.
 */
class AuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
) {
    init {
        auth.useAppLanguage() // e-mails de confirmação e de nova senha no idioma do celular
    }

    /** ID do usuário logado, ou null. É o mesmo ID usado em usuarios/{id}. */
    val usuarioId: String? get() = auth.currentUser?.uid
    val emailAtual: String? get() = auth.currentUser?.email
    val logado: Boolean get() = auth.currentUser != null
    val emailVerificado: Boolean get() = auth.currentUser?.isEmailVerified == true

    /** Sessões anônimas das versões de teste não servem mais: encerra para pedir login de verdade. */
    fun descartarSessaoAnonima() {
        if (auth.currentUser?.isAnonymous == true) auth.signOut()
    }

    /** Cria a conta, guarda o tipo de uso e o nome, e envia o e-mail de confirmação. */
    fun criarConta(email: String, senha: String, nome: String, perfil: Perfil, aoTerminar: (ErroAuth?) -> Unit) {
        auth.createUserWithEmailAndPassword(email, senha)
            .addOnSuccessListener { resultado ->
                val usuario = resultado.user
                if (usuario == null) {
                    aoTerminar(ErroAuth.OUTRO)
                    return@addOnSuccessListener
                }
                salvarCadastro(perfil, nome)
                // Se o envio falhar, a conta já existe: a tela de confirmação tem o botão "Reenviar".
                usuario.sendEmailVerification().addOnCompleteListener { aoTerminar(null) }
            }
            .addOnFailureListener { aoTerminar(traduzir(it)) }
    }

    fun entrar(email: String, senha: String, aoTerminar: (ErroAuth?) -> Unit) {
        auth.signInWithEmailAndPassword(email, senha)
            .addOnSuccessListener { aoTerminar(null) }
            .addOnFailureListener { aoTerminar(traduzir(it)) }
    }

    fun reenviarVerificacao(aoTerminar: (ErroAuth?) -> Unit) {
        val usuario = auth.currentUser ?: return aoTerminar(ErroAuth.OUTRO)
        usuario.sendEmailVerification()
            .addOnSuccessListener { aoTerminar(null) }
            .addOnFailureListener { aoTerminar(traduzir(it)) }
    }

    /** Pergunta ao servidor se o e-mail já foi confirmado (o celular não fica sabendo sozinho). */
    fun verificarEmail(aoTerminar: (verificado: Boolean, erro: ErroAuth?) -> Unit) {
        val usuario = auth.currentUser ?: return aoTerminar(false, ErroAuth.OUTRO)
        usuario.reload()
            .addOnSuccessListener { aoTerminar(auth.currentUser?.isEmailVerified == true, null) }
            .addOnFailureListener { aoTerminar(false, traduzir(it)) }
    }

    fun recuperarSenha(email: String, aoTerminar: (ErroAuth?) -> Unit) {
        auth.sendPasswordResetEmail(email)
            .addOnSuccessListener { aoTerminar(null) }
            .addOnFailureListener { aoTerminar(traduzir(it)) }
    }

    /** Guarda o tipo de uso e o nome informados no cadastro, sem apagar outros campos. */
    private fun salvarCadastro(perfil: Perfil, nome: String) {
        val uid = usuarioId ?: return
        db.collection("usuarios").document(uid)
            .set(
                mapOf("perfil" to perfil.name, "dados" to mapOf("nome" to nome)),
                SetOptions.merge(),
            )
    }

    /** Guarda o perfil escolhido no documento do usuário, sem apagar outros campos. */
    fun salvarPerfil(perfil: Perfil) {
        val uid = usuarioId ?: return
        db.collection("usuarios").document(uid)
            .set(mapOf("perfil" to perfil.name), SetOptions.merge())
    }

    /** Lê o perfil guardado (do servidor ou, sem internet, do cache do celular). Perfil null = nunca foi escolhido. */
    fun lerPerfil(aoTerminar: (perfil: Perfil?, erro: ErroAuth?) -> Unit) {
        val uid = usuarioId ?: return aoTerminar(null, ErroAuth.OUTRO)
        db.collection("usuarios").document(uid).get()
            .addOnSuccessListener { doc ->
                val nome = doc.getString("perfil")
                aoTerminar(Perfil.values().firstOrNull { it.name == nome }, null)
            }
            .addOnFailureListener { aoTerminar(null, traduzir(it)) }
    }

    fun sair() = auth.signOut()

    /**
     * Exclui a conta de vez. Confere a senha (o Firebase só exclui quem acabou de entrar), apaga os dados da
     * pessoa no Firestore (vínculos, medicamentos, registros de dose e o perfil) e, por último, a conta do
     * Firebase Authentication. Precisa de internet. "null" no erro significa que a conta foi excluída.
     *
     * Os convites gerados pela pessoa não são apagados aqui (as regras não deixam listar convites); eles
     * vencem sozinhos em até 2 dias. Roda num escopo próprio para não parar se a tela for fechada ou girada.
     */
    fun excluirConta(senha: String, aoTerminar: (ErroAuth?) -> Unit) {
        val usuario = auth.currentUser
        val email = usuario?.email
        if (usuario == null || email == null) return aoTerminar(ErroAuth.OUTRO)
        escopoDaExclusao.launch {
            val erro = try {
                usuario.reauthenticate(EmailAuthProvider.getCredential(email, senha)).aguardar()
                // Se a internet cair no meio, não fica esperando para sempre.
                withTimeout(TEMPO_MAXIMO_EXCLUSAO_MS) { apagarDados(usuario.uid) }
                usuario.delete().aguardar()
                null
            } catch (e: TimeoutCancellationException) {
                ErroAuth.REDE
            } catch (e: Exception) {
                traduzir(e)
            }
            aoTerminar(erro)
        }
    }

    // Apaga primeiro os dados, porque as regras só deixam mexer neles enquanto a pessoa ainda está logada.
    // Source.SERVER: lê do servidor (e não do cache) para não deixar nada para trás; sem internet, falha.
    private suspend fun apagarDados(uid: String) {
        for (campo in listOf("idosoUid", "familiarUid")) {
            val vinculos = db.collection("vinculos").whereEqualTo(campo, uid).get(Source.SERVER).aguardar()
            apagarEmLotes(vinculos.documents.map { it.reference })
        }
        val raiz = db.collection("usuarios").document(uid)
        for (subcolecao in listOf("medicamentos", "registros")) {
            val documentos = raiz.collection(subcolecao).get(Source.SERVER).aguardar()
            apagarEmLotes(documentos.documents.map { it.reference })
        }
        raiz.delete().aguardar()
    }

    // O Firestore aceita até 500 operações por lote.
    private suspend fun apagarEmLotes(referencias: List<DocumentReference>) {
        for (grupo in referencias.chunked(400)) {
            val lote = db.batch()
            grupo.forEach { lote.delete(it) }
            lote.commit().aguardar()
        }
    }

    private companion object {
        const val TEMPO_MAXIMO_EXCLUSAO_MS = 40_000L
        val escopoDaExclusao = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    }

    private fun traduzir(e: Exception): ErroAuth = when {
        e is FirebaseNetworkException -> ErroAuth.REDE
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE -> ErroAuth.REDE
        e is FirebaseTooManyRequestsException -> ErroAuth.MUITAS_TENTATIVAS
        e is FirebaseAuthUserCollisionException -> ErroAuth.EMAIL_EM_USO
        e is FirebaseAuthWeakPasswordException -> ErroAuth.SENHA_FRACA // antes de InvalidCredentials: é filha dela
        e is FirebaseAuthInvalidUserException || e is FirebaseAuthInvalidCredentialsException -> ErroAuth.CREDENCIAIS
        else -> ErroAuth.OUTRO
    }
}
