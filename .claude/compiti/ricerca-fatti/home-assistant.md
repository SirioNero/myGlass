# Home Assistant per una Home che trova e comanda le cose di casa attraverso Plancia

Niente è stato provato su una casa o un telefono veri: tutto viene da sorgenti e documentazione letti il 24 dicembre 2026. Accanto a ogni fatto c'è da dove viene: **(sorgente)** letto nel codice, **(doc)** letto nella documentazione, **(stimato)** conto fatto qui con dati inventati, **(non verificato)**. Dove c'è scritto **(proposta)** non è un fatto ma un consiglio.

## Cosa ho letto

- **core**: `home-assistant/core` 2026.12.3 (`88cf139`). I comandi usati qui sono identici nel ramo dev (`d546656`).
- **frontend**: `home-assistant/frontend`, ramo dev (`2c249a2`).
- **app**: `home-assistant/android` (`f567a48`, 23 dicembre 2026). Manifest, link, scorciatoie, controlli e scelta dell'indirizzo sono identici nel tag pubblicato 2026.12.4.
- **doc** e **doc-app**: `developers.home-assistant` (`50b5189`) e `companion.home-assistant` (`5ef79e1`).
- **Android**: GrapheneOS `platform_frameworks_base`, ramo 17 (`15b24f0`).
- **Plancia** (`/home/user/home-assistant-on-gearslip`, `5e92c3a`) e **myCar** (`/home/user/sirionero/mycar`, `54fec93`): solo letti. OkHttp 4.12.0 e aiohttp 3.14.5 dai loro repository.
- Le copie scaricate sono in `/tmp/claude-0/s/152947695241/scratchpad/search-design/ha/`. Non ho scritto in nessun clone, né cambiato rami, né lanciato corse.

## In breve

1. L'app ufficiale non ha niente che un'altra app possa interrogare, e su Android non ha link che eseguono comandi. A una Home dà widget da ospitare, scorciatoie che aprono pagine e il link `homeassistant://navigate`. I controlli dispositivi di Android li può leggere solo System UI.
2. Trovare e comandare passa quindi da Plancia, che ha già indirizzi, token e un client WebSocket. myGlass resta senza rete e senza token.
3. Per l'elenco bastano quattro comandi WebSocket: per mille entità circa 60 KB sul filo (stimato). Per un comando basta una chiamata, che dice anche se lo stato è cambiato.
4. Con un tocco: luci, prese, interruttori, ventole, scene, script, tapparelle e tende, musica, aspirapolvere, pulsanti. Non con un tocco: serrature, allarme, garage, cancelli, porte, temperatura.
5. Tre trappole: una risposta "riuscita" non vuol dire che la luce si è accesa; il server non ha un tempo massimo; dopo un token rifiutato non si riprova.
6. Fuori casa Plancia prova prima l'indirizzo di casa e poi quello remoto, senza sapere dov'è: su `http://` il token può arrivare a un altro apparecchio.

## 1. Parlare con Home Assistant

### Collegarsi

- Indirizzo `ws://` o `wss://` più `/api/websocket`. Parla prima il server: `{"type":"auth_required","ha_version":"…"}`. Il client ha 10 secondi per rispondere `{"type":"auth","access_token":"<token>"}`. Poi arriva `auth_ok` (con `ha_version`), oppure `auth_invalid` (con `message`) e la connessione si chiude. (sorgente: core `websocket_api/auth.py` 25-46 e 97-132, `http.py` 48; doc: `docs/api/websocket.md`)
- Un token a lunga durata va nello stesso campo di un token normale. Si crea dal profilo utente, o col comando `auth/long_lived_access_token` (`client_name`, `lifespan` in giorni). (sorgente: core `components/auth/__init__.py`) Che quello fatto dal profilo duri dieci anni: (non verificato nel sorgente).
- Un token sbagliato lascia un avviso nel log e una notifica "Login attempt failed" in Home Assistant. L'indirizzo viene bloccato solo se in casa è stato impostato `login_attempts_threshold`. Un utente "solo locale" da fuori casa riceve `auth_invalid`. (sorgente: core `http/ban.py`, `http/__init__.py`, `websocket_api/auth.py`) Per questo dopo `auth_invalid` non si riprova da soli.
- Dopo `auth_ok` ogni comando ha un `id` intero che cresce sempre, se no l'errore è `id_reuse`. La risposta è `{"id","type":"result","success":true,"result":…}` oppure `"success":false,"error":{"code","message"}`. Gli aggiornamenti arrivano come `{"id","type":"event","event":…}`. A `ping` risponde `pong`. (sorgente: core `connection.py` 303, `messages.py`, `commands.py` 825)
- Il server manda un ping ogni 55 secondi e chiude chi lascia 4096 messaggi non letti. (sorgente: core `http.py` 105, `const.py`)
- Nessuno dei comandi qui sotto chiede un amministratore. Un utente normale vede e comanda le entità che gli sono permesse, e per le altre riceve `unauthorized`. (sorgente: core `commands.py`, `config/entity_registry.py`, `connection.py` 375-377)

