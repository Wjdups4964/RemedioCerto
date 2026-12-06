package com.example.remediocerto.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.remediocerto.R
import com.example.remediocerto.notification.NotificacaoHelper

/**
 * Toca o som de alarme e vibra enquanto houver uma dose esperando resposta. Só para quando a pessoa toca em
 * Tomei ou Adiar (ou quando a dose é registrada de outro jeito), ou depois de alguns minutos sem resposta.
 *
 * O som fica aqui, e não na notificação, porque o Android silencia o som da notificação assim que a pessoa
 * toca nela. Assim, abrir a tela do alarme ou olhar a notificação não faz o alarme parar.
 */
class AlarmeService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val ativos = mutableSetOf<Int>() // ids das notificações das doses que ainda não foram respondidas
    private var player: MediaPlayer? = null
    private var toque: Ringtone? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instancia = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // O Android exige o aviso do serviço logo na partida, antes de qualquer outra coisa.
        ServiceCompat.startForeground(
            this, ID_NOTIFICACAO_SERVICO, criarNotificacaoDoServico(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        )
        if (intent == null || !intent.hasExtra(EXTRA_ID)) {
            encerrar()
            return START_NOT_STICKY
        }
        val id = intent.getIntExtra(EXTRA_ID, 0)
        ativos += id
        handler.postDelayed({ remover(id) }, NotificacaoHelper.TEMPO_MAXIMO_ALARME_MS)
        // Alarme repetido depois de silenciar + adiar (se a pessoa pediu): só vibra, sem som.
        if (!intent.getBooleanExtra(EXTRA_SEM_SOM, false)) tocar()
        vibrar()
        return START_NOT_STICKY
    }

    /** Esta dose foi respondida (ou venceu o tempo): se não sobrou nenhuma, o alarme para. */
    private fun remover(id: Int) {
        ativos.remove(id)
        if (ativos.isEmpty()) encerrar()
    }

    /**
     * Para só o som e a vibração. As doses continuam esperando resposta: o aviso e os botões Tomei e Adiar
     * ficam como estão, e quem ainda não tomou segue podendo responder.
     */
    private fun silenciarTudo() {
        // Guarda quais doses foram silenciadas: se a pessoa adiar, o alarme repetido pode vir sem som.
        ativos.forEach { AgendaLocal.marcarSilenciado(this, it) }
        ativos.clear()
        encerrar()
    }

    private fun encerrar() {
        handler.removeCallbacksAndMessages(null)
        pararSom()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        pararSom()
        handler.removeCallbacksAndMessages(null)
        if (instancia === this) instancia = null
        super.onDestroy()
    }

    private fun atributosDeAlarme() = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private fun tocar() {
        if (player != null || toque != null) return // já está tocando para outra dose
        val uri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        runCatching {
            player = MediaPlayer().apply {
                setAudioAttributes(atributosDeAlarme())
                setDataSource(this@AlarmeService, uri)
                isLooping = true
                prepare()
                start()
            }
        }.onFailure {
            Log.e(AlarmeScheduler.TAG, "Não foi possível tocar o alarme com o player; tentando o toque do sistema", it)
            player?.release()
            player = null
            runCatching {
                toque = RingtoneManager.getRingtone(this, uri)?.apply {
                    setAudioAttributes(atributosDeAlarme())
                    play()
                }
            }.onFailure { Log.e(AlarmeScheduler.TAG, "Não foi possível tocar o alarme", it) }
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrar() {
        runCatching {
            val vibrador = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java).defaultVibrator
            } else {
                getSystemService(Vibrator::class.java)
            }
            // O índice 0 faz o padrão se repetir até o alarme parar.
            vibrador.vibrate(VibrationEffect.createWaveform(PADRAO_VIBRACAO, 0), atributosDeAlarme())
        }.onFailure { Log.e(AlarmeScheduler.TAG, "Não foi possível vibrar", it) }
    }

    private fun pararSom() {
        runCatching { player?.stop() }
        player?.release()
        player = null
        runCatching { toque?.stop() }
        toque = null
        runCatching {
            val vibrador = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java).defaultVibrator
            } else {
                getSystemService(Vibrator::class.java)
            }
            vibrador.cancel()
        }
    }

    // Aviso pequeno e silencioso que o Android exige enquanto o serviço está ativo.
    private fun criarNotificacaoDoServico(): Notification {
        val canal = NotificationChannel(
            CANAL_SERVICO,
            getString(R.string.notif_canal_servico_nome),
            NotificationManager.IMPORTANCE_LOW,
        ).apply { setSound(null, null) }
        getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
        return NotificationCompat.Builder(this, CANAL_SERVICO)
            .setSmallIcon(R.drawable.ic_medicamentos)
            .setColor(ContextCompat.getColor(this, R.color.rc_primaria))
            .setContentTitle(getString(R.string.notif_servico_titulo))
            .setContentText(getString(R.string.notif_servico_texto))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val EXTRA_ID = "idNotificacaoDaDose"
        private const val EXTRA_SEM_SOM = "semSom"
        private const val CANAL_SERVICO = "alarme_tocando"
        private const val ID_NOTIFICACAO_SERVICO = 7001
        private val PADRAO_VIBRACAO = longArrayOf(0, 700, 400, 700, 400, 700)

        // Só existe enquanto o alarme toca. Tudo roda na thread principal, então não há disputa.
        private var instancia: AlarmeService? = null

        /** Começa a tocar para esta dose (só vibrando, se [semSom]). Chamado quando o alarme da hora dispara. */
        fun iniciar(context: Context, idNotificacao: Int, semSom: Boolean = false) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, AlarmeService::class.java)
                    .putExtra(EXTRA_ID, idNotificacao)
                    .putExtra(EXTRA_SEM_SOM, semSom)
            )
        }

        /** "Silenciar": para o som e a vibração de todas as doses que estão tocando, sem registrar nenhuma resposta. */
        fun silenciar() {
            instancia?.silenciarTudo()
        }

        /** Esta dose foi respondida: para o alarme se não houver outra dose esperando. */
        fun parar(idNotificacao: Int) {
            instancia?.remover(idNotificacao)
        }
    }
}
