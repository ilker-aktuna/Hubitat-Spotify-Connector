/**
 *  Spotify Connector (App)
 *  OAuth, durum sorgulama ve Spotify Web API çağrıları burada; arayüz child device'ta.
 */
import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import groovy.transform.Field

@Field static final String AUTH_URL  = "https://accounts.spotify.com/authorize"
@Field static final String TOKEN_URL = "https://accounts.spotify.com/api/token"
@Field static final String API       = "https://api.spotify.com"
@Field static final String REDIRECT  = "https://cloud.hubitat.com/oauth/stateredirect"
@Field static final String SCOPES    = "user-read-playback-state user-modify-playback-state user-read-currently-playing"

definition(
    name: "Spotify Connector", namespace: "ice", author: "Ice",
    description: "Spotify hesabını sanal bir cihaza bağlar",
    category: "Convenience", iconUrl: "", iconX2Url: "",
    singleInstance: true, oauth: true
)

preferences { page(name: "mainPage") }

mappings {
    path("/oauth/callback") { action: [GET: "oauthCallback"] }
}

def mainPage() {
    if (!state.accessToken) createAccessToken()   // Hubitat tarafının token'ı
    dynamicPage(name: "mainPage", title: "Spotify Connector", install: true, uninstall: true) {
        section("Spotify Developer App") {
            paragraph "Redirect URI olarak şunu ekleyin: <b>${REDIRECT}</b>"
            input "clientId", "text", title: "Client ID", required: true, submitOnChange: true
            input "clientSecret", "password", title: "Client Secret", required: true, submitOnChange: true
        }
        if (clientId && clientSecret) {
            section("Hesap") {
                paragraph atomicState.refreshToken ? "✅ Spotify bağlı" : "❌ Henüz bağlı değil"
                href url: authorizeUrl(), style: "external", title: "Spotify'a bağlan / yeniden bağlan"
            }
        }
        section("Ayarlar") {
            input "pollSeconds", "number", title: "Sorgulama aralığı (sn)", defaultValue: 10, range: "5..59"
            input "defaultDevice", "text", title: "Aktif cihaz yokken kullanılacak cihaz adı (opsiyonel)", required: false
        }
    }
}

def installed() { initialize() }
def updated()   { unschedule(); initialize() }

def initialize() {
    String dni = "spotify-connector-${app.id}"
    if (!getChildDevice(dni)) {
        addChildDevice("ice", "Spotify Connector Device", dni, [name: "Spotify Connector Device", label: "Spotify"])
    }
    if (atomicState.refreshToken) {
        runIn(2, "poll")
        runIn(3, "loadDevices")
        runEvery5Minutes("loadDevices")
    }
}

private child() { getChildDevice("spotify-connector-${app.id}") }

// ---------- OAuth ----------

private String authorizeUrl() {
    String st = "${getHubUID()}/apps/${app.id}/oauth/callback?access_token=${state.accessToken}"
    Map q = [client_id: clientId, response_type: "code", redirect_uri: REDIRECT,
             scope: SCOPES, state: st, show_dialog: "true"]
    return AUTH_URL + "?" + q.collect { k, v -> "${k}=${URLEncoder.encode(v.toString(), 'UTF-8')}" }.join("&")
}

def oauthCallback() {
    boolean ok = params.code && tokenRequest([grant_type: "authorization_code", code: params.code, redirect_uri: REDIRECT])
    if (ok) {
        runIn(2, "poll")
        runIn(3, "loadDevices")
        runEvery5Minutes("loadDevices")
    }
    String msg = ok ? "Spotify bağlandı. Bu sekmeyi kapatıp uygulamada Done'a basın." : "Bağlantı başarısız, Hubitat loglarına bakın."
    render contentType: "text/html", data: "<html><meta charset='utf-8'><body><h3>${msg}</h3></body></html>"
}