### Leggere stati e stanze

- `get_states` dà un array di stati interi: `entity_id`, `state`, `attributes`, `last_changed`, `last_reported`, `last_updated`, `context`. (sorgente: core `commands.py` 464, `core.py` `State._as_dict`)
- `subscribe_entities` fa lo stesso lavoro con meno peso, e poi tiene aggiornati. Il primo evento è `{"a":{"light.cucina":{"s":"on","a":{…},"c":"…","lc":1798105260.1}}}`; i successivi portano solo le differenze (`"c"` con `"+"` e `"-"`, `"r"` per chi sparisce). Si può limitare con `"entity_ids":[…]` o con `"include":{"domains":["light","switch"]}`. Tra la prima foto e gli aggiornamenti non si perde niente. (sorgente: core `commands.py` 532-548, `messages.py`, `helpers/entityfilter.py` 120-141) L'app ufficiale lo usa dai server 2022.4, e col filtro per domini dai 2024.9. (sorgente: app `WebSocketRepositoryImpl.kt` 90-93)
- `config/entity_registry/list` dà per ogni entità `entity_id`, `area_id`, `device_id`, `disabled_by`, `hidden_by`, `entity_category`, `name`, `original_name`, `icon`, `platform`. `disabled_by` vale `user`, `integration`, `device`, `config_entry` o `hass`; `hidden_by` vale `user` o `integration`; sono vuoti se l'entità non lo è. (sorgente: core `config/entity_registry.py` 47, `helpers/entity_registry.py` `as_partial_dict`)
- `config/entity_registry/list_for_display` dà la stessa cosa in piccolo: `{"entity_categories":{…},"entities":[{"ei":id,"pl":integrazione,"ai":area,"di":dispositivo,"en":nome,"ic":icona,"hb":true,"ec":0,"dp":1}]}`. Le disabilitate non ci sono; `hb` vuol dire nascosta; `ec` è la categoria. (sorgente: core `config/entity_registry.py` 74-119, `helpers/entity_registry.py` 223-367) La doc nomina un campo `hn` che nel sorgente non c'è: vale il sorgente. L'app ufficiale lo usa dai server 2024.10, e i suoi filtri solo dai 2026.12. (sorgente: app `WebSocketRepositoryImpl.kt` 81-87)
- `config/area_registry/list` dà `area_id`, `name`, `floor_id`, `icon`, `aliases`. `config/device_registry/list` dà `id`, `area_id`, `name`, `name_by_user`, `disabled_by`, `parent_device_id`, `via_device_id`. (sorgente: core `config/area_registry.py`, `config/device_registry.py`, `helpers/area_registry.py`, `helpers/device_registry.py`)
- La stanza di un'entità è la sua `area_id`; se manca, quella del suo dispositivo. L'app ufficiale sale anche al dispositivo padre. (sorgente: frontend `src/common/entity/context/get_entity_context.ts`; app `EntitiesForDisplayManager.kt`)
- Chi non mostrare: le disabilitate (non hanno nemmeno uno stato), le nascoste, e quelle con `entity_category` (`config` e `diagnostic`: il tasto "riavvia" di una presa, la potenza del segnale). È la regola che Home Assistant stesso applica quando un servizio punta a una stanza. (sorgente: core `helpers/target.py` 212, 330, 355-357)
- Quando i registri cambiano lo dice `subscribe_events` con `event_type` `entity_registry_updated`, `device_registry_updated`, `area_registry_updated`. Senza `event_type` arrivano tutti gli eventi, ma solo a un amministratore. (sorgente: core `commands.py` 200-232, `auth/permissions/events.py`)

### Comandare

