package io.github.sirionero.myglass.search

import androidx.annotation.StringRes
import io.github.sirionero.myglass.R

/**
 * The pages of Android's settings that any app may open. [title] is what Android calls them, [words] what else
 * somebody may type for them, in English and in Italian whatever the phone speaks. A phone shows only those it has.
 */
enum class PhonePage(@param:StringRes val title: Int, action: String, words: String) {
    Wifi(R.string.page_wifi, "WIFI_SETTINGS", "wifi, internet, network, wireless, rete, connessione, connection"),
    Bluetooth(R.string.page_bluetooth, "BLUETOOTH_SETTINGS", "connected devices, dispositivi connessi, pairing, abbinamento, accoppiamento, headphones, cuffie, auricolari, earbuds"),
    Network(R.string.page_network, "WIRELESS_SETTINGS", "connessioni, connections, private dns, dns privato, internet, rete"),
    Airplane(R.string.page_airplane, "AIRPLANE_MODE_SETTINGS", "flight mode, aereo, aeroplano, offline"),
    Sims(R.string.page_sims, "MANAGE_ALL_SIM_PROFILES_SETTINGS", "sim, esim, mobile data, dati mobili, cellular, rete cellulare, operator, operatore, roaming, apn, 5g, 4g, lte"),
    DataUsage(R.string.page_data_usage, "DATA_USAGE_SETTINGS", "consumo dati, data usage, giga, traffico"),
    DataSaver(R.string.page_data_saver, "DATA_SAVER_SETTINGS", "data saver, risparmio dati"),
    Hotspot(R.string.page_hotspot, "TETHER_SETTINGS", "hotspot, tethering, share internet, condividi internet, router wifi"),
    Vpn(R.string.page_vpn, "VPN_SETTINGS", "virtual private network, rete privata virtuale"),
    Nfc(R.string.page_nfc, "NFC_SETTINGS", "contactless"),
    Payments(R.string.page_payments, "NFC_PAYMENT_SETTINGS", "contactless, tap to pay, pagamenti, payments, wallet, portafoglio, carte, cards"),
    Cast(R.string.page_cast, "CAST_SETTINGS", "cast, trasmetti, tv, screen mirroring, proietta, wireless display"),
    Printing(R.string.page_printing, "ACTION_PRINT_SETTINGS", "printer, printing, stampante, stampa"),

    Display(R.string.page_display, "DISPLAY_SETTINGS", "display, screen, schermo, brightness, luminosità, refresh rate, frequenza di aggiornamento"),
    DarkTheme(R.string.page_dark_theme, "DARK_THEME_SETTINGS", "dark mode, dark theme, night mode, tema scuro, modalità scura, modalità notte, tema chiaro, light theme"),
    Brightness(R.string.page_brightness, "ADAPTIVE_BRIGHTNESS_SETTINGS", "brightness, luminosità automatica, auto brightness"),
    NightLight(R.string.page_night_light, "NIGHT_DISPLAY_SETTINGS", "night light, blue light, luce blu, luce notturna, filtro luce blu"),
    ScreenTimeout(R.string.page_screen_timeout, "SCREEN_TIMEOUT_SETTINGS", "screen timeout, sleep, standby, sospensione, spegnimento automatico"),
    Rotation(R.string.page_rotation, "AUTO_ROTATE_SETTINGS", "rotation, rotate, ruota, landscape, orizzontale"),
    TextSize(R.string.page_text_size, "TEXT_READING_SETTINGS", "font size, text size, caratteri, dimensione carattere, big text, testo grande, bold text, grassetto, zoom"),
    ScreenColours(R.string.page_screen_colours, "COLOR_MODE_SETTINGS", "colors, colours, colori, natural, boosted"),
    ScreenSaver(R.string.page_screen_saver, "DREAM_SETTINGS", "screensaver, screen saver, salvaschermo"),
    LockScreen(R.string.page_lock_screen, "LOCK_SCREEN_SETTINGS", "lock screen, blocco schermo, always on display"),

    Sound(R.string.page_sound, "SOUND_SETTINGS", "sound, audio, volume, ringtone, suoneria, vibration, vibrazione, silent, silenzioso"),
    DoNotDisturb(R.string.page_do_not_disturb, "ZEN_MODE_SETTINGS", "do not disturb, dnd, modes, modalità, silenzia, mute, quiet, concentrazione"),
    Notifications(R.string.page_notifications, "NOTIFICATION_SETTINGS", "notifications, notifiche"),
    AppNotifications(R.string.page_app_notifications, "ALL_APPS_NOTIFICATION_SETTINGS", "app notifications, notifiche app, badge"),
    NotificationHistory(R.string.page_notification_history, "NOTIFICATION_HISTORY", "notification history, old notifications, notifiche perse"),

