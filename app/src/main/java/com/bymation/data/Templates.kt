package com.bymation.data

/** Vorlagen für die Galerie – ein Tipp, kurz anpassen, fertig. */
data class Template(
    val title: String,
    val description: String,
    val section: String,
    val build: () -> Automation,
) {
    val preview: Automation by lazy { build() }
}

private const val SECTION_REPLIES = "Auto-Antworten"
private const val SECTION_ROUTINES = "Routinen"
private const val SECTION_SHORTCUTS = "Kurzbefehle"

private val popularMessengers = listOf(
    "com.whatsapp",
    "org.telegram.messenger",
    "org.thoughtcrime.securesms",
    "com.google.android.apps.messaging",
)

val Templates: List<Template> = listOf(
    Template(
        "Bin am Fahren",
        "Antwortet auf jede Nachricht, dass du gerade Auto fährst.",
        SECTION_REPLIES,
    ) {
        Automation(
            name = "Bin am Fahren",
            icon = "car",
            color = 1,
            enabled = true,
            trigger = MessageTrigger(sms = true, apps = popularMessengers, cooldownMinutes = 30),
            actions = listOf(
                ReplyAction("Ich fahre gerade Auto 🚗 und melde mich, sobald ich angekommen bin."),
            ),
        )
    },
    Template(
        "Im Meeting",
        "Antwortet werktags tagsüber automatisch, dass du beschäftigt bist.",
        SECTION_REPLIES,
    ) {
        Automation(
            name = "Im Meeting",
            icon = "work",
            color = 0,
            trigger = MessageTrigger(
                sms = true,
                apps = popularMessengers,
                window = TimeWindow(startMinute = 9 * 60, endMinute = 17 * 60),
                cooldownMinutes = 60,
            ),
            actions = listOf(ReplyAction("Bin gerade in einem Meeting – ich melde mich später bei dir, {name}.")),
        )
    },
    Template(
        "Wo bist du?",
        "Erkennt „Wo bist du?“ oder „Wann kommst du?“ und antwortet sofort.",
        SECTION_REPLIES,
    ) {
        Automation(
            name = "Wo bist du?",
            icon = "place",
            color = 3,
            trigger = MessageTrigger(
                sms = true,
                apps = popularMessengers,
                match = TextMatch(MatchMode.CONTAINS, listOf("wo bist du", "wann kommst du", "bist du unterwegs")),
                cooldownMinutes = 10,
            ),
            actions = listOf(ReplyAction("Bin unterwegs – in ca. 10 Minuten da! 🏃")),
        )
    },
    Template(
        "Nachtruhe",
        "Zwischen 22 und 7 Uhr: Antwort, dass du schläfst.",
        SECTION_REPLIES,
    ) {
        Automation(
            name = "Nachtruhe",
            icon = "moon",
            color = 8,
            trigger = MessageTrigger(
                sms = true,
                apps = popularMessengers,
                window = TimeWindow(22 * 60, 7 * 60),
                cooldownMinutes = 480,
            ),
            actions = listOf(
                ReplyAction("Ich schlafe gerade 😴 und antworte dir morgen früh."),
                MarkReadAction(),
            ),
        )
    },
    Template(
        "Danke-Bot",
        "Antwortet freundlich auf „Danke“.",
        SECTION_REPLIES,
    ) {
        Automation(
            name = "Danke-Bot",
            icon = "heart",
            color = 7,
            trigger = MessageTrigger(
                sms = true,
                apps = popularMessengers,
                match = TextMatch(MatchMode.CONTAINS, listOf("danke", "dankeschön")),
                cooldownMinutes = 60,
            ),
            actions = listOf(ReplyAction("Sehr gerne! 😊")),
        )
    },
    Template(
        "Notfall-Codewort",
        "Wenn jemand „Notfall“ schreibt: laut klingeln und Alarm-Mitteilung.",
        SECTION_REPLIES,
    ) {
        Automation(
            name = "Notfall-Codewort",
            icon = "bell",
            color = 6,
            trigger = MessageTrigger(
                sms = true,
                apps = popularMessengers,
                match = TextMatch(MatchMode.CONTAINS, listOf("notfall")),
                cooldownMinutes = 2,
            ),
            actions = listOf(
                VolumeAction(AudioStream.RING, 100),
                VibrateAction(VibratePattern.HEARTBEAT),
                NotifyAction("Notfall von {name}", "{nachricht}"),
                ReplyAction("Habe deine Nachricht gesehen – ich melde mich sofort!"),
            ),
        )
    },
    Template(
        "Guten Morgen",
        "Werktags um 7 Uhr: Begrüßung vorlesen und Medienlautstärke anpassen.",
        SECTION_ROUTINES,
    ) {
        Automation(
            name = "Guten Morgen",
            icon = "sun",
            color = 4,
            trigger = TimeTrigger(7, 0, listOf(1, 2, 3, 4, 5)),
            actions = listOf(
                VolumeAction(AudioStream.MEDIA, 40),
                SpeakAction("Guten Morgen! Es ist {uhrzeit} Uhr. Hab einen schönen Tag."),
            ),
        )
    },
    Template(
        "Schlafenszeit",
        "Um 23 Uhr auf Vibration stellen und Erinnerung anzeigen.",
        SECTION_ROUTINES,
    ) {
        Automation(
            name = "Schlafenszeit",
            icon = "moon",
            color = 0,
            trigger = TimeTrigger(23, 0),
            actions = listOf(
                RingerAction(RingerMode.VIBRATE),
                NotifyAction("Schlafenszeit 🌙", "Handy weglegen und gut schlafen!"),
            ),
        )
    },
    Template(
        "Akku schwach",
        "Unter 15 %: Mitteilung und Lautstärke reduzieren.",
        SECTION_ROUTINES,
    ) {
        Automation(
            name = "Akku schwach",
            icon = "battery",
            color = 6,
            trigger = BatteryTrigger(15, below = true),
            actions = listOf(
                NotifyAction("Akku bei {akku} %", "Zeit, das Ladegerät zu suchen."),
                VolumeAction(AudioStream.MEDIA, 30),
            ),
        )
    },
    Template(
        "Lade-Bestätigung",
        "Kurze Vibration, sobald das Ladegerät steckt.",
        SECTION_ROUTINES,
    ) {
        Automation(
            name = "Lade-Bestätigung",
            icon = "power",
            color = 3,
            trigger = ChargerTrigger(connected = true),
            actions = listOf(VibrateAction(VibratePattern.DOUBLE)),
        )
    },
    Template(
        "Taschenlampe",
        "Licht an oder aus – mit einem Tipp.",
        SECTION_SHORTCUTS,
    ) {
        Automation(name = "Taschenlampe", icon = "flash", color = 4, actions = listOf(FlashlightAction(ToggleMode.TOGGLE)))
    },
    Template(
        "Fokus-Modus",
        "Vibration, Medien leise und eine Erinnerung.",
        SECTION_SHORTCUTS,
    ) {
        Automation(
            name = "Fokus-Modus",
            icon = "bulb",
            color = 8,
            actions = listOf(
                RingerAction(RingerMode.VIBRATE),
                VolumeAction(AudioStream.MEDIA, 0),
                NotifyAction("Fokus aktiv", "Seit {uhrzeit} Uhr – bleib dran!"),
            ),
        )
    },
    Template(
        "Bin unterwegs",
        "Schickt eine vorbereitete SMS an einen Kontakt.",
        SECTION_SHORTCUTS,
    ) {
        Automation(
            name = "Bin unterwegs",
            icon = "car",
            color = 5,
            actions = listOf(SendSmsAction("", "Bin unterwegs – bis gleich! (gesendet um {uhrzeit})")),
        )
    },
    Template(
        "Smart-Home Webhook",
        "Schaltet z. B. das Licht über einen Webhook.",
        SECTION_SHORTCUTS,
    ) {
        Automation(
            name = "Licht an",
            icon = "home",
            color = 2,
            actions = listOf(WebhookAction("https://", HttpMethod.POST, "{\"state\": \"on\"}")),
        )
    },
)
