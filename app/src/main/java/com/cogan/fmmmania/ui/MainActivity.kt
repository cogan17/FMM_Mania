package com.cogan.fmmmania.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.NumberPicker
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.cogan.fmmmania.core.Attribute
import com.cogan.fmmmania.core.RelativeAttribute
import com.cogan.fmmmania.core.SaveFile
import java.text.NumberFormat
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var content: FrameHolder
    private lateinit var status: TextView
    private lateinit var tabButtons: List<Button>
    private var tab = 0
    private var budgetField: SaveFile.MoneyField? = null
    private val money = NumberFormat.getIntegerInstance(Locale.UK)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLog.init(applicationContext)
        AppLog.info("App start, version ${versionName()}")
        buildUi()
    }

    // ------------------------------------------------------------------ layout

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        // Android 15 draws apps edge-to-edge (behind the status and navigation bars) when
        // targetSdk is 35. Pad the content by the system bar insets so nothing is hidden.
        root.setOnApplyWindowInsetsListener { v, insets ->
            val pad = dp(12)
            if (Build.VERSION.SDK_INT >= 30) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                // The on-screen keyboard also overlaps edge-to-edge apps; keep inputs above it.
                val ime = insets.getInsets(WindowInsets.Type.ime())
                v.setPadding(pad + bars.left, pad + bars.top, pad + bars.right, pad + maxOf(bars.bottom, ime.bottom))
            } else {
                @Suppress("DEPRECATION")
                v.setPadding(
                    pad + insets.systemWindowInsetLeft, pad + insets.systemWindowInsetTop,
                    pad + insets.systemWindowInsetRight, pad + insets.systemWindowInsetBottom,
                )
            }
            insets
        }
        root.addView(TextView(this).apply {
            text = "FMM Mania v${versionName()} (Pre-Release)"
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
        })
        status = TextView(this).apply { text = "No save loaded"; setPadding(0, dp(4), 0, dp(8)) }
        root.addView(status)

        val fileRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fileRow.addView(button("Open save") { openSave() }, weightParams())
        fileRow.addView(button("Save as new file") { saveAs() }, weightParams())
        root.addView(fileRow)

        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        tabButtons = TABS.mapIndexed { i, name ->
            button(name) { showTab(i) }.also { tabs.addView(it) }
        }
        root.addView(android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(tabs)
        })

        content = FrameHolder(this)
        root.addView(content, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
        updateStatus()
        showTab(tab)
    }

    private fun showTab(i: Int) {
        tab = i
        tabButtons.forEachIndexed { k, b ->
            b.alpha = if (k == i) 1f else 0.55f
            b.setTypeface(null, if (k == i) Typeface.BOLD else Typeface.NORMAL)
        }
        content.set(
            when (i) {
                TAB_MONEY -> clubTab()
                TAB_PLAYERS -> playersTab()
                TAB_INFO -> infoTab()
                else -> logTab()
            }
        )
    }

    private fun updateStatus() {
        val s = State.save
        status.text = if (s == null) {
            "No save loaded. Copy fm_save*.dat out of the FMM folder, open it here, save as a new file, copy it back."
        } else {
            val edited = if (State.dirty) " • unsaved changes" else ""
            "${State.fileName} • ${s.managedClub ?: "?"}$edited"
        }
    }

    // ------------------------------------------------------------------ club

    private fun clubTab(): View {
        val col = column()
        val s = State.save
        if (s == null) {
            col.addView(text("Open a save first."))
            return scroll(col)
        }
        val auto = s.clubBudget
        col.addView(header("Transfer Budget • ${s.club?.name ?: s.managedClub ?: ""}"))
        if (auto != null && !State.manualMoney) {
            val current = text("Current: £${money.format(s.readMoney(auto.offset))}").apply { textSize = 18f }
            col.addView(current)
            col.addView(text("Read straight from the save. The game shows it rounded to £1,000."))
            val newValue = numberInput("New Transfer Budget (£)")
            col.addView(newValue)
            col.addView(button("Apply new budget") {
                val v = parseMoney(newValue) ?: return@button
                val old = s.readMoney(auto.offset)
                s.setMoney(auto, v)
                State.dirty = true
                AppLog.info("Transfer Budget (auto) at offset ${auto.offset}: $old -> $v")
                current.text = "Current: £${money.format(v)}"
                newValue.setText("")
                toast("Transfer Budget set to £${money.format(v)}. Use \"Save as new file\" to write it.")
                updateStatus()
            })
            col.addView(text("\nNumber does not match Club Finances in game? Use the manual search and send the log."))
            col.addView(button("Find manually instead") {
                State.manualMoney = true
                showTab(TAB_MONEY)
            })
        } else {
            if (auto == null) col.addView(text("Could not find your club's budget automatically. Find it from the amount shown in game."))
            manualMoney(col, s)
            if (auto != null) col.addView(button("Back to automatic") {
                State.manualMoney = false
                showTab(TAB_MONEY)
            })
        }
        wageSection(col, s)
        col.addView(text("\nClub balance: FMM 2020 does not show one, so there is nothing to edit."))
        return scroll(col)
    }

    private fun wageSection(col: LinearLayout, s: SaveFile) {
        col.addView(header("\nWage Budget"))
        val wage = s.wageBudget
        if (wage == null) {
            col.addView(text("Wage Budget not found in this save. Please send the save and the log."))
            return
        }
        val current = text("Current: £${money.format(s.readMoney(wage.offset))} per week").apply { textSize = 18f }
        col.addView(current)
        col.addView(text("The game shows it shortened, e.g. £1,156,545 as £1.15M. Max £${money.format(SaveFile.MAX_WAGE)} per week."))
        val newValue = numberInput("New Wage Budget per week (£)")
        col.addView(newValue)
        col.addView(button("Apply new wage budget") {
            val v = parseMoney(newValue, SaveFile.MAX_WAGE) ?: return@button
            val old = s.readMoney(wage.offset)
            s.setMoney(wage, v, SaveFile.MAX_WAGE)
            State.dirty = true
            AppLog.info("Wage Budget at offset ${wage.offset}: $old -> $v per week")
            current.text = "Current: £${money.format(v)} per week"
            newValue.setText("")
            toast("Wage Budget set to £${money.format(v)} per week. Use \"Save as new file\" to write it.")
            updateStatus()
        })
    }

    private fun parseMoney(input: EditText, max: Long = SaveFile.MAX_MONEY): Long? {
        val v = input.text.toString().trim().toLongOrNull()
        if (v == null || v < 0 || v > max) {
            toast("Enter 0 - ${money.format(max)}")
            return null
        }
        return v
    }

    private fun manualMoney(col: LinearLayout, s: SaveFile) {
        col.addView(text("Enter the Transfer Budget shown in game (Club Finances), e.g. 17742000. The game rounds to £1,000, so the app looks for the stored value near that number."))
        val shown = numberInput("Shown in game (£)")
        col.addView(shown)
        val result = text("")
        val newValue = numberInput("New Transfer Budget (£)")
        val apply = button("Apply new budget") {
            val f = budgetField ?: return@button
            val v = parseMoney(newValue) ?: return@button
            s.setMoney(f, v)
            State.dirty = true
            budgetField = f.copy(value = v)
            AppLog.info("Transfer Budget (manual) at offset ${f.offset}: ${f.value} -> $v")
            result.text = "Transfer Budget is now £${money.format(v)}. Use \"Save as new file\" to write it."
            updateStatus()
        }
        apply.isEnabled = false
        col.addView(button("Find") {
            val v = shown.text.toString().trim().toLongOrNull()
            if (v == null) {
                toast("Enter the amount shown in game")
                return@button
            }
            result.text = "Searching…"
            apply.isEnabled = false
            Thread {
                val found = try {
                    s.findTransferBudget(v)
                } catch (e: Throwable) {
                    AppLog.error("Find Transfer Budget failed", e)
                    emptyList()
                }
                AppLog.info("Find Transfer Budget near $v: ${found.size} match(es) ${found.map { "${it.offset}=${it.value}" }}")
                runOnUiThread {
                    // The user may have opened another save while searching.
                    if (State.save === s) showFindResult(found, result, apply)
                }
            }.start()
        })
        col.addView(result)
        col.addView(newValue)
        col.addView(apply)
    }

    private fun showFindResult(found: List<SaveFile.MoneyField>, result: TextView, apply: Button) {
        when (found.size) {
            0 -> {
                budgetField = null
                apply.isEnabled = false
                result.text = "Not found. Check the number on the Club Finances screen."
            }
            1 -> {
                budgetField = found[0]
                apply.isEnabled = true
                result.text = "Found: £${money.format(found[0].value)} (exact stored value)."
            }
            else -> {
                budgetField = null
                apply.isEnabled = false
                result.text = "${found.size} matches, cannot tell which one is your club. Please report this with the log."
            }
        }
    }

    // ------------------------------------------------------------------ players

    private fun playersTab(): View {
        val col = column()
        val s = State.save
        if (s == null) {
            col.addView(text("Open a save first."))
            return col
        }
        val search = EditText(this).apply { hint = "Search name or club" }
        col.addView(search)
        val myClub = s.managedClub
        val toggle = button(if (State.showAllPlayers || myClub == null) "Showing: all players (tap for ${myClub ?: "my club"})" else "Showing: $myClub squad (tap for all)") {
            State.showAllPlayers = !State.showAllPlayers
            showTab(TAB_PLAYERS)
        }
        if (myClub != null) col.addView(toggle)
        val list = ListView(this)
        val items = if (State.showAllPlayers || myClub == null) s.players else s.players.filter { it.club == myClub }
        fun label(p: SaveFile.Player) = "${p.name}  •  ${p.club}  •  CA ${s.currentAbility(p)}"
        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, items.map(::label).toMutableList())
        var shownItems = items
        list.adapter = adapter
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(e: Editable?) {
                val q = e.toString().trim().lowercase()
                shownItems = if (q.isEmpty()) items else items.filter {
                    it.name.lowercase().contains(q) || it.club.lowercase().contains(q)
                }
                adapter.clear()
                adapter.addAll(shownItems.map(::label))
            }
        })
        list.setOnItemClickListener { _, _, pos, _ -> editPlayer(shownItems[pos]) }
        if (State.showAllPlayers || myClub == null) col.addView(text("All players named in the save (your squad and people in recent news)."))
        col.addView(list, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        return col
    }

    private fun editPlayer(p: SaveFile.Player) {
        val s = State.save ?: return
        val col = column()
        val born = java.util.GregorianCalendar(p.birthYear, 0, 1).apply { add(java.util.Calendar.DAY_OF_YEAR, p.birthDayOfYear) }
        val bornText = java.text.SimpleDateFormat("d/M/yyyy", Locale.UK).format(born.time)
        col.addView(text("Born $bornText • Current Ability ${s.currentAbility(p)} • Potential ${s.potentialAbility(p)}"))
        val pickers = LinkedHashMap<Attribute, NumberPicker>()
        for (a in Attribute.values()) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val name = if (a.note.isEmpty()) a.label else "${a.label}\n(${a.note})"
            row.addView(text(name), weightParams())
            val picker = NumberPicker(this).apply {
                minValue = 1
                maxValue = 20
                value = s.getAttribute(p, a).coerceIn(1, 20)
                wrapSelectorWheel = false
            }
            pickers[a] = picker
            row.addView(picker)
            col.addView(row)
        }
        val pending = LinkedHashMap<RelativeAttribute, RelEdit>()
        col.addView(header("\nMore attributes"))
        col.addView(text("These are stored relative to a hidden base, so the app cannot read the number shown in game. " +
            "Use Set to type the number you see in game and the new number (exact), or +1 / -1 / Min / Max. " +
            "Check the result in game."))
        val gk = s.isGoalkeeper(p)
        for (a in RelativeAttribute.values()) {
            if (a.goalkeeperOnly && !gk) continue
            col.addView(relativeRow(s, p, a, pending))
        }
        if (!gk) col.addView(text("Aerial: goalkeepers only for now (outfield players use data that is not decoded yet)."))
        AlertDialog.Builder(this)
            .setTitle(p.name)
            .setView(scroll(col))
            .setPositiveButton("Apply") { _, _ ->
                val changes = ArrayList<String>()
                for ((a, picker) in pickers) {
                    val old = s.getAttribute(p, a)
                    if (old != picker.value) {
                        s.setAttribute(p, a, picker.value)
                        changes.add("${a.label} $old->${picker.value}")
                    }
                }
                for ((a, e) in pending) {
                    val old = s.rawSlots(p, a)
                    if (!old.contentEquals(e.raw)) {
                        try {
                            s.writeRaw(p, a, e.raw)
                            changes.add("${a.label} ${e.text} (raw ${old.joinToString("/")}->${e.raw.joinToString("/")})")
                        } catch (ex: IllegalArgumentException) {
                            AppLog.error("Edit ${p.name}: ${a.label} not changed", ex)
                        }
                    }
                }
                if (changes.isNotEmpty()) {
                    State.dirty = true
                    AppLog.info("Edit ${p.name} (attr #${p.attrIndex}): ${changes.joinToString()}")
                    toast("Changed: ${changes.joinToString { it.substringBefore(" (raw") }}")
                    updateStatus()
                    showTab(TAB_PLAYERS)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    /** A pending change to a relative attribute: new raw values and a short description. */
    private class RelEdit(val raw: IntArray, val text: String)

    private fun relativeRow(s: SaveFile, p: SaveFile.Player, a: RelativeAttribute, pending: MutableMap<RelativeAttribute, RelEdit>): View {
        val box = column().apply { setPadding(0, dp(6), 0, dp(2)) }
        val original = s.rawSlots(p, a)
        val status = TextView(this).apply { setPadding(dp(8), 0, 0, 0) }
        val title = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        title.addView(TextView(this).apply { text = a.label; setTypeface(typeface, Typeface.BOLD) })
        title.addView(status, weightParams())
        box.addView(title)

        // Running total of +1/-1 presses since the dialog opened.
        var steps = 0
        fun show() {
            val e = pending[a]
            status.text = when {
                e == null || e.raw.contentEquals(original) -> "unchanged"
                else -> e.text
            }
        }
        fun setPending(raw: IntArray, text: String, clamped: Boolean) {
            pending[a] = RelEdit(raw, if (clamped) "$text (limit reached, check in game)" else text)
            show()
        }
        fun shiftBy(d: Int) {
            steps += d
            val raw = SaveFile.shiftRaw(original, steps)
            setPending(raw, if (steps > 0) "+$steps" else "$steps", SaveFile.shiftClamps(original, steps))
        }
        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun small(t: String, onClick: () -> Unit) = button(t, onClick).apply {
            textSize = 12f
            minWidth = 0
            minimumWidth = 0
            setPadding(dp(4), 0, dp(4), 0)
        }
        buttons.addView(small("-1") { shiftBy(-1) }, weightParams())
        buttons.addView(small("+1") { shiftBy(1) }, weightParams())
        buttons.addView(small("Min") {
            steps = 0
            setPending(IntArray(original.size) { SaveFile.RAW_MIN }, "Min", false)
        }, weightParams())
        buttons.addView(small("Max") {
            steps = 0
            setPending(IntArray(original.size) { SaveFile.RAW_MAX }, "Max", false)
        }, weightParams())
        buttons.addView(small("Set") {
            askShownAndNew(a.label) { now, target ->
                steps = 0
                val raw = SaveFile.shiftRaw(original, target - now)
                setPending(raw, "$now -> $target", SaveFile.shiftClamps(original, target - now))
            }
        }, weightParams())
        buttons.addView(small("Undo") {
            steps = 0
            pending.remove(a)
            show()
        }, weightParams())
        box.addView(buttons)
        show()
        return box
    }

    /** Asks for the value shown in game now and the new value, both 1-20. */
    private fun askShownAndNew(label: String, onOk: (Int, Int) -> Unit) {
        fun picker(start: Int) = NumberPicker(this).apply {
            minValue = 1
            maxValue = 20
            value = start
            wrapSelectorWheel = false
        }
        val now = picker(10)
        val target = picker(20)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        fun labelled(t: String, v: View) = column().apply {
            gravity = Gravity.CENTER_HORIZONTAL
            addView(text(t).apply { gravity = Gravity.CENTER })
            addView(v)
        }
        row.addView(labelled("Shown in game now", now), weightParams())
        row.addView(labelled("New value", target), weightParams())
        val col = column()
        col.addView(text("Read $label on the player's profile or In-Game Editor in FMM, before any change. " +
            "If the game shows 1 or 20, the real value can be lower or higher, so the result may be off; use Min or Max instead."))
        col.addView(row)
        AlertDialog.Builder(this)
            .setTitle("Set $label")
            .setView(scroll(col))
            .setPositiveButton("OK") { _, _ ->
                now.clearFocus()
                target.clearFocus()
                onOk(now.value, target.value)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ------------------------------------------------------------------ save info

    private fun infoTab(): View {
        val col = column()
        val s = State.save
        if (s == null) {
            col.addView(text("Open a save first."))
            return scroll(col)
        }
        val squad = s.managedClub?.let { c -> s.players.count { it.club == c } } ?: 0
        col.addView(header("Save"))
        col.addView(text("File: ${State.fileName} (${money.format(s.bytes.size)} bytes)"))
        col.addView(text("Title: ${s.title}"))
        col.addView(text("Game date: ${s.gameDate ?: "?"}"))
        col.addView(text("Manager: ${s.managerName ?: "?"}"))
        col.addView(text("Club: ${s.managedClub ?: "?"} ($squad named players)"))
        col.addView(text("Club record: ${s.club?.let { "${it.name} (index ${it.index}, id ${it.id})" } ?: "not found"}"))
        col.addView(text("Transfer Budget: ${if (s.clubBudget != null) "found automatically" else "not found automatically (use manual search)"}"))
        col.addView(text("Wage Budget: ${s.wageBudget?.let { "£${money.format(s.readMoney(it.offset))} per week" } ?: "not found"}"))
        col.addView(text("People in database: ${s.personCount}, attribute records: ${s.attrCount}"))
        col.addView(text("Named players in save: ${s.players.size}"))
        col.addView(text("\nFMM Mania ${versionName()} • edits are written only when you tap \"Save as new file\"."))
        return scroll(col)
    }

    // ------------------------------------------------------------------ log

    private fun logTab(): View {
        val col = column()
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(button("Refresh") { showTab(TAB_LOG) }, weightParams())
        row.addView(button("Copy") {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("FMM Mania log", AppLog.read()))
            toast("Log copied")
        }, weightParams())
        row.addView(button("Share") {
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "FMM Mania ${versionName()} log")
                putExtra(Intent.EXTRA_TEXT, AppLog.read())
            }
            startActivity(Intent.createChooser(i, "Share log"))
        }, weightParams())
        row.addView(button("Clear") { AppLog.clear(); showTab(TAB_LOG) }, weightParams())
        col.addView(row)
        val log = AppLog.read().ifEmpty { "(empty)" }
        col.addView(scroll(TextView(this).apply {
            text = log
            typeface = Typeface.MONOSPACE
            textSize = 11f
            setTextIsSelectable(true)
        }), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        return col
    }

    // ------------------------------------------------------------------ files

    private fun openSave() {
        if (State.dirty) {
            AlertDialog.Builder(this)
                .setTitle("Unsaved changes")
                .setMessage("Changes to ${State.fileName} have not been saved. Open another save anyway?")
                .setPositiveButton("Open anyway") { _, _ -> pickSave() }
                .setNegativeButton("Cancel", null)
                .show()
        } else {
            pickSave()
        }
    }

    private fun pickSave() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(i, REQ_OPEN)
    }

    private fun saveAs() {
        if (State.save == null) {
            toast("Open a save first")
            return
        }
        val base = State.fileName.substringBeforeLast('.')
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_TITLE, "${base}_edited.dat")
        }
        startActivityForResult(i, REQ_SAVE)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data ?: return
        if (resultCode != RESULT_OK) return
        when (requestCode) {
            REQ_OPEN -> load(uri)
            REQ_SAVE -> write(uri)
        }
    }

    private fun load(uri: Uri) {
        status.text = "Loading…"
        val name = displayName(uri)
        Thread {
            try {
                val bytes = contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                AppLog.info("Open $name (${bytes.size} bytes)")
                val save = SaveFile(bytes)
                AppLog.info("Parsed: title='${save.title}', persons=${save.personCount}@${save.personBase}, attrs=${save.attrCount}@${save.attrBase}, named players=${save.players.size}")
                AppLog.info("Club budget: ${save.clubBudgetNote}")
                AppLog.info("Wage budget: ${save.wageBudget?.let { "${it.value} per week at offset ${it.offset}" } ?: "not found"}")
                runOnUiThread {
                    State.save = save
                    State.fileName = name
                    State.dirty = false
                    State.manualMoney = false
                    budgetField = null
                    updateStatus()
                    showTab(tab)
                }
            } catch (e: Throwable) {
                AppLog.error("Failed to open $name", e)
                runOnUiThread {
                    updateStatus()
                    alert("Cannot open this file", "${e.javaClass.simpleName}: ${e.message}\n\nDetails are in the Log tab.")
                }
            }
        }.start()
    }

    private fun write(uri: Uri) {
        val s = State.save ?: return
        Thread {
            try {
                contentResolver.openOutputStream(uri, "wt")!!.use { it.write(s.bytes) }
                AppLog.info("Saved ${s.bytes.size} bytes to $uri")
                runOnUiThread {
                    State.dirty = false
                    updateStatus()
                    toast("Saved. Copy it back to the FMM save folder as fm_save1.dat (or the slot you use).")
                }
            } catch (e: Throwable) {
                AppLog.error("Failed to save", e)
                runOnUiThread { alert("Save failed", "${e.message}\n\nDetails are in the Log tab.") }
            }
        }.start()
    }

    // ------------------------------------------------------------------ helpers

    /** File name as shown by the file picker (document URIs often end in an id, not the name). */
    private fun displayName(uri: Uri): String {
        try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0)?.takeIf { it.isNotBlank() }?.let { return it }
            }
        } catch (e: Exception) {
            AppLog.error("Cannot read file name for $uri", e)
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: "save"
    }

    private fun versionName(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
    } catch (_: Exception) {
        "?"
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun weightParams() = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun scroll(v: View) = ScrollView(this).apply { addView(v) }
    private fun text(t: String) = TextView(this).apply { text = t; setPadding(0, dp(4), 0, dp(4)) }
    private fun header(t: String) = TextView(this).apply {
        text = t; textSize = 18f; setTypeface(typeface, Typeface.BOLD); setTextColor(Color.rgb(0x4A, 0x14, 0x8C))
    }

    private fun numberInput(hintText: String) = EditText(this).apply {
        hint = hintText
        inputType = InputType.TYPE_CLASS_NUMBER
    }

    private fun button(t: String, onClick: () -> Unit) = Button(this).apply {
        text = t
        isAllCaps = false
        setOnClickListener {
            try {
                onClick()
            } catch (e: Throwable) {
                AppLog.error("Action '$t' failed", e)
                alert("Error", "${e.message}\n\nDetails are in the Log tab.")
            }
        }
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()
    private fun alert(title: String, msg: String) {
        AlertDialog.Builder(this).setTitle(title).setMessage(msg).setPositiveButton("OK", null).show()
    }

    /** Simple container that swaps the tab content. */
    class FrameHolder(context: Context) : LinearLayout(context) {
        init {
            orientation = VERTICAL
        }

        fun set(v: View) {
            removeAllViews()
            addView(v, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }
    }

    /** Survives activity recreation (rotation) while the process lives. */
    object State {
        var save: SaveFile? = null
        var fileName: String = ""
        var dirty = false
        var showAllPlayers = false
        var manualMoney = false
    }

    companion object {
        private val TABS = listOf("Club Money", "Players", "Save Info", "Log")
        private const val TAB_MONEY = 0
        private const val TAB_PLAYERS = 1
        private const val TAB_INFO = 2
        private const val TAB_LOG = 3
        private const val REQ_OPEN = 1
        private const val REQ_SAVE = 2
    }
}
