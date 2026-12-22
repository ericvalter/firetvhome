package io.github.ericvalter.firetvhome.domain

/** Decide quando a tela inicial da Amazon deve dar lugar ao nosso launcher. */
object HomeRedirect {
    const val AMAZON_LAUNCHER = "com.amazon.tv.launcher"

    /** Tempo para a tela da Amazon abrir quando o próprio usuário pede por ela. */
    const val PAUSE_MILLIS = 5_000L

    /**
     * Só a tela inicial conta. Outras janelas do mesmo pacote passam direto,
     * para não prender o usuário fora das telas da Amazon.
     */
    fun shouldRedirect(packageName: String?, className: String?, now: Long, pausedUntil: Long): Boolean =
        now >= pausedUntil &&
            packageName == AMAZON_LAUNCHER &&
            className?.substringAfterLast('.')?.startsWith("HomeActivity") == true
}