- `{"id":7,"type":"call_service","domain":"light","service":"turn_on","target":{"entity_id":"light.cucina"},"service_data":{},"return_response":false}`. In `target` valgono `entity_id`, `device_id`, `area_id`, `floor_id`, `label_id`. (sorgente: core `commands.py` 345-352, `helpers/config_validation.py`)
- La risposta è `"result":{"context":{"id","parent_id","user_id"}}`. `response` c'è solo con `return_response: true` (la doc dice che c'è sempre: vale il sorgente), e chiederlo a un servizio che non risponde dà `service_validation_error`. (sorgente: core `commands.py` 366-374, `core.py` `async_call`)
- La risposta arriva quando il servizio ha finito, e il server non ha un tempo massimo: il limite lo mette chi chiama. (sorgente: core `commands.py` 366, `core.py` `async_call`)
- Errori: `not_found` (servizio che non esiste), `invalid_format`, `service_validation_error`, `home_assistant_error`, `unauthorized`, `unknown_error`. (sorgente: core `commands.py` 375 e seguenti, `const.py`)
- "Riuscito" non vuol dire "fatto": un'entità `unavailable` o che non esiste viene tolta dai bersagli con una riga nel log di Home Assistant, e la chiamata riesce lo stesso. (sorgente: core `helpers/target.py` 162) Un'entità chiamata per nome che non ha la funzione richiesta dà invece errore. (sorgente: core `helpers/service.py` 785, 799)
- C'è anche la strada REST, più semplice per un tocco solo: `POST /api/services/light/turn_on` con `Authorization: Bearer <token>` e corpo `{"entity_id":"light.cucina"}`. Risponde con gli stati cambiati per quella chiamata (stesso `context`), e il comando va in fondo anche se la connessione cade. Una lista vuota vuol dire accettato ma niente è cambiato. (sorgente: core `components/api/__init__.py` 387-460; la doc `docs/api/rest.md` dice "anche per altre cause": vale il sorgente)

### Plance

- `lovelace/dashboards/list` dà per ogni plancia aggiunta `id`, `url_path`, `title`, `icon`, `show_in_sidebar`, `require_admin`, `mode`. (sorgente: core `lovelace/__init__.py`, `dashboard.py`) Se ci sia dentro anche quella predefinita: (non verificato).
- `get_panels` dà un oggetto con una voce per pannello (`title`, `icon`, `url_path`, `component_name`, `require_admin`). La doc mostra un array: vale il sorgente. Quelli solo per amministratori non arrivano agli altri. (sorgente: core `frontend/__init__.py` 755-775) Plancia lo usa già, con l'evento `panels_updated`. (sorgente: Plancia `data/HaRepository.kt`)
- In una ricerca una plancia è una riga che apre Plancia, non un comando.

### Altro che serve

- `get_config` dà `version`, `state` (`RUNNING`, `STARTING`…), `unit_system`, `language`, `internal_url`, `external_url`. `network/url` dà `{internal, external, cloud}`. (sorgente: core `core_config.py` 685-717, `network/websocket.py` 66-98)
- `frontend/get_translations` con `language` e `category: "entity_component"` dà le parole degli stati nella lingua chiesta, con chiavi come `component.cover.entity_component.shutter.state.open`. (sorgente: core `frontend/__init__.py` 808-831) I testi italiani non sono nei repository: (non verificato). "Non disponibile" e "sconosciuto" sono parole del frontend e non arrivano da lì. (sorgente: frontend `src/translations/en.json`, `state.default`)

### Quanto pesa, con mille entità

- Uno stato intero ha 272 byte fissi, oltre a id, stato e attributi. (sorgente: la forma di `State._as_dict`, contata)
- Con mille stati inventati ma nella forma vera (550 sensori, 150 sensori binari, 60 prese, 40 luci, 15 altoparlanti e il resto):

| Cosa | Byte | Compressi |
|---|---|---|
| `get_states` | 440.000 | 60.000 |
| `subscribe_entities`, primo evento | 242.000 | 38.000 |
| `subscribe_entities` per i soli domini che un tocco comanda (205 entità su mille) | 62.000 | 10.000 |
| `list_for_display` | 136.000 | 32.000 |
| solo id, nome, stanza e stato | 73.000 | 12.000 |

  (stimato: `/tmp/claude-0/s/152947695241/scratchpad/search-design/ha-tools/size.py`; una casa vera con molti altoparlanti, o luci con lunghi elenchi di effetti, pesa di più)
- La compressione c'è senza fare niente: OkHttp 4.12.0 la chiede sempre, aiohttp 3.14.5 l'accetta, Home Assistant non la spegne. (sorgente: OkHttp `RealWebSocket.kt` 162, aiohttp `web_ws.py` 118, core `http.py` 105)
- Per Home Assistant il messaggio più grande di solito è il registro delle entità, atteso sotto 1 MiB. (sorgente: commento in core `http.py`)
- Quanto tempo ci vuole su una casa vera: (non verificato).

