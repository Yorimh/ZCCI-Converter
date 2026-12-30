package br.com.zcciconverter

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract as Docs
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*
import java.io.*
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("config", MODE_PRIVATE) }
    private val maxCores = Runtime.getRuntime().availableProcessors()
    private fun cores() = prefs.getInt("cores", maxOf(1, maxCores / 2)).coerceIn(1, maxCores)
    private val colorNames = listOf("Azul", "Verde", "Roxo", "Laranja", "Vermelho")
    private val colors = intArrayOf(0xFF1565C0.toInt(), 0xFF2E7D32.toInt(), 0xFF6A1B9A.toInt(), 0xFFD84315.toInt(), 0xFFC62828.toInt())
    private fun theme() = prefs.getInt("theme", if (prefs.getBoolean("light", false)) 1 else 0)
    private fun light() = when (theme()) {
        1 -> true
        2 -> resources.configuration.uiMode and 0x30 != 0x20
        else -> false
    }
    private val hasYou = android.os.Build.VERSION.SDK_INT >= 31
    private fun you() = hasYou && prefs.getInt("color", 0) == colors.size
    @Suppress("DEPRECATION")
    private fun system(name: String, fallback: Int): Int {
        val id = resources.getIdentifier(name, "color", "android")
        return if (id != 0) resources.getColor(id) else fallback
    }
    private fun themed(name: String, lightValue: Long, darkValue: Long): Int {
        val value = (if (light()) lightValue else darkValue).toInt()
        return if (you()) system(name + (if (light()) "_L" else "_D"), value) else value
    }
    private fun accent() = if (you()) system("system_accent1_600", colors[0]) else colors[prefs.getInt("color", 0).coerceIn(0, colors.size - 1)]
    private val fg get() = if (light()) 0xFF15191F.toInt() else 0xFFFFFFFF.toInt()
    private val soft get() = if (light()) 0xFF4A5565.toInt() else 0xFFB8C5D8.toInt()
    private val back get() = if (you()) system(if (light()) "system_neutral1_50" else "system_neutral1_900", 0xFF10151F.toInt())
        else if (light()) 0xFFF5F6F8.toInt() else 0xFF10151F.toInt()
    private val card get() = if (you()) system(if (light()) "system_accent2_50" else "system_neutral1_800", 0xFF1B2333.toInt())
        else if (light()) 0xFFFFFFFF.toInt() else 0xFF1B2333.toInt()
    private val chip get() = if (you()) system(if (light()) "system_accent2_100" else "system_neutral2_700", 0xFF2A3448.toInt())
        else if (light()) 0xFFE4E8EF.toInt() else 0xFF2A3448.toInt()
    private var tab = 0
    private val levels = listOf(1, 3, 9, 19)
    private fun level() = prefs.getInt("level", 1).coerceIn(0, 3)
    private var interfaceTab = 0

    private var mode = 0      // 0 comprimir, 1 descomprimir, 2 verificar
    private var folder = false
    private var ext = "3ds"
    private var deleteAfter = false
    private var source: Uri? = null
    private var settingsOpen = false
    private val busy get() = Job.busy
    private var message: String get() = Job.message; set(v) { Job.message = v }
    private var percent: Int get() = Job.percent; set(v) { Job.percent = v }
    internal var status: TextView? = null
    internal var progress: ProgressBar? = null

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        state?.let {
            mode = it.getInt("mode"); folder = it.getBoolean("folder"); ext = it.getString("ext") ?: "3ds"
            source = it.getString("source")?.let(Uri::parse); settingsOpen = it.getBoolean("settings")
        }
        Job.screen = this
        render()
    }

    override fun onConfigurationChanged(c: android.content.res.Configuration) {
        super.onConfigurationChanged(c)
        render()
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onDestroy() {
        if (Job.screen === this) Job.screen = null
        super.onDestroy()
    }

    override fun onSaveInstanceState(o: Bundle) {
        super.onSaveInstanceState(o)
        o.putInt("mode", mode); o.putBoolean("folder", folder); o.putString("ext", ext)
        o.putString("source", source?.toString()); o.putBoolean("settings", settingsOpen)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (settingsOpen) { settingsOpen = false; render() } else super.onBackPressed()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun round(color: Int) = android.graphics.drawable.GradientDrawable().apply { setColor(color); setCornerRadius(dp(16).toFloat()) }
    private fun lp(top: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }
    private fun label(value: String, size: Float, color: Int = fg) = TextView(this).apply { text = I18n.tr(value); textSize = size; setTextColor(color) }
    private fun button(value: String, color: Int, textColor: Int, action: () -> Unit) = Button(this).apply {
        text = I18n.tr(value); setAllCaps(false); setBackground(round(color)); setTextColor(textColor)
        isEnabled = !busy; setOnClickListener { action() }
    }

    /** Opções lado a lado; a escolhida fica destacada. */
    private fun segments(items: List<String>, selected: Int, choose: (Int) -> Unit) = LinearLayout(this).apply {
        items.forEachIndexed { i, t ->
            addView(button(t, if (i == selected) accent() else chip, if (i == selected) -1 else fg) { choose(i); render() },
                LinearLayout.LayoutParams(0, dp(48), 1f).apply { leftMargin = dp(3); rightMargin = dp(3) })
            if (items.size > 3) (getChildAt(i) as Button).apply { textSize = 12f; setPadding(0, 0, 0, 0) }
        }
    }

    internal fun render() {
        I18n.load(this, prefs.getInt("lang", -1))
        window.decorView.setBackgroundColor(back)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(36), dp(16), dp(24)) }
        val header = LinearLayout(this).apply { setGravity(Gravity.CENTER_VERTICAL) }
        if (!settingsOpen) header.addView(ImageView(this).apply { setImageDrawable(applicationInfo.loadIcon(packageManager)) },
            LinearLayout.LayoutParams(dp(48), dp(48)).apply { rightMargin = dp(12) })
        header.addView(label(if (settingsOpen) "Configurações" else "ZCCI Converter", 23f), LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(button(if (settingsOpen) "✕" else "⚙", card, fg) { settingsOpen = !settingsOpen; render() },
            LinearLayout.LayoutParams(dp(52), dp(52)))
        root.addView(header)
        fun section(title: String, view: View) {
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setBackground(round(card)); setPadding(dp(10), dp(12), dp(10), dp(12))
            }
            box.addView(label(title, 14f, soft).apply { setPadding(dp(4), 0, 0, dp(8)) })
            box.addView(view); root.addView(box, lp(12))
        }
        status = null; progress = null
        fun note(text: String) = label(text, 13f, soft).apply { setPadding(dp(4), dp(8), dp(4), 0) }
        fun explained(view: View, text: String) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; addView(view); addView(note(text))
        }
        if (settingsOpen) {
            root.addView(segments(listOf("Interface", "Desempenho", "Status", "Sobre"), tab) { tab = it }, lp(12))
            if (tab == 0) {
                root.addView(segments(listOf("Cores", "Tema", "Idioma"), interfaceTab) { interfaceTab = it }, lp(12))
                if (interfaceTab == 0) {
                    val palette = LinearLayout(this)
                    colors.forEachIndexed { i, c ->
                        palette.addView(button(if (i == prefs.getInt("color", 0)) "✓" else "", c, -1) { prefs.edit().putInt("color", i).apply(); render() }
                            .apply { contentDescription = colorNames[i] },
                            LinearLayout.LayoutParams(0, dp(48), 1f).apply { leftMargin = dp(3); rightMargin = dp(3) })
                    }
                    val material = button(if (you()) "✓  Material You" else "Material You", chip, fg) {
                        prefs.edit().putInt("color", colors.size).apply(); render()
                    }.apply { isEnabled = hasYou }
                    section("Cores do aplicativo", explained(LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL; addView(palette); addView(material, lp(10))
                    }, if (hasYou) "Material You usa as cores do papel de parede do aparelho." else "Material You exige Android 12 ou mais novo."))
                } else if (interfaceTab == 2) {
                    val current = prefs.getInt("lang", -1)
                    section("Idioma", LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        (listOf("Sistema") + I18n.names).forEachIndexed { i, name ->
                            val on = i - 1 == current
                            addView(button(if (on) "✓  $name" else name, if (on) accent() else chip, if (on) -1 else fg) {
                                prefs.edit().putInt("lang", i - 1).apply(); render()
                            }, lp(6))
                        }
                    })
                } else section("Modo escuro e claro", explained(
                    segments(listOf("Escuro", "Claro", "Sistema"), theme()) { prefs.edit().putInt("theme", it).apply() },
                    "Sistema acompanha o tema escolhido no Android."))
            } else if (tab == 1) {
                section("Nível de compressão", explained(
                    segments(listOf("Rápido", "Normal", "Alto", "Máximo"), level()) { prefs.edit().putInt("level", it).apply() },
                    "Níveis altos geram arquivos menores, mas demoram mais."))
            val count = label("${cores()} / $maxCores", 18f)
            val bar = SeekBar(this).apply {
                max = maxCores - 1; this.progress = cores() - 1
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, v: Int, user: Boolean) {
                        if (user) { prefs.edit().putInt("cores", v + 1).apply(); count.text = "${v + 1} / $maxCores" }
                    }
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) {}
                })
            }
            section("Núcleos usados na compressão", LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; addView(count); addView(bar, lp(8))
            })
                root.addView(note("Mais núcleos comprimem mais rápido, mas gastam mais bateria e esquentam o aparelho. A extração usa um só."))
            } else if (tab == 3) {
                section("Sobre", label("ZCCI Converter 2.3\nDesenvolvido por: Yorimh", 16f))
                root.addView(button("Abrir GitHub", accent(), -1) {
                    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Yorimh"))) }
                }.apply { isEnabled = true }, lp(12))
                section("Créditos", LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(label("• ZCCI-Converter-Android\n• Azahar (Z3DS)\n• Zstandard 1.5.6 (Meta)", 14f))
                    // aviso de licença reproduzido sem tradução
                    addView(TextView(this@MainActivity).apply {
                        text = assets.open("zstd-license.txt").bufferedReader().readText(); textSize = 11f; setTextColor(soft)
                    }, lp(10))
                })
            } else {
                val power = getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager
                val free = android.os.Build.VERSION.SDK_INT < 33 ||
                    checkSelfPermission("android.permission.POST_NOTIFICATIONS") == android.content.pm.PackageManager.PERMISSION_GRANTED
                val unrestricted = power.isIgnoringBatteryOptimizations(packageName)
                section("Status de serviço", label(
                    "Serviço: " + (if (busy) "em execução ($percent%)" else "parado (nada sendo processado)") +
                    "\nNotificações: " + (if (free) "permitidas" else "bloqueadas") +
                    "\nBateria: " + (if (unrestricted) "sem restrições" else "otimizada (pode encerrar o app)") +
                    "\nEspaço livre: %.1f GB".format(cacheDir.usableSpace / 1073741824.0) +
                    "\nVersão: 2.3", 16f))
                root.addView(button("Abrir ajustes de bateria", chip, fg) {
                    runCatching { startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                }.apply { isEnabled = true }, lp(12))
            }
        } else {
            section("O que fazer", explained(segments(listOf("Comprimir", "Extrair", "Verificar"), mode) { if (mode != it) { mode = it; reset() } },
                listOf("Transforma .3ds ou .cci em .zcci, que ocupa menos espaço.", "Recupera o .3ds ou .cci a partir de um .zcci.",
                    "Informa se a ROM está criptografada, sem alterar nada.")[mode]))
            section("Onde", explained(segments(listOf("Um arquivo", "Pasta inteira"), if (folder) 1 else 0) { if (folder != (it == 1)) { folder = it == 1; reset() } },
                if (folder) "Processa um por um os arquivos da pasta, sem subpastas." else "Processa só o arquivo escolhido."))
            if (mode == 1) section("Formato de saída", explained(segments(listOf(".3ds", ".cci"), if (ext == "cci") 1 else 0) { ext = if (it == 0) "3ds" else "cci" },
                "Define a extensão do arquivo recuperado."))
            if (mode == 0) section("Depois de comprimir", explained(CheckBox(this).apply {
                text = I18n.tr("Apagar o original (após conferir)"); setTextColor(fg); isChecked = deleteAfter; isEnabled = !busy
                buttonTintList = ColorStateList.valueOf(accent())
                setOnCheckedChangeListener { _, v -> deleteAfter = v }
            }, "Só apaga se o .zcci, extraído de volta, for idêntico ao original."))
            val picked = source?.let { if (folder) "Pasta: " + Docs.getTreeDocumentId(it).substringAfterLast(':') else displayName(it) }
            section("Seleção", LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                if (picked != null) addView(label(picked, 15f).apply { setPadding(dp(4), 0, 0, dp(8)) })
                addView(button(if (folder) "📁  Escolher pasta" else "📄  Escolher arquivo", chip, fg) { pick() })
            })
            root.addView(button("Iniciar", accent(), -1) { begin() }.apply { isEnabled = !busy && source != null; alpha = if (isEnabled) 1f else 0.4f }, lp(16))
            status = label(message, 14f, soft).also { root.addView(it, lp(14)) }
            if (busy) root.addView(button("Cancelar", chip, fg) { Job.cancel = true; show("Cancelando...") }
                .apply { isEnabled = true }, lp(10))
            progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100; this.progress = percent; progressTintList = ColorStateList.valueOf(accent())
            }.also { root.addView(it, lp(8)) }
        }
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun reset() { source = null; percent = 0; message = "Escolha um arquivo ou uma pasta." }

    private fun pick() {
        val intent = if (folder) Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
            else Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
        startActivityForResult(intent, 1)
    }

    private fun displayName(uri: Uri): String =
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: "rom"

    private fun outputName(name: String) = name.substringBeforeLast('.') + if (mode == 0) ".zcci" else ".$ext"

    private fun begin() {
        val uri = source ?: return
        if (folder || mode == 2) run(uri, null)
        else startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE, outputName(displayName(uri))), 2)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val uri = data?.data ?: return
        if (resultCode != RESULT_OK) return
        if (requestCode == 1) { source = uri; percent = 0; message = "Pronto para iniciar."; render() }
        else source?.let { run(it, uri) }
    }

    private var notified = 0L
    private fun show(text: String, p: Int = percent) {
        message = text; percent = p
        val now = System.currentTimeMillis()
        if (busy && now - notified > 700) { notified = now; WorkService.update(applicationContext, I18n.tr(text), p) }
        runOnUiThread { Job.screen?.let { it.status?.text = I18n.tr(Job.message); it.progress?.progress = Job.percent } }
    }

    private fun stoppable(stream: InputStream): InputStream = object : FilterInputStream(stream) {
        override fun read(): Int { Job.checkCancel(); return super.read() }
        override fun read(b: ByteArray, off: Int, len: Int): Int { Job.checkCancel(); return super.read(b, off, len) }
    }

    private fun open(uri: Uri): InputStream =
        stoppable(contentResolver.openInputStream(uri) ?: error("não foi possível abrir"))

    private fun sha(stream: InputStream): ByteArray = stream.use {
        val d = java.security.MessageDigest.getInstance("SHA-256")
        val b = ByteArray(1 shl 16)
        while (true) { val n = it.read(b); if (n < 0) break; d.update(b, 0, n) }
        d.digest()
    }

    private fun process(input: Uri, output: Uri?, m: Int, delete: Boolean, threads: Int, tag: String): String {
        if (m != 1) {
            val encrypted = open(input).use { Tools.isEncrypted(it) }
            if (m == 2) return when (encrypted) { true -> "criptografada"; false -> "descriptografada"; null -> "não identificada" }
            check(encrypted == false) { if (encrypted == true) "ROM criptografada" else "ROM inválida ou incompleta" }
        }
        val temp = File(cacheDir, "out.tmp")
        val copy = File(cacheDir, "in.tmp")
        try {
            val onProgress = { p: Int -> Job.checkCancel(); show(if (m == 0) "$tag$p% · tamanho atual: ${Tools.ratio}% do original" else "$tag$p%", p) }
            if (m == 0) {
                val total = contentResolver.openAssetFileDescriptor(input, "r")?.use { it.length } ?: -1L
                open(input).use { Tools.writeZ3ds(BufferedInputStream(it, 1 shl 20), temp, total, threads, levels[level()], onProgress) }
            } else {
                open(input).use { s -> copy.outputStream().use { s.copyTo(it, 1 shl 20) } }
                Tools.decompressZ3ds(copy, temp, onProgress)
            }
            val out = output!!
            var summary = "concluído"
            if (m == 0) {
                val before = contentResolver.openAssetFileDescriptor(input, "r")?.use { it.length } ?: -1L
                val after = temp.length()
                if (before > 0) summary += " · %.1f MB → %.1f MB (%d%% menor)".format(before / 1048576.0, after / 1048576.0, 100 - after * 100 / before)
            }
            check(input != out) { "origem e destino são o mesmo arquivo" }
            (contentResolver.openOutputStream(out, "wt") ?: error("não foi possível gravar"))
                .use { dest -> stoppable(temp.inputStream()).use { it.copyTo(dest, 1 shl 20) } }
            if (!delete) return summary
            return try {
                temp.delete()
                show("${tag}conferindo antes de apagar...")
                open(out).use { s -> copy.outputStream().use { s.copyTo(it, 1 shl 20) } }
                Tools.decompressZ3ds(copy, temp) { Job.checkCancel() }
                check(sha(open(input)).contentEquals(sha(temp.inputStream()))) { "o conteúdo não confere" }
                check(Docs.deleteDocument(contentResolver, input)) { "o sistema recusou" }
                "$summary, original apagado"
            } catch (e: Exception) { "comprimido, original mantido (${e.message})" }
        } finally { temp.delete(); copy.delete() }
    }

    private class Rom(val parent: String, val id: String, val name: String, val siblings: HashSet<String>)

    private fun scan(tree: Uri, dir: String, wanted: List<String>, found: ArrayList<Rom>) {
        Job.checkCancel()
        val entries = ArrayList<Triple<String, String, Boolean>>()
        contentResolver.query(Docs.buildChildDocumentsUriUsingTree(tree, dir), arrayOf(Docs.Document.COLUMN_DOCUMENT_ID,
            Docs.Document.COLUMN_DISPLAY_NAME, Docs.Document.COLUMN_MIME_TYPE), null, null, null)?.use {
            while (it.moveToNext()) entries.add(Triple(it.getString(0), it.getString(1), it.getString(2) == Docs.Document.MIME_TYPE_DIR))
        }
        val names = entries.map { it.second.lowercase() }.toHashSet()
        for ((id, name, isDir) in entries) {
            if (isDir) continue
            if (name.substringAfterLast('.').lowercase() in wanted) found.add(Rom(dir, id, name, names))
        }
    }

    private fun runFolder(tree: Uri, m: Int, delete: Boolean, threads: Int): String {
        val wanted = if (m == 1) listOf("zcci") else listOf("3ds", "cci")
        val roms = ArrayList<Rom>()
        scan(tree, Docs.getTreeDocumentId(tree), wanted, roms)
        if (roms.isEmpty()) return "Nenhum arquivo compatível nesta pasta."
        val report = StringBuilder()
        for ((i, rom) in roms.withIndex()) {
            if (Job.cancel) { report.append("Não processados: ${roms.size - i}\n"); break }
            val id = rom.id; val name = rom.name; val names = rom.siblings
            val parent = Docs.buildDocumentUriUsingTree(tree, rom.parent)
            var created: Uri? = null
            val result = try {
                val input = Docs.buildDocumentUriUsingTree(tree, id)
                val target = outputName(name)
                if (m != 2 && target.lowercase() in names) "pulado, a saída já existe"
                else {
                    if (m != 2) {
                        if (m == 0) check(open(input).use { Tools.isEncrypted(it) } == false) { "criptografada ou inválida" }
                        created = Docs.createDocument(contentResolver, parent, "application/octet-stream", target) ?: error("não foi possível criar a saída")
                        names.add(target.lowercase())
                    }
                    process(input, created, m, delete, threads, "${i + 1}/${roms.size} $name: ")
                }
            } catch (e: Throwable) {
                created?.let { runCatching { Docs.deleteDocument(contentResolver, it) } }
                "falhou: ${e.message}"
            }
            report.append("• $name: $result\n")
        }
        return "Lista processada (${roms.size}):\n$report"
    }

    private fun run(input: Uri, output: Uri?) {
        if (busy) return
        if (android.os.Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 3)
        Job.busy = true; Job.cancel = false; percent = 0; message = "Processando..."
        val service = Intent(applicationContext, WorkService::class.java)
        startService(service)
        render()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val m = mode; val batch = folder; val delete = deleteAfter && m == 0; val threads = cores()
        thread {
            val result = try {
                if (batch) runFolder(input, m, delete, threads)
                else "${displayName(input)}: " + process(input, output, m, delete, threads, "")
            } catch (e: Throwable) {
                if (output != null && output != input) runCatching { Docs.deleteDocument(contentResolver, output) }
                if (Job.cancel) "Cancelado." else "Falha: ${e.message ?: "erro desconhecido"}"
            }
            runOnUiThread {
                Job.busy = false; Job.message = result; Job.percent = if (Job.cancel) 0 else 100
                applicationContext.stopService(service)
                Job.screen?.let { it.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); it.render() }
            }
        }
    }
}
