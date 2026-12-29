package com.example.blockunknowncalls

import android.app.NotificationChannel
import android.app.NotificationManager
import android.Manifest
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallScreeningService
import androidx.core.app.NotificationCompat

class CallBlockerService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        // O sistema também consulta o app nas chamadas feitas pelo usuário.
        if (callDetails.callDirection == Call.Details.DIRECTION_OUTGOING) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val prefs = BlockerStore.prefs(this)
        val phoneNumber = callDetails.handle?.schemeSpecificPart ?: ""

        // 1. Condições para deixar passar:
        // App desativado, contatos, whitelist OU números importantes (0800, emergência, etc)
        if (!prefs.getBoolean(BlockerStore.KEY_ENABLED, true) ||
            isImportantNumber(phoneNumber) ||
            BlockerStore.isWhitelisted(prefs, phoneNumber) ||
            isNumberInContacts(phoneNumber)
        ) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        // 2. DDD bloqueado é sempre recusado; os demais desconhecidos seguem o modo escolhido.
        val dddBlocked = PhoneNumbers.ddd(phoneNumber) in BlockerStore.blockedDdds(prefs)
        if (!dddBlocked && BlockerStore.onlyDdds(prefs)) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }
        val reject = dddBlocked || prefs.getBoolean(BlockerStore.KEY_AUTO_BLOCK, true)

        // 3. Responder antes de qualquer outra coisa: o sistema deixa a chamada tocar
        // se a resposta demorar mais de 5 segundos ou se o serviço falhar.
        val response = CallResponse.Builder()
        if (reject) {
            response.setDisallowCall(true).setRejectCall(true).setSkipNotification(true)
        } else {
            // Não usar setSkipNotification aqui: numa chamada permitida o Android lança
            // exceção, o serviço cai e o telefone toca normalmente.
            response.setSilenceCall(true)
        }
        respondToCall(callDetails, response.build())

        // 4. Histórico e notificação
        BlockerStore.addToHistory(prefs, phoneNumber)
        if (reject) {
            sendNotification(phoneNumber, "Número bloqueado", "rejeitada")
        } else {
            sendNotification(phoneNumber, "Chamada silenciada", "silenciada")
        }
    }

    /**
     * Identifica números de emergência, utilidade pública e centrais de atendimento.
     */
    private fun isImportantNumber(phoneNumber: String): Boolean {
        val cleanNumber = phoneNumber.replace(Regex("\\D"), "")

        // Se a string ficou vazia por algum motivo, não é importante
        if (cleanNumber.isEmpty()) return false

        // 1. Números curtos de emergência e operadoras (ex: 190, 192, 104, 136, etc.)
        // Geralmente possuem entre 3 e 5 dígitos.
        if (cleanNumber.length in 3..5) return true

        // 2. Números gratuitos (0800)
        if (cleanNumber.startsWith("0800")) return true


        return false
    }

    /**
     * Compara com todos os telefones da agenda. O PhoneLookup do Android não serve aqui:
     * falha com formatos brasileiros (sem 9º dígito, com operadora) e ignora o DDD.
     */
    private fun isNumberInContacts(phoneNumber: String): Boolean {
        if (phoneNumber.isBlank()) return false

        // Sem a permissão, o próprio Android libera os contatos sem consultar o app.
        // Se a chamada chegou aqui, o sistema já não a reconheceu como contato.
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return false
        }

        return try {
            contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                null, null, null
            )?.use {
                while (it.moveToNext()) {
                    val saved = it.getString(0) ?: continue
                    if (PhoneNumbers.sameNumber(saved, phoneNumber)) return true
                }
                false
            } ?: false
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Uma notificação por número: novas chamadas do mesmo número atualizam a
     * notificação existente com o total, em vez de criar outra.
     */
    private fun sendNotification(phoneNumber: String, title: String, action: String) {
        val prefs = BlockerStore.prefs(this)
        val count = BlockerStore.blockedCount(prefs, phoneNumber)
        val shown = phoneNumber.ifBlank { "Número privado" }
        val message = if (count > 1) "$shown · $count chamadas $action" + "s" else "Chamada de $shown $action"

        val channelId = "blocker_logs"
        val manager = getSystemService(NotificationManager::class.java)

        if (manager.getNotificationChannel(channelId) == null) {
            val channel = NotificationChannel(channelId, "Logs de Bloqueio", NotificationManager.IMPORTANCE_DEFAULT)
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_block)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setGroup("blocked_calls")
            .build()

        val key = BlockerStore.numberKey(phoneNumber).ifEmpty { "private" }
        manager.notify("blocked:$key", 0, notification)
    }
}