## 2. Cosa comandare con un tocco

| Cosa | Un tocco | Servizio | Serve (`supported_features`) | Stato |
|---|---|---|---|---|
| `light` | sì | `light.turn_on`, `light.turn_off` | niente | `on`, `off`; `brightness` 0-255 |
| `switch`, `input_boolean` | sì | `turn_on`, `turn_off` | niente | `on`, `off` |
| `fan` | sì | `fan.turn_on`, `fan.turn_off` | `TURN_ON` (32), `TURN_OFF` (16) | `on`, `off`; `percentage` |
| `scene` | sì, senza ritorno | `scene.turn_on` | niente | la data dell'ultima volta: non è uno stato da dire |
| `script` | sì | `script.turn_on`, che torna appena lo script parte | niente | `on` finché gira |
| `cover` che fa ombra (`awning`, `blind`, `curtain`, `shade`, `shutter`) | sì | `cover.open_cover`, `cover.close_cover`, `cover.stop_cover` | `OPEN` (1), `CLOSE` (2), `STOP` (8) | `open`, `closed`, `opening`, `closing`; `current_position` 0-100 |
| `media_player` | sì | `media_player.media_play`, `media_pause`; da spento `turn_on` | `PLAY` (16384), `PAUSE` (1), `TURN_ON` (128) | `playing`, `paused`, `idle`, `on`, `off`, `buffering`; `media_title` |
| `vacuum` | sì | `vacuum.start`, `vacuum.return_to_base` | `START` (8192), `RETURN_HOME` (16) | `cleaning`, `docked`, `idle`, `paused`, `returning`, `error` |
| `button`, `input_button` | sì | `press` | niente | la data dell'ultima pressione |
| `climate` | solo acceso e spento | `climate.turn_on`, `climate.turn_off` | `TURN_ON` (256), `TURN_OFF` (128) | lo stato è il modo (`heat`, `off`…); i gradi sono in `current_temperature` e `temperature` |
| `automation` | meglio di no | `automation.trigger` la esegue adesso saltando le condizioni; `turn_on` e `turn_off` la abilitano e disabilitano | niente | `on` vuol dire abilitata |

(sorgente: core `<dominio>/services.py` e `<dominio>/const.py` di ogni riga; `script/services.py` 32-39 e `script/entity.py` 296-298, 346-387; `automation/services.py` 70-78 e `automation/entity.py` 324-326; `scene/entity.py` 22-26; `climate/services.py` 189-204; `media_player/services.py` 97-142; `vacuum/services.py` 95-110)

- `toggle` esiste quasi dappertutto. Per un `cover` ferma se si sta muovendo e sa fermarsi, se no inverte l'ultimo movimento. (sorgente: core `cover/entity.py` 438-453)
- Cosa fanno le interfacce ufficiali. Il frontend usa `toggle` se il dominio ce l'ha, con coppie speciali: `open_cover`/`close_cover`, `unlock`/`lock`, `turn_on`/`turn_off` per `climate` e `media_player`, `turn_on` per `scene`, `press` per i pulsanti. (sorgente: frontend `src/common/entity/get_toggle_action.ts`, `src/panels/lovelace/common/entity/toggle-entity.ts`) L'app usa `turn_on` o `turn_off` secondo lo stato per `fan`, `input_boolean`, `script`, `switch`, e `toggle` per il resto. (sorgente: app `common/…/integration/Entity.kt` 1445-1507)
- (proposta) Comandare col verbo scritto sulla riga (`turn_on` o `turn_off`) e non con `toggle`: lo stato mostrato può essere vecchio, e "Accendi" su una luce già accesa non fa danni, mentre `toggle` la spegnerebbe.
- `script.<nome>` chiamato come servizio aspetta la fine dello script; `script.turn_on` no. (sorgente: core `script/entity.py` 346-387)
- I sensori si trovano ma non si comandano: la riga dice la misura.

### Non con un tocco, e perché