    Apps(R.string.page_apps, "MANAGE_ALL_APPLICATIONS_SETTINGS", "applications, applicazioni, installed apps, app installate, manage apps, gestione app, uninstall, disinstalla"),
    DefaultApps(R.string.page_default_apps, "MANAGE_DEFAULT_APPS_SETTINGS", "default apps, default browser, browser predefinito, launcher, assistant, assistente"),
    SpecialAccess(R.string.page_special_access, "SPECIAL_ACCESS_SETTINGS", "special access, permissions, permessi, autorizzazioni"),
    UnknownApps(R.string.page_unknown_apps, "MANAGE_UNKNOWN_APP_SOURCES", "unknown sources, origini sconosciute, apk, sideload"),

    Battery(R.string.page_battery, "android.intent.action.POWER_USAGE_SUMMARY", "battery, power, energia, autonomia, ricarica, charge, consumo"),
    BatterySaver(R.string.page_battery_saver, "BATTERY_SAVER_SETTINGS", "battery saver, power saving, risparmio batteria"),
    Storage(R.string.page_storage, "INTERNAL_STORAGE_SETTINGS", "storage, memory, memoria, spazio, free up space, libera spazio"),

    Location(R.string.page_location, "LOCATION_SOURCE_SETTINGS", "location, gps, localizzazione, geolocalizzazione"),
    Security(R.string.page_security, "SECURITY_SETTINGS", "security, sicurezza, screen lock, blocco schermo, pin, password, exploit protection"),
    Privacy(R.string.page_privacy, "PRIVACY_SETTINGS", "permission manager, gestione autorizzazioni, permessi, camera access, accesso alla fotocamera, microphone, microfono"),
    Fingerprint(R.string.page_fingerprint, "FINGERPRINT_SETTINGS", "fingerprint, impronta, impronte, biometrics, biometria"),
    Accounts(R.string.page_accounts, "SYNC_SETTINGS", "accounts, account, sync, sincronizzazione, autofill, compilazione automatica, passkey"),
    AddAccount(R.string.page_add_account, "ADD_ACCOUNT_SETTINGS", "new account, nuovo account"),
    Users(R.string.page_users, "USER_SETTINGS", "users, profiles, profili, guest, ospite, multiple users, più utenti"),
    Emergency(R.string.page_emergency, "EMERGENCY_SETTINGS", "emergency, sos, medical information, informazioni mediche, contatti di emergenza"),

    Accessibility(R.string.page_accessibility, "ACCESSIBILITY_SETTINGS", "accessibility, talkback, screen reader, lettore schermo, magnification, ingrandimento, captions, sottotitoli"),
    Languages(R.string.page_languages, "LOCALE_SETTINGS", "language, languages, lingua, italiano, italian, inglese, english"),
    Keyboards(R.string.page_keyboards, "INPUT_METHOD_SETTINGS", "keyboard, tastiera, input, correzione automatica, autocorrect"),
    Dictionary(R.string.page_dictionary, "USER_DICTIONARY_SETTINGS", "dictionary, words, parole"),
    Speech(R.string.page_speech, "com.android.settings.TTS_SETTINGS", "text to speech, tts, voice, voce, lettura ad alta voce"),
    DateTime(R.string.page_date_time, "DATE_SETTINGS", "date, time, time zone, fuso orario, clock, orologio, 24 ore"),
    Navigation(R.string.page_navigation, "com.android.settings.NAVIGATION_MODE_SETTINGS", "gestures, gesti, three buttons, tre pulsanti, back button, tasto indietro"),

    Updates(R.string.page_updates, "SYSTEM_UPDATE_SETTINGS", "software update, aggiornamenti, aggiorna, new version, nuova versione"),
    Backup(R.string.page_backup, "com.android.settings.BACKUP_SETTINGS", "restore, ripristino, ripristina, copia di sicurezza"),
    About(R.string.page_about, "DEVICE_INFO_SETTINGS", "android version, versione android, model, modello, imei, build number, numero build, seriale"),
    Developer(R.string.page_developer, "APPLICATION_DEVELOPMENT_SETTINGS", "developer options, sviluppatore, usb debugging, debug usb, animation scale, animazioni"),
    ;

    val action: String = if ('.' in action) action else "android.settings.$action"
    val words: List<Name> = words.split(", ").map(::Name)
}
