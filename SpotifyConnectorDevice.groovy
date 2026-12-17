/**
 *  Spotify Connector Device (Driver)
 *  Sadece arayüz: tüm işi parent app (Spotify Connector) yapar.
 */
metadata {
    definition(name: "Spotify Connector Device", namespace: "ice", author: "Ice") {
        capability "Actuator"
        capability "Sensor"
        capability "Refresh"

        attribute "transportStatus", "string"   // playing / paused / stopped
        attribute "playingDevice", "string"
        attribute "trackName", "string"
        attribute "artistName", "string"
        attribute "albumName", "string"

        (1..5).each { n ->
            attribute "song${n}", "string"
            attribute "artist${n}", "string"
            attribute "album${n}", "string"
        }

        command "play"
        command "pause"
        command "stop"
        command "nextTrack"
        command "previousTrack"
        command "search", [[name: "Arama metni*", type: "STRING"]]

        attribute "selectedDevice", "string"
        (1..20).each { n -> attribute "device${n}", "string" }

        command "playResult", [[name: "Sonuç*", type: "ENUM", constraints:
            ["song1", "song2", "song3", "song4", "song5",
             "artist1", "artist2", "artist3", "artist4", "artist5",
             "album1", "album2", "album3", "album4", "album5"]]]
        command "selectDevice", [[name: "Cihaz*", type: "ENUM", constraints:
            ["default"] + (1..20).collect { "device${it}".toString() }]]
    }
}

def installed() { refresh() }

// seçilen cihaz (boş = Spotify'daki aktif cihaz); tekrar değiştirilene kadar saklanır
String selectedDevice() { return state.selectedDevice }

def selectDevice(String key) {
    if (key == "default") {
        state.remove("selectedDevice")
        sendEvent(name: "selectedDevice", value: "default")
        return
    }
    int i = key.replace("device", "").toInteger() - 1
    List slots = state.deviceSlots ?: []
    if (i >= slots.size()) { log.warn "${key} boş; önce refresh çalıştırın"; return }
    state.selectedDevice = slots[i]
    sendEvent(name: "selectedDevice", value: slots[i])
}

// app çağırır: her cihaz numarasını korur, yeni cihazlar sona eklenir
void setDevices(List names) {
    List slots = state.deviceSlots ?: []
    names.findAll { !(it in slots) }.each { name ->
        if (slots.size() < 20) {
            slots << name
        } else {
            int i = slots.findIndexOf { !(it in names) && it != state.selectedDevice }
            if (i >= 0) slots[i] = name
        }
    }
    state.deviceSlots = slots
    (1..20).each { n ->
        String name = n <= slots.size() ? slots[n - 1] : null
        String value = !name ? "-" : (name in names ? name : "${name} (çevrimdışı)")
        sendEvent(name: "device${n}", value: value)
    }
    sendEvent(name: "selectedDevice", value: state.selectedDevice ?: "default")
}

def refresh()               { parent.poll(); parent.loadDevices() }
def play()                  { parent.cmdPlay() }
def pause()                 { parent.cmdPause() }
def stop()                  { parent.cmdStop() }
def nextTrack()             { parent.cmdNext() }
def previousTrack()         { parent.cmdPrevious() }
def search(String text)     { parent.cmdSearch(text) }
def playResult(String key)  { parent.cmdPlayResult(key) }