- **`lock`.** `unlock` e `open` aprono la casa. Può servire un codice (`code_format` tra gli attributi; un codice sbagliato dà `service_validation_error`). L'interfaccia di Home Assistant per `open` vuole un secondo tocco ("Really open?") e chiede il codice quando c'è `code_format` senza un codice predefinito. Stati: `locked`, `unlocked`, `locking`, `unlocking`, `open`, `opening`, `jammed`. (sorgente: core `lock/entity.py`, `lock/services.py`, `lock/const.py`; frontend `src/data/lock.ts` 82-113, `src/dialogs/more-info/controls/more-info-lock.ts` 58-70)
- **`alarm_control_panel`.** Non è un interruttore: sei modi di inserirlo e un disinserimento. Per inserirlo il codice è richiesto se chi l'ha integrato non dice il contrario (`code_arm_required` vale true), per disinserirlo quasi sempre. (sorgente: core `alarm_control_panel/entity.py`, `const.py`; frontend `src/data/alarm_control_panel.ts` 122-143) L'app ufficiale non lo mette nei controlli dispositivi e in auto lo tratta come non azionabile. (sorgente: app `controls/HaControlsProviderService.kt` 56-78, `util/vehicle/DomainChecks.kt`)
- **`cover` con `device_class` `garage`, `gate` o `door`.** L'integrazione di Home Assistant per Google Assistant le chiama "che richiedono 2FA" e vuole un PIN per aprirle, non per chiuderle; lo stesso per sbloccare una serratura e disinserire l'allarme. (sorgente: core `google_assistant/trait.py` 2530-2534, 2664-2676, 1836-1844, 1950-1976) Il motivo: aprono la casa, o muovono qualcosa di pesante senza che nessuno guardi. `device_class` è un attributo dello stato, e vale anche quello corretto a mano dall'utente. (sorgente: core `helpers/entity.py`) Le classi di `cover`: `awning`, `blind`, `curtain`, `damper`, `door`, `garage`, `gate`, `shade`, `shutter`, `window`. (sorgente: core `cover/const.py` 87-100) Un `cover` senza classe non si sa cos'è: trattarlo come un cancello è la scelta prudente. (proposta)
- **La temperatura.** `climate.set_temperature` vuole un numero: serve qualcosa da regolare, non un tocco.
- **Zona grigia, `switch`.** Può essere la caldaia o il relè del garage, e dal solo stato non si capisce: lo dice il nome che gli ha dato l'utente. (non verificato nel sorgente quali classi abbia `switch`)

### Lo stato in parole

- `unavailable` vuol dire che l'apparecchio non risponde a Home Assistant; `unknown` che non ha ancora un valore. Un'entità `unavailable` tiene nome, icona, `device_class` e `supported_features`, e perde gli altri attributi. (sorgente: core `const.py`, `helpers/entity.py` 1106-1222) Comandarla non dà errore e non fa niente: la riga non deve avere un tocco.
- Il frontend sceglie le parole in quest'ordine: `unknown` e `unavailable` hanno parole fisse; una misura è numero secondo la lingua, cifre decimali del registro (`dp`), uno spazio che non va a capo e l'unità (niente spazio prima di `°`); poi date e ore; poi la traduzione dell'integrazione, quella per `device_class`, quella del dominio, e in mancanza lo stato com'è. (sorgente: frontend `src/common/entity/compute_state_display.ts` 96-297, `src/common/translations/blank_before_unit.ts`) In italiano una misura esce "21,5 °C". (i testi italiani: non verificato)
- Termostato: la frase utile si fa con `current_temperature`, `temperature` (quella voluta) e `hvac_action` (`heating`, `cooling`, `idle`, `off`…). L'unità è l'attributo `temperature_unit` nella 2026.12, altrimenti `get_config.unit_system`. (sorgente: core `climate/const.py`, `climate/entity.py` 149-161)
- `assumed_state: true` vuol dire che Home Assistant non conosce lo stato vero (telecomandi): l'interfaccia ufficiale lascia allora tutti e due i comandi. (sorgente: core `const.py`; frontend `src/data/lock.ts` 58-80)
- Uno stato è lungo al massimo 255 caratteri. (sorgente: core `core.py`)

### Nome e icona

- Nome: l'attributo `friendly_name` (nome del dispositivo più nome dell'entità, o quello scelto dall'utente); se manca, l'id con gli spazi al posto di `_`. (sorgente: core `core.py` `State.name`, `helpers/entity_registry.py` 634-660) Nel registro `en` è solo la parte dell'entità. Nel sorgente `friendly_name` è già chiamato "legacy": conviene tenere separati nome, dispositivo e stanza, e cercare in tutti e tre.
- Icona: prima quella scelta dall'utente nel registro (`icon`, `ic`); poi l'attributo `icon`, che molte integrazioni non danno più, e le icone dell'integrazione (`frontend/get_icons`); poi quella del dominio e di `device_class`. (sorgente: frontend `src/data/icons.ts` 481-503; core `helpers/entity.py`, `frontend/__init__.py` 723-747; l'ordine tra attributo e integrazione: non verificato)
- Sono nomi `mdi:…` di Material Design Icons, un insieme che myGlass non ha e che avrebbe una licenza sua: alla Home conviene ricevere il tipo (dominio e `device_class`) e disegnare le sue poche icone. (proposta)
- `entity_picture` è un indirizzo sul server: senza rete myGlass non può mostrarla. (sorgente: core `const.py`)

