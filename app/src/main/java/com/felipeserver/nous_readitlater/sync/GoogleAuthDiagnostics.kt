package com.felipeserver.nous_readitlater.sync

import android.util.Log
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.gms.common.api.ApiException

/** Reports only error categories and numeric status codes, never credential data or raw exception text. */
internal object GoogleAuthDiagnostics {
    private val clientIdPattern = Regex("""[0-9]+-[A-Za-z0-9_-]+\.apps\.googleusercontent\.com""")

    fun isWebClientId(value: String): Boolean = clientIdPattern.matches(value.trim())

    internal data class Failure(val code: String, val guidance: String)

    internal fun classify(stage: String, error: Exception): Failure {
        val chain = generateSequence<Throwable>(error) { it.cause }.take(8).toList()
        val status = chain.filterIsInstance<ApiException>().firstOrNull()?.statusCode
        val prefix = if (stage == "login") "LOGIN" else "DRIVE"
        val (code, guidance) = when {
            stage == "login" && error is IllegalArgumentException ->
                "CONFIG" to "Confira o ID OAuth Web configurado nesta versão."
            status == 10 ->
                "10" to "Configuração OAuth recusada. Confira o pacote Android, SHA-1 e projeto do cliente Web no Google Cloud."
            status == 7 ->
                "7" to "Confira sua conexão com a internet e tente novamente."
            status == 12500 ->
                "12500" to "O Google recusou o login. Confira os clientes OAuth e a tela de consentimento."
            chain.any { it is NoCredentialException } ->
                "NO_ACCOUNT" to "Nenhuma credencial Google disponível. Confira as contas do aparelho e o Google Play Services."
            chain.any { it is GetCredentialProviderConfigurationException } ->
                "PROVIDER" to "O provedor de credenciais não está disponível. Confira o Google Play Services."
            chain.any { it is GetCredentialUnsupportedException } ->
                "UNSUPPORTED" to "O gerenciador de credenciais não é compatível com este dispositivo."
            chain.any { it is GetCredentialInterruptedException } ->
                "INTERRUPTED" to "A operação foi interrompida. Tente novamente."
            status != null ->
                status.toString() to "O Google retornou um erro. Tente novamente e informe o código abaixo se persistir."
            chain.any { it is GetCredentialException } ->
                "CREDENTIAL" to "O Google não forneceu a credencial. Confira a conta, o Play Services e a configuração OAuth."
            else ->
                "UNEXPECTED" to "Não foi possível concluir. Tente novamente e informe o código abaixo se persistir."
        }
        return Failure("FOLIO-$prefix-$code", guidance)
    }

    fun describe(stage: String, error: Exception): String {
        val failure = classify(stage, error)
        val chain = generateSequence<Throwable>(error) { it.cause }.take(8).toList()
        Log.w("FolioGoogleAuth", "${failure.code}: ${chain.joinToString(" -> ") { it.javaClass.simpleName }}")
        return "${failure.guidance}\nCódigo: ${failure.code}"
    }
}
