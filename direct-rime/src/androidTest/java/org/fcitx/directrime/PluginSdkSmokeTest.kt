package org.fcitx.directrime

import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Exercise the packaged EVO Lua runtime, compiled rewrite data and persisted LevelDB together. */
class PluginSdkSmokeTest {
    private fun profile(files: Map<String, String>): ByteArray = ByteArrayOutputStream().apply {
        ZipOutputStream(this).use { zip ->
            files.forEach { (name, contents) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(contents.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
    }.toByteArray()

    @Test fun packagedRecognizerAcceptsKeypadDigitsAndOperatorsInACommand(): Unit = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val files = mapOf(
            "default.yaml" to "config_version: '1'\nschema_list:\n  - schema: keypad_probe\n",
            "keypad_probe.schema.yaml" to """
                schema: {schema_id: keypad_probe, name: Keypad probe, version: '1'}
                engine:
                  processors: [recognizer, key_binder, speller, express_editor]
                  segmentors: [matcher, abc_segmentor, fallback_segmentor]
                  translators: [echo_translator]
                recognizer:
                  patterns: {numeric_command: '^Q[0-9.+*/%-]+$'}
                key_binder:
                  bindings: [{accept: KP_Decimal, send: period, when: composing}]
                speller: {alphabet: Q}
            """.trimIndent()
        )
        val archive = profile(files)
        try {
            assertTrue(RimeRuntime.deploy(context, profile = { ByteArrayInputStream(archive) }))
            val generation = RimeRuntime.newGeneration()
            var state = RimeRuntime.begin(context, generation, "keypad.editor")!!
            for (key in listOf('Q'.code, 0xffb4, 0xffae, 0xffb5, 0xff08, 0xffb6, '+'.code, 0xffb2)) {
                state = RimeRuntime.key(generation, key)!!
            }
            assertEquals("Q4.6+2", state.candidates.firstOrNull())
        } finally {
            assertTrue(RimeRuntime.deploy(context, smoke = true))
        }
    }

    @Test fun luaMemoryAndRewriteSurviveEngineRestart(): Unit = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val files = mapOf(
            "default.yaml" to "config_version: '1.0'\nschema_list:\n  - schema: sdk_smoke\n",
            "sdk_smoke.schema.yaml" to """
                schema:
                  schema_id: sdk_smoke
                  name: SDK smoke
                  version: '1.0'
                engine:
                  processors: [speller, selector, navigator, express_editor]
                  segmentors: [abc_segmentor, fallback_segmentor]
                  # The first Memory for this UserDB owns writes. The table translator
                  # declares the shared database to EVO's sync discovery.
                  translators: [lua_translator@*sdk_smoke, table_translator]
                speller:
                  alphabet: abcdefghijklmnopqrstuvwxyz
                translator:
                  dictionary: sdk_smoke
                  enable_user_dict: true
                  user_dict_mode: auto
                  enable_sentence: false
                build:
                  ${'$'}sdk_smoke:
                    type: dictionary
                  ${'$'}sdk_conversion:
                    type: rewrite
                    files: [sdk_conversion.txt]
            """.trimIndent(),
            "sdk_smoke.dict.yaml" to "---\nname: sdk_smoke\nversion: '1.0'\nsort: by_weight\n...\n你\tni\t1000\n",
            "sdk_conversion.txt" to "汉语\t漢語\n",
            "lua/sdk_smoke.lua" to """
                local M = {}
                function M.init(env)
                  env.memory = Memory(env.engine, env.engine.schema)
                  env.rewrite = assert(RewriteLookup("sdk_conversion"))
                end
                function M.func(input, seg, env)
                  if input == "write" then
                    local entry = DictEntry()
                    entry.text = env.rewrite:lookup("汉语")
                    assert(entry.text ~= "")
                    entry.custom_code = "sdk "
                    assert(env.memory:update_userdict(entry, 1, ""), "Lua Memory did not write the UserDB")
                    yield(Candidate("sdk_smoke", seg.start, seg._end, entry.text, _VERSION))
                  elseif input == "read" then
                    env.memory:user_lookup("sdk", true)
                    for entry in env.memory:iter_user() do
                      for i = 1, 32 do
                        yield(Candidate("sdk_smoke", seg.start, seg._end, entry.text, _VERSION))
                      end
                    end
                  end
                end
                return M
            """.trimIndent()
        )
        val bytes = profile(files)
        try {
            assertTrue(RimeRuntime.deploy(context, profile = { ByteArrayInputStream(bytes) }))
            var generation = RimeRuntime.newGeneration()
            var state = RimeRuntime.begin(context, generation, "sdk.smoke")!!
            assertTrue(state.gateMessage, state.ready)
            "write".forEach { state = RimeRuntime.key(generation, it.code)!! }
            assertEquals("漢語", state.candidates.firstOrNull())
            assertTrue(state.comments.firstOrNull() in setOf("Lua 5.1", "Lua 5.4"))
            assertEquals("漢語", RimeRuntime.action(state, 1, 0)!!.commit)
            // An interrupted snapshot restore must not become a user dictionary
            // on the next sync. Use this APK's sandbox and the real packaged SDK.
            val residue = File(context.filesDir, "rime/user/.temp.userdb")
            assertTrue(residue.isDirectory || residue.mkdirs())
            val marker = File(residue, "keep-for-test").apply { writeText("scratch residue") }
            assertTrue("A real learned dictionary must sync with .temp.userdb present", RimeRuntime.synchronize(context))
            assertTrue("Enumeration must not delete leftover scratch content", marker.isFile)
            val snapshots = File(context.filesDir, "rime/user/sync").walkTopDown().filter { it.isFile }.toList()
            assertTrue("The real user dictionary must be backed up", snapshots.any { it.name == "sdk_smoke.userdb.tsv" })
            assertFalse(snapshots.any { it.name.startsWith(".temp.userdb") })
            generation = RimeRuntime.newGeneration()
            state = RimeRuntime.begin(context, generation, "sdk.smoke")!!
            assertTrue(state.gateMessage, state.ready)
            "read".forEach { state = RimeRuntime.key(generation, it.code)!! }
            assertEquals("漢語", state.candidates.firstOrNull())
            // Close the VM with a live Lua translation, then reopen the same user database.
            assertTrue(RimeRuntime.deploy(context))
            generation = RimeRuntime.newGeneration()
            state = RimeRuntime.begin(context, generation, "sdk.smoke")!!
            assertTrue(state.gateMessage, state.ready)
            "read".forEach { state = RimeRuntime.key(generation, it.code)!! }
            assertEquals("漢語", state.candidates.firstOrNull())
            assertTrue(state.comments.firstOrNull() in setOf("Lua 5.1", "Lua 5.4"))
            assertEquals("漢語", RimeRuntime.action(state, 1, 0)!!.commit)
            RimeRuntime.end(generation)
        } finally {
            assertTrue(RimeRuntime.deploy(context, smoke = true))
        }
    }

    @Test fun privateCommitSkipsLearningAndHostLogsWithinOneEditor(): Unit = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val bytes = profile(mapOf(
            "default.yaml" to "config_version: '1'\nschema_list:\n  - schema: privacy_probe\n",
            "privacy_probe.schema.yaml" to """
                schema: {schema_id: privacy_probe, name: Privacy fixture, version: '1'}
                engine:
                  processors: [speller, selector, express_editor]
                  segmentors: [abc_segmentor]
                  translators: [lua_translator@*privacy_log, script_translator]
                speller: {alphabet: abcdefghijklmnopqrstuvwxyz}
                translator: {dictionary: privacy_probe, enable_user_dict: true, user_dict_mode: auto, enable_completion: false}
                build:
                  ${'$'}privacy_probe: {type: dictionary}
            """.trimIndent(),
            "privacy_probe.dict.yaml" to "---\nname: privacy_probe\nversion: '1'\nsort: by_weight\n...\nordinary\tjia\t100\nprivate\tyi\t100\nresumed\tbing\t100\nlookup\tcha\t100\n",
            "lua/privacy_log.lua" to """
                local markers = {jia='fixture:ordinary', yi='fixture:private', bing='fixture:resumed'}
                return {func = function(input)
                  if markers[input] then log.error(markers[input]) end
                end}
            """.trimIndent()
        ))
        val previousSink = Native.engineLogSink
        val logs = ConcurrentLinkedQueue<String>()
        try {
            Native.engineLogSink = { level, text -> if (level == 'E' && text.startsWith("fixture:")) logs.add(text) }
            assertTrue(RimeRuntime.deploy(context, profile = { ByteArrayInputStream(bytes) }))
            val generation = RimeRuntime.newGeneration()
            var state = RimeRuntime.begin(context, generation, "fixture.editor")!!
            suspend fun choose(keys: String, expected: String) {
                for (key in keys) state = RimeRuntime.key(generation, key.code)!!
                assertEquals(expected, state.candidates.firstOrNull())
                state = RimeRuntime.action(state, 1, 0)!!
                if (state.commit.isEmpty()) state = RimeRuntime.action(state, 10)!!
                assertEquals(expected, state.commit)
                // EVO keeps the last frequency edit undoable until the next lookup.
                // Cross that boundary in all three policies before inspecting durable learning.
                for (key in "cha") state = RimeRuntime.key(generation, key.code)!!
                assertTrue(state.preedit.isNotEmpty())
                assertTrue(state.candidates.contains("lookup"))
                state = RimeRuntime.key(generation, 0xff1b)!! // Escape discards only the unfinished lookup.
                assertTrue(state.preedit.isEmpty() && state.commit.isEmpty())
            }
            choose("jia", "ordinary")
            state = RimeRuntime.action(state, 18, 1)!!
            choose("yi", "private")
            state = RimeRuntime.action(state, 18, 0)!!
            choose("bing", "resumed")
            assertEquals(setOf("fixture:ordinary", "fixture:resumed"), logs.toSet())
            assertTrue(RimeRuntime.synchronize(context))
            val backup = File(context.filesDir, "rime/user/sync").walkTopDown()
                .single { it.isFile && it.name == "privacy_probe.userdb.tsv" }
            val words = backup.readLines().filter { it.isNotBlank() && !it.startsWith('#') }
                .map { it.split('\t')[1] }
            assertEquals(listOf("ordinary", "resumed"), words.sorted())
        } finally {
            Native.engineLogSink = previousSink
            assertTrue(RimeRuntime.deploy(context, smoke = true))
        }
    }
}