## 3. L'app ufficiale: cosa offre a una Home

- Due versioni: `io.homeassistant.companion.android` e, senza Play Services, `io.homeassistant.companion.android.minimal` (F-Droid e GitHub). (doc-app `core/android-flavors.md`)
- **Niente da interrogare.** L'unico `<provider>` è un `FileProvider` non esportato. I servizi esportati sono protetti da permessi di sistema (`BIND_CONTROLS`, `BIND_QUICK_SETTINGS_TILE`) o accettano solo chi Android considera fidato (la sessione multimediale). Il resto di esportato sono schermate e ricevitori che non danno dati. Nessun'altra app può chiederle l'elenco delle entità o farle eseguire un comando senza schermo. (sorgente: app `app/src/main/AndroidManifest.xml` 334-343, 639-647; `mediacontrols/HaMediaSession.kt` 108-120)
- **Link.** Esistono `homeassistant://navigate/<percorso>` (apre quella pagina; `?server=<nome>` o `?server_id=`), `homeassistant://navigate?more-info-entity-id=<entity_id>` (apre la scheda di quella entità), `homeassistant://invite`, `https://my.home-assistant.io/redirect/…`, `https://www.home-assistant.io/tag/<id>`. Su Android non esistono `homeassistant://call_service/…`, `fire_event`, `send_location`: sono solo di iOS e macOS, e ogni altro indirizzo finisce in "Unknown or invalid deep link". `more_info` come indirizzo non esiste: è il parametro qui sopra. (sorgente: app `AndroidManifest.xml` 394-457, `launch/link/LinkHandler.kt`; doc-app `integrations/url-handler.md`)
- **Scorciatoie.** Le crea l'utente in Impostazioni, App companion, Gestisci scorciatoie: fino a 5 dinamiche (`shortcut_1`…`shortcut_5`) e quante ne vuole fissate sulla Home; nessuna è già pronta. Ognuna apre un link `homeassistant://navigate`, cioè una plancia o la scheda di un'entità: non comandano niente. (sorgente: app `settings/shortcuts/ManageShortcutsSettingsFragment.kt`, `ManageShortcutsViewModel.kt`, `HaShortcutManager.kt` 79-102; doc-app `integrations/android-shortcuts.md`) Una Home predefinita le legge e le lancia senza permessi nuovi. (sorgente: Android `LauncherApps.java` 1467-1487, 1925-1942) Se la ricerca di myGlass le trovi già tra le "azioni dentro le app": (non verificato).
- **Widget.** Pulsante azione (esegue un servizio scelto dall'utente, con l'opzione di chiedere lo sblocco del telefono), Stato entità (un tocco può fare toggle), Media player, Template, To-do, Camera; ognuno si prepara nella sua schermata. (sorgente: app `AndroidManifest.xml` 194-268; doc-app `integrations/android-widgets.md`) myGlass li ospita già. Sono il solo modo di comandare con un tocco attraverso l'app ufficiale, ma quello che mostrano non si può cercare.
- **Controlli dispositivi di Android.** L'app li offre per: automation, button, camera, climate, cover, fan, humidifier, input_boolean, input_button, input_number, light, lock, media_player, number, remote, scene, script, siren, switch, vacuum. Ma il servizio chiede `android.permission.BIND_CONTROLS`, che è `signature` e riservato a System UI: una Home non li può né leggere né usare. (sorgente: app `controls/HaControlsProviderService.kt` 56-78; Android `core/res/AndroidManifest.xml` 6142-6147, `packages/SystemUI/AndroidManifest.xml` 221)

## 4. Fuori casa

