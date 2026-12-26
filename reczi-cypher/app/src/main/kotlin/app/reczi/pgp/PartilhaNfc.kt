package app.reczi.pgp

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import app.reczi.pgp.core.ChaveNfc

/**
 * O "cartão" do NFC (ponto 16, 1.11): o sistema liga-se a este serviço quando outro telemóvel, em
 * "Ler por NFC", escolhe o AID desta app. O protocolo está em [ChaveNfc]; aqui só se liga ao Android.
 *
 * Três barreiras, por esta ordem: o serviço vem desligado no manifesto e só se liga com o ecrã
 * "Partilhar por NFC" aberto ([PartilhaNfc]); só o sistema se pode ligar a ele
 * (`BIND_NFC_SERVICE`); e, mesmo ligado, sem partilha aberta responde a tudo `6A 82`. O sistema só
 * lhe passa pedidos com o telemóvel desbloqueado e o ecrã ligado (res/xml/servico_nfc.xml).
 */
class ServicoNfc : HostApduService() {
    override fun processCommandApdu(commandApdu: ByteArray?, extras: Bundle?): ByteArray =
        ChaveNfc.resposta(commandApdu ?: ByteArray(0), PartilhaNfc.atual)

    override fun onDeactivated(reason: Int) {}
}

/** A chave que o [ServicoNfc] mostra: só existe enquanto o ecrã "Partilhar por NFC" está aberto. */
internal object PartilhaNfc {
    @Volatile
    var atual: ChaveNfc.Partilha? = null
        private set

    fun abrir(ctx: Context, partilha: ChaveNfc.Partilha) {
        servico(ctx, ligado = true)
        atual = partilha
    }

    /** Fecha a partilha: primeiro a chave (o serviço passa logo a responder 6A 82), depois o serviço. */
    fun fechar(ctx: Context) {
        atual = null
        servico(ctx, ligado = false)
    }

    /**
     * Fechar põe `DISABLED` explícito, que não depende do manifesto. Só escreve se o estado mudar:
     * abrir a app sem partilha (o [fechar] do onCreate) só escreve da primeira vez, quando o estado
     * ainda é o do manifesto. `DONT_KILL_APP`: sem ele, mudar um componente mata a app.
     */
    private fun servico(ctx: Context, ligado: Boolean) {
        val pm = ctx.packageManager
        val c = ComponentName(ctx, ServicoNfc::class.java)
        val estado = if (ligado) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        if (pm.getComponentEnabledSetting(c) != estado) pm.setComponentEnabledSetting(c, estado, PackageManager.DONT_KILL_APP)
    }
}
