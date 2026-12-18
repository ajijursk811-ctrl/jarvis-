package app.shilex.android.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.shilex.android.Branding
import app.shilex.android.assistant.AssistantViewModel
import app.shilex.android.data.Settings as AppSettings
import app.shilex.android.memory.MemoryStore
import app.shilex.android.notify.NotificationWatch
import app.shilex.android.orb.FloatingOrb
import app.shilex.android.wake.WakeWordModel

@Composable
fun SettingsScreen(assistant: AssistantViewModel) {
    val context = LocalContext.current
    val wakeOn by assistant.wakeWord.collectAsStateWithLifecycle()
    var localOn by remember { mutableStateOf(assistant.localCommands) }
    var networkOn by remember { mutableStateOf(assistant.networkSpeech) }
    var engine by remember { mutableStateOf(assistant.speechEngine) }
    var batteryExempt by remember { mutableStateOf(assistant.batteryExempt) }
    LifecycleResumeEffect(Unit) {
        batteryExempt = assistant.batteryExempt
        engine = assistant.speechEngine
        onPauseOrDispose { }
    }
    val open = { action: String -> context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 12.dp))

        Section("Gemini") {
            InfoRow("API key", "Your own key, encrypted with Android Keystore on this phone. Used only for requests the phone can't handle. Gemini usage counts against your key's limits.") {
                TextButton(onClick = assistant::forgetKey) { Text("Replace") }
            }
            InfoRow("Default assistant", "Long-press Home or swipe from a corner to talk.") {
                TextButton(onClick = { open(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS) }) { Text("Open") }
            }
        }

        Section("Conversation") {
            var talkOn by remember { mutableStateOf(assistant.talkOver) }
            SwitchRow(
                "Talk over ${Branding.ASSISTANT_NAME}",
                "Speak while it answers to cut it off, also on the loudspeaker. An echo canceller on this phone removes its own voice first. Turn off if it cuts itself off.",
                talkOn,
            ) {
                talkOn = it
                assistant.talkOver = it
            }
            var waveOn by remember { mutableStateOf(assistant.waveToStop) }
            SwitchRow(
                "Wave to interrupt",
                "Wave a hand over the top of the phone while ${Branding.ASSISTANT_NAME} speaks to cut it off. With headphones you can also just talk over it.",
                waveOn,
            ) {
                waveOn = it
                assistant.waveToStop = it
            }
        }

        Section("Floating orb") {
            val prefs = remember { AppSettings(context) }
            var orbOn by remember { mutableStateOf(prefs.floatingOrb && FloatingOrb.allowed(context)) }
            LifecycleResumeEffect(Unit) {
                orbOn = prefs.floatingOrb && FloatingOrb.allowed(context)
                onPauseOrDispose { }
            }
            SwitchRow(
                "Use ${Branding.ASSISTANT_NAME} over any app",
                "A small orb floats over your apps. Tap to talk, double-tap to type, drag to move. " +
                    "Needs \"Display over other apps\"; it hides while ${Branding.ASSISTANT_NAME} is open.",
                orbOn,
            ) { on ->
                prefs.floatingOrb = on
                orbOn = on && FloatingOrb.allowed(context)
                if (on && !FloatingOrb.allowed(context)) {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
                FloatingOrb.sync(context)
            }
            var charSize by remember { mutableStateOf(prefs.floatingSize.toFloat()) }
            Text("Character size", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 10.dp))
            androidx.compose.material3.Slider(
                value = charSize,
                onValueChange = { charSize = it },
                onValueChangeFinished = {
                    prefs.floatingSize = charSize.toInt()
                    FloatingOrb.reload(context)
                },
                valueRange = 120f..420f,
            )
            var style by remember { mutableStateOf(prefs.floatingStyle) }
            Text("Floating style", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
            listOf("character" to "Ladki (character)", "button" to "Chhota gol button").forEach { (key, label) ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    androidx.compose.material3.RadioButton(
                        selected = style == key,
                        onClick = {
                            style = key
                            prefs.floatingStyle = key
                            FloatingOrb.reload(context)
                        },
                    )
                    Text(label)
                }
            }
        }

        Section("Personalize") {
            val me = remember { AppSettings(context) }
            var aiName by remember { mutableStateOf(me.assistantName) }
            var themeIndex by remember { mutableStateOf(me.themeIndex) }
            var language by remember { mutableStateOf(me.replyLanguage) }
            androidx.compose.material3.OutlinedTextField(
                value = aiName,
                onValueChange = {
                    aiName = it
                    me.assistantName = it
                    Branding.ASSISTANT_NAME = it.trim().ifEmpty { Branding.DEFAULT_NAME }
                },
                label = { Text("AI ka naam") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            Text("Theme", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
            ThemePrefs.names.forEachIndexed { i, label ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    androidx.compose.material3.RadioButton(
                        selected = themeIndex == i,
                        onClick = {
                            themeIndex = i
                            me.themeIndex = i
                            ThemePrefs.index = i
                        },
                    )
                    Text(label)
                }
            }
            Text("Bhasha (language)", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
            AppSettings.LANGUAGES.forEach { (key, label) ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    androidx.compose.material3.RadioButton(
                        selected = language == key,
                        onClick = {
                            language = key
                            me.replyLanguage = key
                        },
                    )
                    Text(label)
                }
            }
            Text(
                "Naam, theme aur bhasha agli baat-cheet se poori tarah lagte hain.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        Section("Relationship") {
            val rel = remember { AppSettings(context) }
            var userName by remember { mutableStateOf(rel.userName) }
            var callName by remember { mutableStateOf(rel.callName) }
            var birthday by remember { mutableStateOf(rel.birthday) }
            var special by remember { mutableStateOf(rel.specialDay) }
            var specialName by remember { mutableStateOf(rel.specialDayName) }
            var likes by remember { mutableStateOf(rel.likes) }
            var flirty by remember { mutableStateOf(rel.flirty) }
            var cute by remember { mutableStateOf(rel.cutePout) }
            Text(
                "What ${Branding.ASSISTANT_NAME} knows about you stays on this phone. It goes to Gemini only inside the conversation, and only when you talk.",
                style = MaterialTheme.typography.bodySmall,
            )
            androidx.compose.material3.OutlinedTextField(
                value = userName,
                onValueChange = { userName = it; rel.userName = it },
                label = { Text("Your name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            androidx.compose.material3.OutlinedTextField(
                value = callName,
                onValueChange = { callName = it; rel.callName = it },
                label = { Text("What she calls you (jaan, babu...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            androidx.compose.material3.OutlinedTextField(
                value = birthday,
                onValueChange = { birthday = it; rel.birthday = it },
                label = { Text("Your birthday (DD-MM, like 15-08)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            androidx.compose.material3.OutlinedTextField(
                value = special,
                onValueChange = { special = it; rel.specialDay = it },
                label = { Text("A special day (DD-MM)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            androidx.compose.material3.OutlinedTextField(
                value = specialName,
                onValueChange = { specialName = it; rel.specialDayName = it },
                label = { Text("Its name (Anniversary, ...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            androidx.compose.material3.OutlinedTextField(
                value = likes,
                onValueChange = { likes = it; rel.likes = it },
                label = { Text("Things you like") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            SwitchRow(
                "Flirty",
                "Sweet, playful flirting. Never explicit.",
                flirty,
            ) { on ->
                flirty = on
                rel.flirty = on
            }
            SwitchRow(
                "Cute pout",
                "Playful pouting and mock-sulks, never real jealousy. She never makes you feel bad for being away.",
                cute,
            ) { on ->
                cute = on
                rel.cutePout = on
            }
        }

        Section("Shake to wake") {
            val shake = remember { AppSettings(context) }
            var shakeOn by remember { mutableStateOf(shake.shakeWake) }
            var level by remember { mutableStateOf(shake.shakeSensitivity) }
            val askNotice = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
            ) { }
            SwitchRow(
                "Shake to wake ${Branding.ASSISTANT_NAME}",
                "Shake the phone and she wakes up and starts listening. Only the motion sensor is on until you shake, so the green mic dot shows only after the shake. It works while the phone is on and unlocked (a phone in a pocket does nothing). Needs \"Display over other apps\" and a small notification that stays.",
                shakeOn,
            ) { on ->
                shakeOn = on
                shake.shakeWake = on
                if (on && android.os.Build.VERSION.SDK_INT >= 33) {
                    askNotice.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
                if (on && !FloatingOrb.allowed(context)) {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
                app.shilex.android.assistant.ShakeWake.sync(context)
            }
            Text("Kitna zor se hilana hai", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
            listOf(0 to "Zor se (galti se kam jagegi)", 1 to "Normal", 2 to "Halka (aasani se jagegi)").forEach { (value, label) ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    androidx.compose.material3.RadioButton(
                        selected = level == value,
                        onClick = {
                            level = value
                            shake.shakeSensitivity = value
                            app.shilex.android.assistant.ShakeWake.sync(context)
                        },
                    )
                    Text(label)
                }
            }
        }

        Section("Screen wake-up") {
            val screenPrefs = remember { AppSettings(context) }
            var onLocked by remember { mutableStateOf(screenPrefs.wakeWhenLocked) }
            SwitchRow(
                "Wake the screen with my voice",
                "When the phone is locked and you say the wake word, the screen turns on and ${Branding.ASSISTANT_NAME} starts listening. She can chat, tell time and weather, set alarms and timers, and use the torch and music. She does not read your messages, tasks or memory, and she can never unlock your phone or handle your PIN, pattern, face or fingerprint. Needs the wake word switched on.",
                onLocked,
            ) { on ->
                onLocked = on
                screenPrefs.wakeWhenLocked = on
            }
            Text(
                "Say \"screen on karo\" to turn the screen on, and \"phone lock kar do\" (or \"screen off\") to lock it. Locking needs phone control switched on in Accessibility.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        Section("Dimaag aur API keys") {
            val brainVault = remember { app.shilex.android.data.KeyVault(context) }
            val brainPrefs = remember { AppSettings(context) }
            var brain by remember { mutableStateOf(brainPrefs.brainProvider) }
            var openRouterKey by remember { mutableStateOf("") }
            var openRouterSaved by remember { mutableStateOf(brainVault.read("openrouter_api_key") != null) }
            Text("Dimaag (kaun sochega)", style = MaterialTheme.typography.titleMedium)
            listOf("gemini" to "Gemini (default)", "openrouter" to "OpenRouter").forEach { (key, label) ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    androidx.compose.material3.RadioButton(
                        selected = brain == key,
                        onClick = {
                            brain = key
                            brainPrefs.brainProvider = key
                        },
                    )
                    Text(label)
                }
            }
            Text(
                "Gemini ki key wahi rahegi (Gemini section mein). OpenRouter ke liye neeche key daalo.",
                style = MaterialTheme.typography.bodySmall,
            )
            androidx.compose.material3.OutlinedTextField(
                value = openRouterKey,
                onValueChange = { openRouterKey = it },
                label = { Text(if (openRouterSaved) "OpenRouter key (saved): naya paste karo" else "OpenRouter API key") },
                singleLine = true,
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            var openRouterConfirm by remember { mutableStateOf(false) }
            Text(
                if (openRouterSaved) "OpenRouter key save hai (aakhri 4: ${brainVault.read("openrouter_api_key")?.takeLast(4) ?: "-"})" else "OpenRouter key save nahi hai",
                style = MaterialTheme.typography.bodySmall,
            )
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                TextButton(onClick = {
                    if (openRouterKey.isNotBlank()) {
                        brainVault.write("openrouter_api_key", openRouterKey.trim())
                        openRouterSaved = true
                        openRouterKey = ""
                        openRouterConfirm = false
                    }
                }) { Text("Save") }
                TextButton(onClick = {
                    if (openRouterConfirm) {
                        brainVault.remove("openrouter_api_key")
                        openRouterSaved = false
                        openRouterConfirm = false
                    } else {
                        openRouterConfirm = true
                    }
                }) { Text(if (openRouterConfirm) "Pakka hatana hai? Dobara dabao" else "Hatao") }
            }
        }

        Section("Awaaz (kaun bolegi)") {
            val voiceVault = remember { app.shilex.android.data.KeyVault(context) }
            val voicePrefs = remember { AppSettings(context) }
            var voiceProvider by remember { mutableStateOf(voicePrefs.voiceProvider) }
            var elevenKey by remember { mutableStateOf("") }
            var elevenSaved by remember { mutableStateOf(voiceVault.read("elevenlabs_api_key") != null) }
            var elevenVoice by remember { mutableStateOf(voicePrefs.elevenVoiceId) }
            Text("Awaaz", style = MaterialTheme.typography.titleMedium)
            listOf("gemini" to "Gemini Live ki awaaz (default)", "elevenlabs" to "ElevenLabs ki awaaz").forEach { (key, label) ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    androidx.compose.material3.RadioButton(
                        selected = voiceProvider == key,
                        onClick = {
                            voiceProvider = key
                            voicePrefs.voiceProvider = key
                        },
                    )
                    Text(label)
                }
            }
            androidx.compose.material3.OutlinedTextField(
                value = elevenKey,
                onValueChange = { elevenKey = it },
                label = { Text(if (elevenSaved) "ElevenLabs key (saved): naya paste karo" else "ElevenLabs API key") },
                singleLine = true,
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            androidx.compose.material3.OutlinedTextField(
                value = elevenVoice,
                onValueChange = {
                    elevenVoice = it
                    voicePrefs.elevenVoiceId = it.trim()
                },
                label = { Text("ElevenLabs voice ID") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            var elevenConfirm by remember { mutableStateOf(false) }
            Text(
                if (elevenSaved) "ElevenLabs key save hai (aakhri 4: ${voiceVault.read("elevenlabs_api_key")?.takeLast(4) ?: "-"})" else "ElevenLabs key save nahi hai",
                style = MaterialTheme.typography.bodySmall,
            )
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                TextButton(onClick = {
                    if (elevenKey.isNotBlank()) {
                        voiceVault.write("elevenlabs_api_key", elevenKey.trim())
                        elevenSaved = true
                        elevenKey = ""
                        elevenConfirm = false
                    }
                }) { Text("Save") }
                TextButton(onClick = {
                    if (elevenConfirm) {
                        voiceVault.remove("elevenlabs_api_key")
                        elevenSaved = false
                        elevenConfirm = false
                    } else {
                        elevenConfirm = true
                    }
                }) { Text(if (elevenConfirm) "Pakka hatana hai? Dobara dabao" else "Hatao") }
            }
            Text(
                "Gemini Live ki awaaz ka chunav upar 'Voice and mode' mein hai. Dono awaaz aur dimaag apni marzi se on karo: " +
                    "kuch bhi automatic nahi badlega.",
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Section("Sweet wishes") {
            val wish = remember { AppSettings(context) }
            var wishOn by remember { mutableStateOf(wish.wishes) }
            var morning by remember { mutableStateOf(wish.morningTime) }
            var night by remember { mutableStateOf(wish.nightTime) }
            val askNotify = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
            ) { }
            SwitchRow(
                "Good morning, good night and special days",
                "A sweet notification at the times below, and on your birthday and special day. Tap it to open ${Branding.ASSISTANT_NAME}, or use Baat karo to call her. No guilt messages. Switch it off any time.",
                wishOn,
            ) { on ->
                wishOn = on
                wish.wishes = on
                if (on && android.os.Build.VERSION.SDK_INT >= 33) {
                    askNotify.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
                app.shilex.android.reminders.Wishes.schedule(context)
            }
            androidx.compose.material3.OutlinedTextField(
                value = morning,
                onValueChange = {
                    morning = it
                    wish.morningTime = it
                    app.shilex.android.reminders.Wishes.schedule(context)
                },
                label = { Text("Good morning time (HH:MM, like 08:00)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            androidx.compose.material3.OutlinedTextField(
                value = night,
                onValueChange = {
                    night = it
                    wish.nightTime = it
                    app.shilex.android.reminders.Wishes.schedule(context)
                },
                label = { Text("Good night time (HH:MM, like 22:30)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }

        Section("Voice and mode") {
            val vm = remember { AppSettings(context) }
            var voice by remember { mutableStateOf(vm.voice) }
            var mode by remember { mutableStateOf(vm.mode) }
            val girl = voice in AppSettings.GIRL_VOICES
            SwitchRow(
                "Girl voice",
                "On: a girl's voice. Off: a boy's voice. ${Branding.ASSISTANT_NAME} talks as a girl or a boy to match. Applies from the next conversation.",
                girl,
            ) { on ->
                voice = if (on) AppSettings.GIRL_VOICES.first() else AppSettings.BOY_VOICES.first()
                vm.voice = voice
            }
            Text(
                if (girl) "Ladki ki awaaz chuno" else "Ladke ki awaaz chuno",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 12.dp),
            )
            (if (girl) AppSettings.GIRL_VOICES else AppSettings.BOY_VOICES).forEach { name ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    androidx.compose.material3.RadioButton(
                        selected = voice == name,
                        onClick = {
                            voice = name
                            vm.voice = name
                        },
                    )
                    Text("$name  (${AppSettings.VOICE_HINTS[name].orEmpty()})")
                }
            }
            InfoRow("Mode", AppSettings.MODE_LABELS[mode] ?: "Girlfriend") {
                TextButton(onClick = {
                    val keys = AppSettings.MODE_LABELS.keys.toList()
                    mode = keys[(keys.indexOf(mode) + 1) % keys.size]
                    vm.mode = mode
                }) { Text("Change") }
            }
        }

        Section("Screen reading") {
            val reading = remember { AppSettings(context) }
            var readingOn by remember { mutableStateOf(reading.screenReading) }
            var sendOn by remember { mutableStateOf(reading.sendWithoutAsking) }
            var connected by remember { mutableStateOf(app.shilex.android.control.ControlService.instance != null) }
            LifecycleResumeEffect(Unit) {
                connected = app.shilex.android.control.ControlService.instance != null
                onPauseOrDispose { }
            }
            SwitchRow(
                "Let ${Branding.ASSISTANT_NAME} see my screen",
                "When on, ${Branding.ASSISTANT_NAME} can read the app in front and look at the screen (pictures, videos, games) when you ask \"what's on my screen?\". The screenshot goes to Gemini only for that question and is never stored. Banking, payment, password and Settings apps are never read.",
                readingOn,
            ) { on ->
                readingOn = on
                reading.screenReading = on
            }
            SwitchRow(
                "Send messages without asking",
                "When on, ${Branding.ASSISTANT_NAME} taps Send itself after typing a message (WhatsApp, and Send buttons in other chat apps). Nothing waits for your tap, so check the name and the words when you speak. Calls, deleting and payments still ask or are refused. Needs Screen reading on.",
                sendOn,
                enabled = readingOn,
            ) { on ->
                sendOn = on
                reading.sendWithoutAsking = on
            }
            InfoRow(
                "Connection",
                if (connected) "Connected: ${Branding.ASSISTANT_NAME} can see the screen." else "Not connected. In Android Accessibility, switch ${Branding.ASSISTANT_NAME} off and on again.",
            ) {
                TextButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }) { Text("Open") }
            }
        }

        Section("Border light") {
            val border = remember { AppSettings(context) }
            var borderOn by remember { mutableStateOf(border.borderLight) }
            var colourIndex by remember { mutableStateOf(border.borderColor) }
            var width by remember { mutableStateOf(border.borderSize.toFloat()) }
            LifecycleResumeEffect(Unit) {
                app.shilex.android.orb.BorderLight.sync(context)
                onPauseOrDispose { }
            }
            SwitchRow(
                "Glowing border",
                "A light runs around the screen edge, even over other apps. It glows brighter and pulses with your voice while ${Branding.ASSISTANT_NAME} listens and speaks. Needs \"Display over other apps\".",
                borderOn,
            ) { on ->
                borderOn = on
                border.borderLight = on
                if (on && !FloatingOrb.allowed(context)) {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
                app.shilex.android.orb.BorderLight.sync(context)
            }
            InfoRow("Colour", app.shilex.android.orb.BorderLight.colourNames[colourIndex % 5]) {
                TextButton(onClick = {
                    colourIndex = (colourIndex + 1) % 5
                    border.borderColor = colourIndex
                    app.shilex.android.orb.BorderLight.sync(context)
                }) { Text("Change") }
            }
            Text("Size", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 10.dp))
            androidx.compose.material3.Slider(
                value = width,
                onValueChange = {
                    width = it
                    border.borderSize = it.toInt()
                    app.shilex.android.orb.BorderLight.sync(context)
                },
                valueRange = 3f..30f,
            )
        }

        Section("Notifications") {
            var notifyOn by remember { mutableStateOf(NotificationWatch.allowed(context)) }
            LifecycleResumeEffect(Unit) {
                notifyOn = NotificationWatch.allowed(context)
                onPauseOrDispose { }
            }
            InfoRow(
                "What did I miss?",
                (if (notifyOn) "On. " else "Off. ") +
                    "Ask \"what did I miss?\" and hear messages from people first. Notifications stay in memory on this " +
                    "phone; Gemini gets a short summary only when you ask, with codes hidden.",
            ) {
                TextButton(onClick = { open(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) }) { Text(if (notifyOn) "Change" else "Turn on") }
            }
        }

        Section("Wake word") {
            if (assistant.wakeWordAvailable) {
                SwitchRow(
                    "Say \"${WakeWordModel.PHRASE}\"",
                    "Heard on this phone only. Test model: not for release builds.",
                    wakeOn,
                ) { assistant.setWakeWord(it) }
                VoiceSetupRow(
                    saved = assistant.voiceSaved,
                    record = assistant::recordVoiceSample,
                    onSave = assistant::saveVoice,
                    onForget = assistant::forgetVoice,
                )
            } else {
                InfoRow("Not in this build", "The wake word ships once ${Branding.ASSISTANT_NAME} has its own model.")
            }
        }

        Section("Local commands") {
            SwitchRow(
                "Handle simple commands on the phone",
                "Volume, music, flashlight, apps, time, timers and alarms run here, without Gemini.",
                localOn,
            ) {
                localOn = it
                assistant.localCommands = it
            }
            SwitchRow(
                "Use the phone's speech service",
                "Better Hinglish, but sends what you say after the wake word to that service (usually Google) and needs internet. Off: speech stays on this phone.",
                networkOn,
                enabled = localOn,
            ) {
                networkOn = it
                assistant.networkSpeech = it
                engine = assistant.speechEngine
            }
            InfoRow("Speech heard by", engineText(engine))
        }

        Section("Learning") {
            var learnOn by remember { mutableStateOf(assistant.learning) }
            var learned by remember { mutableStateOf(assistant.learnedSummary()) }
            SwitchRow(
                "Learn from how I use ${Branding.ASSISTANT_NAME}",
                "Kept only on this phone: which commands you use and when, and your own phrases once Gemini has understood them. Never contacts.",
                learnOn,
            ) {
                learnOn = it
                assistant.learning = it
            }
            InfoRow("What it knows", learned) {
                TextButton(onClick = {
                    assistant.forgetLearned()
                    learned = assistant.learnedSummary()
                }) { Text("Forget") }
            }
        }

        Section("Permissions") {
            ControlCard(Modifier.padding(vertical = 8.dp), showWhenOn = true)
            InfoRow("Background running", if (batteryExempt) "Allowed. The phone won't stop the wake word." else "The phone may stop the wake word to save battery. Allow ${Branding.ASSISTANT_NAME} under Battery → Unrestricted.") {
                TextButton(onClick = { open(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) }) { Text("Open") }
            }
        }

        Section("Privacy") {
            InfoRow(
                "What leaves the phone",
                "The wake word and local commands stay on this phone. Gemini gets only requests the phone can't handle. " +
                    "Nothing is recorded. The diagnostic log keeps timings and states, never your words.",
            )
            InfoRow("Standby", "Between requests only the wake word runs; Gemini is disconnected.")
            val memory = remember { MemoryStore(context) }
            var notes by remember { mutableStateOf(memory.notes().size) }
            LifecycleResumeEffect(Unit) {
                notes = memory.notes().size
                onPauseOrDispose { }
            }
            InfoRow(
                "What ${Branding.ASSISTANT_NAME} remembers",
                "$notes note(s) you asked it to remember, kept on this phone only. Gemini sees one only when you ask about it.",
            ) {
                if (notes > 0) TextButton(onClick = { memory.clearNotes().also { notes = 0 } }) { Text("Forget all") }
            }
        }

        Section("About") {
            InfoRow(Branding.ASSISTANT_NAME, "Version ${versionName(context)}")
        }
        Spacer(Modifier.height(8.dp))
    }
}

private fun engineText(engine: String?) = when (engine) {
    "on-device" -> "The phone's on-device recogniser. No internet needed."
    "offline" -> "Offline model on this phone (Vosk). No internet needed; best with English words."
    "network" -> "The phone's speech service (usually Google). Needs internet."
    else -> "Nothing local is available, so Gemini hears every request."
}

private fun versionName(context: android.content.Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