- **L'app ufficiale** usa l'indirizzo interno solo se sa di essere a casa: cavo di rete, VPN, o il nome del Wi-Fi tra quelli segnati come di casa. Altrimenti quello del cloud o quello esterno, provati in ordine. Per leggere il nome del Wi-Fi le servono il permesso di posizione precisa e la localizzazione accesa. Su `http://` fuori casa non manda credenziali se l'utente non l'ha permesso. (sorgente: app `common/…/servers/ServerConnectionStateProviderImpl.kt`)
- **Plancia oggi** prova l'indirizzo di casa e poi quello remoto, sempre in quest'ordine, senza guardare la rete: 8 secondi per collegarsi, 10 per il token, 20 per un comando; se fallisce riprova dopo 2 secondi per ogni fallimento, fino a 30. Resta collegata solo mentre c'è una sessione in auto. (sorgente: Plancia `data/HaRepository.kt`, `data/HaClient.kt`, `data/Settings.kt`)
- **Il rischio.** Su una rete estranea un indirizzo di casa come `http://192.168.1.10:8123` può appartenere a un altro apparecchio: a chi risponde `auth_required` Plancia manda il token, che su `ws://` viaggia in chiaro. Il README di Plancia avverte già per l'indirizzo remoto in `http://`. (sorgente: Plancia `data/HaClient.kt`, `README.md`; la conseguenza è dedotta) Senza permessi nuovi si possono tenere tempi corti, o usare un solo indirizzo che vale dappertutto, come quello di Tailscale che myCar e Plancia conoscono già. (proposta)
- **Android 17 e la rete locale.** Esiste il permesso `ACCESS_LOCAL_NETWORK` (lo concede l'utente; non riguarda cellulare e VPN), e l'app ufficiale, che punta ad Android 17, lo dichiara. Plancia punta ad Android 14. (sorgente: Android `core/res/AndroidManifest.xml` 2691-2702; app `AndroidManifest.xml` 9; Plancia `app/build.gradle.kts` 21) Se Android 17 lo imponga anche a un'app così: (non verificato; nel ramo 17 del modulo di rete di GrapheneOS il cambio `RESTRICT_LOCAL_NETWORK` è ancora spento).
- **Cosa dire a chi chiede una luce.** Plancia distingue già i motivi (`HaException.Reason`: indirizzo sbagliato, nessuna risposta, token rifiutato, rete, connessione chiusa). (sorgente: Plancia `data/HaClient.kt`) Le frasi sono una proposta:

| Cosa succede | Come si riconosce | Cosa dire |
|---|---|---|
| Plancia manca o non è collegata a una casa | la porta non c'è, o dice di non essere pronta | nessuna riga di casa; nella pagina Ricerca, come accenderla |
| Il telefono non ha rete | Android lo dice subito | "Nessuna rete", e le cose di casa com'erano, senza tocco |
| Nessun indirizzo risponde in tempo | tempo scaduto o connessione rifiutata | "Casa non risponde", con "Riprova" e "Apri Plancia" |
| Token rifiutato | `auth_invalid`, o 401 | "Plancia deve ricollegarsi a Home Assistant"; non si riprova |
| La casa risponde, l'apparecchio no | stato `unavailable` | "Non disponibile", senza tocco |
| Comando accettato, lo stato non cambia | nessun cambio in qualche secondo | "Inviato, nessuna conferma" |
| Home Assistant si sta avviando | `get_config.state` diverso da `RUNNING` | "Casa si sta avviando" |

- Due regole: mai "fatto" senza aver visto lo stato cambiare, e mai uno stato vecchio mostrato come di adesso. (proposta)

## 5. Plancia com'è oggi, per la porta

- Pacchetto `it.plancia.ha`, da Android 8, firmata con una chiave sua (`plancia.keystore`), diversa da quella di myCar e myGlass: un permesso `signature` tra Plancia e myGlass non funzionerebbe. (sorgente: Plancia `app/build.gradle.kts` 11-44)
- Ha già una porta per myCar: `AccountProvider` (`content://it.plancia.ha.account`, metodo `account`) dà indirizzi e token a chi ha il pacchetto di myCar e un certificato della lista `hosts_allowlist`, controllati con `callingPackage` e `hasSigningCertificate`. (sorgente: Plancia `data/AccountProvider.kt` 29-66, `res/values/arrays.xml`) Il pacchetto di chi chiama un provider lo verifica Android. (sorgente: Android `ContentProvider.java` 1203-1222)
- Ha già fatto rete per conto di un'altra app: `MyCarBridge` apre connessioni per myCar, solo verso i suoi indirizzi di Home Assistant. (sorgente: Plancia `data/MyCarBridge.kt`) Se una chiamata da una Home in primo piano basti a Plancia per usare la rete su GrapheneOS: (non verificato su un telefono).
- Il certificato di myGlass è quello di myCar: `e477a4794b984927360e9ae4a31e87cb08a26c54e0e27e4334116d1c7cdccc31`. Lo scrive la corsa della Release v0.3.0 di myGlass (numero 51546405880, job `precheck` e `sign`) ed è quello che Plancia ha in lista per myCar. (verificato nel log della corsa e in `arrays.xml`) La build `.dev` di myGlass ha una chiave di debug pubblica e la Preview una usa e getta: una Plancia pubblicata non deve accettarle, e nella Preview la porta resta chiusa.
- Limiti di Android per quello che passa: una risposta `Bundle` sta in un buffer condiviso di circa 1 MB, e il consiglio è restare sotto 64 KB; un `Cursor` passa a pagine in una finestra da 2 MB. (sorgente: Android `IBinder.java` 193-199, `ProcessState.cpp` 48, `core/res/res/values/config.xml` 2692-2694)
- Per vedere il provider myGlass deve nominarlo in `<queries>`, come fa myCar: non è un permesso. Oggi myGlass ha in `<queries>` solo degli `<intent>`. (sorgente: myCar `app/src/main/AndroidManifest.xml` 108-120; `/home/user/myGlass/app/src/main/AndroidManifest.xml` 17-39)

## La porta in dieci righe

1. **Dove.** Un secondo `ContentProvider` esportato in Plancia (per esempio `it.plancia.ha.home`), separato da `AccountProvider`, che dà il token a myCar e resta com'è. In myGlass solo una riga `<queries>` nel manifest: nessun permesso, nessuna libreria, mai `INTERNET`.
2. **Chi entra.** Come per myCar: `callingPackage` più `hasSigningCertificate`, con un elenco suo (non `hosts_allowlist`, che è anche l'elenco degli host dell'auto): `io.github.sirionero.myglass` con `e477a479…cdccc31`, mai `.dev`. Agli altri `null`. E spenta finché l'utente non la accende in Plancia.
3. **Cosa non passa mai.** Indirizzi, token e attributi grezzi non escono. Quello che si scrive nella ricerca non entra: la porta dà l'elenco, e a cercare è myGlass, in memoria.
4. **Leggere: `query()`.** Un `Cursor` (mille nomi passano i 64 KB consigliati per un `Bundle`) con una riga per cosa: id, nome, dispositivo, stanza, tipo (dominio e `device_class`), stato come codice più numero e unità se è una misura, il verbo che un tocco farebbe (o "apri"), l'ora della lettura. Viene dalla copia che Plancia tiene su disco: risponde subito, anche senza rete, e dice quanto è vecchia.
5. **Aggiornare: `call("refresh")`.** Plancia si collega con tempi corti, chiede `subscribe_entities` per i soli domini che servono, `list_for_display`, aree e dispositivi, riscrive la copia e chiude dopo un minuto senza richieste. Fuori dall'elenco le nascoste, le disabilitate, quelle di configurazione e di diagnostica.
6. **Comandare: `call("do")` con id e verbo.** Solo uno dei verbi della riga (accendi, spegni, apri, chiudi, ferma, avvia, riproduci, pausa, premi). Dominio, servizio e dati li mette Plancia da una tabella fissa, dopo aver controllato che quel verbo valga per quella cosa adesso. Nessun `call_service` libero.
7. **Quello che non si comanda.** Serrature, allarme, `cover` di tipo `garage`, `gate`, `door` o senza tipo, temperatura: la riga c'è, con lo stato, e il tocco apre Plancia su quella cosa, dove c'è posto per una conferma o un codice.
8. **La risposta di `do`.** Una parola tra poche, e le frasi le ha myGlass nelle sue due lingue: `done` (lo stato nuovo è arrivato), `sent` (accettato, nessuna conferma), `unavailable`, `no_network`, `no_answer`, `refused` (token), `not_set_up`, `not_allowed`.
9. **Tempi.** La porta risponde sempre entro un tempo suo (per esempio 6 secondi), perché Home Assistant non ne ha uno; dopo un token rifiutato non riprova; un comando alla volta.
10. **Versione.** `call("hello")` dice la versione della porta e se Plancia è collegata a una casa: così myGlass e Plancia si aggiornano una per volta, e una Plancia vecchia o assente vuol dire soltanto nessuna riga di casa.

## Da verificare prima di scrivere codice

- Su una casa vera: peso e tempo dell'elenco, e se la plancia predefinita compare in `lovelace/dashboards/list`.
- Sul telefono: se Plancia, svegliata da una chiamata della Home, può usare la rete; e se Android 17 chiede `ACCESS_LOCAL_NETWORK` a un'app che punta ad Android 14.
- Il certificato con cui è firmata Plancia non è nei repository: serve se myGlass vuole controllare a sua volta chi le risponde.
- I testi italiani degli stati che dà il server.