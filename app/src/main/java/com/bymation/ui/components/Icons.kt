package com.bymation.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Webhook
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.ui.graphics.vector.ImageVector
import com.bymation.data.Action
import com.bymation.data.BatteryTrigger
import com.bymation.data.ChargerTrigger
import com.bymation.data.ClipboardAction
import com.bymation.data.FlashlightAction
import com.bymation.data.MarkReadAction
import com.bymation.data.MessageTrigger
import com.bymation.data.NotifyAction
import com.bymation.data.OpenAppAction
import com.bymation.data.OpenUrlAction
import com.bymation.data.ReplyAction
import com.bymation.data.RingerAction
import com.bymation.data.SendSmsAction
import com.bymation.data.SpeakAction
import com.bymation.data.TimeTrigger
import com.bymation.data.Trigger
import com.bymation.data.VibrateAction
import com.bymation.data.VolumeAction
import com.bymation.data.WaitAction
import com.bymation.data.WebhookAction

/** Symbole, die man Kurzbefehlen und Automationen zuweisen kann. */
object AppIcons {
    val catalog: List<Pair<String, ImageVector>> = listOf(
        "bolt" to Icons.Rounded.Bolt,
        "chat" to Icons.AutoMirrored.Rounded.Chat,
        "sms" to Icons.Rounded.Sms,
        "reply" to Icons.AutoMirrored.Rounded.Reply,
        "car" to Icons.Rounded.DirectionsCar,
        "work" to Icons.Rounded.Work,
        "moon" to Icons.Rounded.Bedtime,
        "sun" to Icons.Rounded.WbSunny,
        "home" to Icons.Rounded.Home,
        "music" to Icons.Rounded.MusicNote,
        "bell" to Icons.Rounded.Notifications,
        "heart" to Icons.Rounded.Favorite,
        "star" to Icons.Rounded.Star,
        "coffee" to Icons.Rounded.LocalCafe,
        "fitness" to Icons.Rounded.FitnessCenter,
        "flash" to Icons.Rounded.FlashlightOn,
        "time" to Icons.Rounded.Schedule,
        "battery" to Icons.Rounded.BatteryAlert,
        "power" to Icons.Rounded.Power,
        "phone" to Icons.Rounded.Phone,
        "mail" to Icons.Rounded.Mail,
        "web" to Icons.Rounded.Language,
        "code" to Icons.Rounded.Code,
        "gift" to Icons.Rounded.CardGiftcard,
        "place" to Icons.Rounded.Place,
        "camera" to Icons.Rounded.PhotoCamera,
        "game" to Icons.Rounded.SportsEsports,
        "plane" to Icons.Rounded.Flight,
        "book" to Icons.AutoMirrored.Rounded.MenuBook,
        "school" to Icons.Rounded.School,
        "bulb" to Icons.Rounded.Lightbulb,
        "magic" to Icons.Rounded.AutoAwesome,
    )

    private val byKey = catalog.toMap()

    fun get(key: String): ImageVector = byKey[key] ?: Icons.Rounded.Bolt
}

data class Visual(val icon: ImageVector, val color: Int)

fun Trigger.visual(): Visual = when (this) {
    is MessageTrigger -> Visual(Icons.AutoMirrored.Rounded.Chat, 1)
    is TimeTrigger -> Visual(Icons.Rounded.Schedule, 4)
    is ChargerTrigger -> Visual(Icons.Rounded.Power, 3)
    is BatteryTrigger -> Visual(Icons.Rounded.BatteryAlert, 6)
}

fun Action.visual(): Visual = when (this) {
    is ReplyAction -> Visual(Icons.AutoMirrored.Rounded.Reply, 1)
    is MarkReadAction -> Visual(Icons.Rounded.DoneAll, 2)
    is SendSmsAction -> Visual(Icons.AutoMirrored.Rounded.Send, 3)
    is NotifyAction -> Visual(Icons.Rounded.NotificationsActive, 6)
    is SpeakAction -> Visual(Icons.Rounded.RecordVoiceOver, 8)
    is WaitAction -> Visual(Icons.Rounded.HourglassTop, 9)
    is VibrateAction -> Visual(Icons.Rounded.Vibration, 7)
    is FlashlightAction -> Visual(Icons.Rounded.FlashlightOn, 4)
    is VolumeAction -> Visual(Icons.AutoMirrored.Rounded.VolumeUp, 5)
    is RingerAction -> Visual(Icons.Rounded.NotificationsOff, 0)
    is OpenAppAction -> Visual(Icons.Rounded.Apps, 0)
    is OpenUrlAction -> Visual(Icons.Rounded.Link, 1)
    is WebhookAction -> Visual(Icons.Rounded.Webhook, 8)
    is ClipboardAction -> Visual(Icons.Rounded.ContentCopy, 9)
}