private boolean tokenRequest(Map body) {
    boolean ok = false
    String basic = "${clientId}:${clientSecret}".getBytes("UTF-8").encodeBase64().toString()
    try {
        httpPost([uri: TOKEN_URL, headers: [Authorization: "Basic ${basic}"],
                  requestContentType: "application/x-www-form-urlencoded", body: body, timeout: 15]) { resp ->
            atomicState.spToken = resp.data.access_token
            atomicState.expiresAt = now() + (resp.data.expires_in.toInteger() - 60) * 1000L
            if (resp.data.refresh_token) atomicState.refreshToken = resp.data.refresh_token
            ok = true
        }
    } catch (e) {
        log.error "Spotify token hatası: ${e.message}"
    }
    return ok
}

private String validToken() {
    if (!atomicState.refreshToken) return null
    if (now() >= (atomicState.expiresAt ?: 0)) {
        if (!tokenRequest([grant_type: "refresh_token", refresh_token: atomicState.refreshToken])) return null
    }
    return atomicState.spToken
}

// ---------- HTTP ----------

private void api(String method, String path, Map query, Map body, String callback, Map data = [:]) {
    String token = validToken()
    if (!token) { log.warn "Spotify bağlı değil"; return }
    Map p = [uri: API, path: path, headers: [Authorization: "Bearer ${token}"],
             contentType: "application/json", timeout: 15]
    if (query) p.query = query
    if (method != "GET") {
        p.requestContentType = "application/json"
        p.body = JsonOutput.toJson(body ?: [:])
    }
    if (method == "GET") asynchttpGet(callback, p, data)
    else if (method == "PUT") asynchttpPut(callback, p, data)
    else asynchttpPost(callback, p, data)
}

private Map jsonOf(resp) {
    return resp.data ? new JsonSlurper().parseText(resp.data) : [:]
}

private boolean failed(resp, String what) {
    if (resp.status >= 200 && resp.status < 300) return false
    if (resp.status == 401) atomicState.expiresAt = 0
    log.warn "${what}: HTTP ${resp.status} ${resp.hasError() ? resp.getErrorData() : ''}"
    return true
}

// ---------- Durum ----------

def poll() {
    if (!atomicState.refreshToken) return
    runIn((pollSeconds ?: 10) as int, "poll")
    api("GET", "/v1/me/player", [additional_types: "episode"], null, "pollResponse")
}

def pollResponse(resp, data) {
    if (resp.status == 429) {
        int wait = (resp.headers?.'Retry-After' ?: "60").toString().toInteger()
        log.warn "Rate limit, ${wait} sn bekleniyor"
        runIn(wait + 1, "poll")
        return
    }
    if (resp.status == 204) {   // hiçbir cihazda oturum yok
        publish("stopped", null, null, null, null)
        return
    }
    if (failed(resp, "poll")) return

    Map j = jsonOf(resp)
    if (j.is_playing) atomicState.stopped = false
    String status = j.is_playing ? "playing" : (atomicState.stopped ? "stopped" : "paused")
    Map item = j.item
    String artist = item?.artists ? item.artists*.name.join(", ") : item?.show?.name
    String album = item?.album?.name ?: item?.show?.name
    publish(status, j.device?.name, item?.name, artist, album)
}

private void publish(String status, device, track, artist, album) {
    def d = child()
    if (!d) return
    [transportStatus: status, playingDevice: device, trackName: track,
     artistName: artist, albumName: album].each { name, value ->
        d.sendEvent(name: name, value: value ?: "-")   // aynı değer tekrar event üretmez
    }
}

// ---------- Kontroller (device çağırır) ----------

def cmdPlay() {
    atomicState.stopped = false
    startPlayback(null)
}

def cmdPause() {
    atomicState.stopped = false
    api("PUT", "/v1/me/player/pause", null, null, "commandResponse", [what: "pause"])
}

// Spotify'da stop yok: pause + şarkının başına sar
def cmdStop() {
    atomicState.stopped = true
    api("PUT", "/v1/me/player/pause", null, null, "stopSeek")
}

def stopSeek(resp, data) {
    api("PUT", "/v1/me/player/seek", [position_ms: "0"], null, "commandResponse", [what: "stop"])
}

def cmdNext() {
    api("POST", "/v1/me/player/next", null, null, "commandResponse", [what: "next"])
}

