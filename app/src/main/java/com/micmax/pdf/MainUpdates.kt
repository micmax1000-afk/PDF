package com.micmax.pdf

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator

// ======================= Aggiornamenti dall'app (GitHub Releases) =======================

/** Voce «Aggiornamenti» delle impostazioni: versione attuale, interruttore avvisi, controllo manuale. */
internal fun MainActivity.updatesDialog() {
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(24), dp(8), dp(24), 0)
    }
    box.addView(TextView(this).apply {
        text = "Versione installata: ${Updater.installedName(this@updatesDialog)} (build ${Updater.installedCode(this@updatesDialog)})"
        textSize = 15f; setTextColor(col(R.color.text))
    })
    val last = Updater.lastCheck(this)
    box.addView(TextView(this).apply {
        text = if (last > 0) "Ultimo controllo: " + java.text.SimpleDateFormat("d MMM, HH:mm", java.util.Locale.ITALIAN).format(java.util.Date(last))
               else "Mai controllato finora"
        textSize = 13.5f; setTextColor(col(R.color.muted)); setPadding(0, dp(4), 0, dp(12))
    })
    val sw = SwitchCompat(this).apply {
        text = "Avvisami delle nuove versioni"
        textSize = 15f; setTextColor(col(R.color.text))
        isChecked = Updater.autoCheck(this@updatesDialog)
        setOnCheckedChangeListener { _, on ->
            Updater.setAutoCheck(this@updatesDialog, on)
            if (on) askNotificationPermission()
            toast(if (on) "✓ Ti avviso quando esce una nuova versione" else "Avvisi aggiornamenti spenti")
        }
    }
    box.addView(sw)
    box.addView(TextView(this).apply {
        text = "Con l'interruttore acceso l'app chiede a GitHub ogni 12 ore se c'è una versione nuova (è l'unico uso di internet: i tuoi PDF non escono dal telefono)."
        textSize = 13.5f; setTextColor(col(R.color.muted)); setPadding(0, dp(8), 0, 0)
    })
    MaterialAlertDialogBuilder(this).setTitle("⬆️ Aggiornamenti").setView(box)
        .setPositiveButton("Controlla aggiornamenti") { _, _ -> checkForUpdate(manual = true) }
        .setNegativeButton("Chiudi", null).show()
}

private fun MainActivity.askNotificationPermission() {
    if (Build.VERSION.SDK_INT < 33) return
    if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
    ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 4403)
}

internal fun MainActivity.checkForUpdate(manual: Boolean) {
    if (manual) toast("Controllo aggiornamenti…")
    Thread {
        val res = runCatching { Updater.fetchLatest(this) }
        runOnUiThread {
            if (isFinishing) return@runOnUiThread
            val r = res.getOrNull()
            when {
                res.isFailure -> if (manual) MaterialAlertDialogBuilder(this).setTitle("Controllo non riuscito")
                    .setMessage("Non riesco a raggiungere GitHub: verifica la connessione e riprova. (${res.exceptionOrNull()?.message ?: "errore di rete"})")
                    .setPositiveButton("OK", null).show()
                r == null -> if (manual) MaterialAlertDialogBuilder(this).setTitle("Aggiornamenti")
                    .setMessage("Non ci sono ancora versioni pubblicate.").setPositiveButton("OK", null).show()
                !UpdateLogic.isNewer(r, Updater.installedCode(this)) -> if (manual) MaterialAlertDialogBuilder(this).setTitle("Sei aggiornato")
                    .setMessage("Hai già l'ultima versione (${Updater.installedName(this)}, build ${Updater.installedCode(this)}).")
                    .setPositiveButton("OK", null).show()
                else -> MaterialAlertDialogBuilder(this).setTitle("Nuova versione: ${r.name}")
                    .setMessage((r.notes.take(1200).ifBlank { "Miglioramenti e correzioni." }) +
                        (if (r.size > 0) "\n\nDimensione: %.1f MB".format(r.size / 1048576.0) else ""))
                    .setPositiveButton("Aggiorna") { _, _ -> downloadUpdate(r) }
                    .setNegativeButton("Più tardi", null).show()
            }
        }
    }.start()
}

internal fun MainActivity.downloadUpdate(r: UpdateLogic.Release) {
    if (!Updater.canInstall(this)) {
        MaterialAlertDialogBuilder(this).setTitle("Permesso necessario")
            .setMessage("Per installare l'aggiornamento Android chiede di consentire a PDF e fogli di installare app («installa app sconosciute»). Attivalo nella pagina che si apre, poi torna qui e tocca di nuovo «Aggiorna».")
            .setPositiveButton("Apri impostazioni") { _, _ -> runCatching { startActivity(Updater.installPermissionIntent(this)) } }
            .setNegativeButton("Annulla", null).show()
        return
    }
    val bar = LinearProgressIndicator(this).apply { isIndeterminate = true; max = 100 }
    val label = TextView(this).apply { text = "Download in corso…"; setPadding(0, 0, 0, dp(8)) }
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(24), dp(16), dp(24), 0)
        addView(label); addView(bar)
    }
    val dlg = MaterialAlertDialogBuilder(this).setTitle("Aggiornamento ${r.name}").setView(box).setCancelable(false).show()
    Thread {
        val res = runCatching {
            Updater.download(this, r) { p -> runOnUiThread { if (p >= 0) { bar.isIndeterminate = false; bar.setProgressCompat(p, true); label.text = "Download $p%" } } }
        }
        runOnUiThread {
            runCatching { dlg.dismiss() }
            val apk = res.getOrNull()
            if (apk == null) {
                MaterialAlertDialogBuilder(this).setTitle("Download non riuscito")
                    .setMessage("Verifica la connessione e riprova. (${res.exceptionOrNull()?.message ?: "errore di rete"})")
                    .setPositiveButton("OK", null).show()
                return@runOnUiThread
            }
            if (Updater.sameSignature(this, apk) == false) {
                MaterialAlertDialogBuilder(this).setTitle("Firma diversa")
                    .setMessage("Questa versione è firmata con una chiave diversa da quella installata, quindi Android non la installa sopra: bisognerebbe disinstallare l'app, e i PDF salvati dentro l'app, la firma e i tuoi dati andrebbero persi.\n\nNon installarla: segnala il problema a chi ti ha dato l'app.")
                    .setPositiveButton("OK", null).show()
            } else {
                Updater.rememberNotes(this, r)
                runCatching { Updater.install(this, apk) }.onFailure { toast("Impossibile avviare l'installazione") }
            }
        }
    }.start()
}

/** «Novità» once after an update. */
internal fun MainActivity.showNewsAfterUpdate() {
    val (name, notes) = Updater.pendingNews(this) ?: return
    MaterialAlertDialogBuilder(this).setTitle("🎉 Novità di $name")
        .setMessage(notes.take(2500)).setPositiveButton("OK", null).show()
}