def cmdPrevious() {
    api("POST", "/v1/me/player/previous", null, null, "commandResponse", [what: "previous"])
}

def commandResponse(resp, data) {
    failed(resp, data.what)
    runIn(1, "poll")
}

private void startPlayback(Map body) {
    String wanted = child()?.selectedDevice()
    if (wanted) {
        api("GET", "/v1/me/player/devices", null, null, "devicesResponse", [body: body, wanted: wanted])
    } else {
        api("PUT", "/v1/me/player/play", null, body, "playResponse", [body: body])
    }
}

def playResponse(resp, data) {
    if (resp.status == 404 && !data.retried) {   // aktif cihaz yok
        api("GET", "/v1/me/player/devices", null, null, "devicesResponse", [body: data.body])
        return
    }
    failed(resp, "play")
    runIn(1, "poll")
}

def devicesResponse(resp, data) {
    if (failed(resp, "devices")) return
    List list = jsonOf(resp).devices ?: []
    publishDevices(list)
    Map target
    if (data.wanted) {
        target = list.find { it.name == data.wanted }
        if (!target) { log.warn "Seçili cihaz şu an görünmüyor: ${data.wanted}"; return }
    } else {
        target = list.find { it.name?.equalsIgnoreCase(defaultDevice?.trim()) } ?: (list ? list[0] : null)
        if (!target) { log.warn "Spotify'da görünen cihaz yok; bir cihazda Spotify'ı açın"; return }
    }
    if (data.body == null && !target.is_active) {
        // devam ettirme: oturumu seçili cihaza aktar ve çal
        api("PUT", "/v1/me/player", null, [device_ids: [target.id], play: true], "commandResponse", [what: "transfer"])
    } else {
        api("PUT", "/v1/me/player/play", [device_id: target.id], data.body, "playResponse", [body: data.body, retried: true])
    }
}

// ---------- Cihaz listesi ----------

def loadDevices() {
    api("GET", "/v1/me/player/devices", null, null, "deviceListResponse")
}

def deviceListResponse(resp, data) {
    if (!failed(resp, "devices")) publishDevices(jsonOf(resp).devices ?: [])
}

private void publishDevices(List list) {
    log.info "Spotify cihazları (${list.size()}): " + list.collect { "${it.name} [${it.type}${it.is_restricted ? ', kısıtlı' : ''}]" }.join(", ")
    child()?.setDevices(list.findAll { !it.is_restricted }*.name.unique())
}

// ---------- Arama ----------

def cmdSearch(String text) {
    if (!text?.trim()) return
    api("GET", "/v1/search", [q: text.trim(), type: "track,artist,album", limit: "5"], null, "searchResponse")
}

def searchResponse(resp, data) {
    if (failed(resp, "search")) return
    Map j = jsonOf(resp)
    Map results = [:]
    def d = child()

    Map groups = [
        song  : [j.tracks?.items,  { "${it.name} – ${it.artists*.name.join(', ')} (${it.album?.name})" }],
        artist: [j.artists?.items, { "${it.name}" }],
        album : [j.albums?.items,  { "${it.name} – ${it.artists*.name.join(', ')}" }]
    ]
    groups.each { prefix, g ->
        List items = (g[0] ?: []).findAll { it }
        (1..5).each { n ->
            String key = "${prefix}${n}"
            Map item = n <= items.size() ? items[n - 1] : null
            d?.sendEvent(name: key, value: item ? g[1](item).toString() : "-")
            if (item) results[key] = [uri: item.uri, album: item.album?.uri]
        }
    }
    atomicState.results = results
}

def cmdPlayResult(String key) {
    Map r = atomicState.results?.get(key)
    if (!r) { log.warn "${key} için sonuç yok; önce arama yapın"; return }
    atomicState.stopped = false
    Map body
    if (key.startsWith("song")) {
        // Albüm bağlamında başlat: next/previous albümdeki diğer şarkılara geçsin
        body = r.album ? [context_uri: r.album, offset: [uri: r.uri]] : [uris: [r.uri]]
    } else {
        body = [context_uri: r.uri]
    }
    startPlayback(body)
}
