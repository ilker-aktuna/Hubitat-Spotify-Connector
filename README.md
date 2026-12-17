# Hubitat Spotify Connector

[Türkçe](README.tr.md)

Use your Spotify account as a virtual device on Hubitat Elevation: see what is playing and where, control playback, search, and play on the device you choose.

## Features

- Playback state: `playing` / `paused` / `stopped`
- Current device, track, artist and album
- Play, pause, stop, next, previous
- Search for songs, artists and albums (up to 5 of each)
- Play a search result and select the playback device from the Commands page

## Files

| File | Where it goes in Hubitat |
|---|---|
| `SpotifyConnectorDevice.groovy` | Drivers Code |
| `SpotifyConnectorApp.groovy` | Apps Code |

## Requirements

- A Hubitat Elevation hub that is online and registered to your Hubitat account
- A **Spotify Premium** account
- Access to the Spotify Developer Dashboard

> Some labels and log messages in the code are in Turkish. This guide quotes them as they appear on screen, with a translation.

## 1. Spotify Developer Dashboard

1. Sign in at https://developer.spotify.com/dashboard with your Spotify account.
2. Click **Create app**.
3. Fill in the form:
   - **App name:** for example `Hubitat Connector`
   - **App description:** a short description
   - **Redirect URI:** enter the address below and click **Add**
     ```
     https://cloud.hubitat.com/oauth/stateredirect
     ```
     It must match exactly (`https`, no trailing `/`).
   - **Which API/SDKs are you planning to use?:** **Web API**
4. Accept the terms and click **Save**.
5. On the app's **Settings** page, copy the **Client ID**, then click **View client secret** to get the **Client Secret**.
6. If the account you will connect in Hubitat is not the app owner's account, add that user's name and email on the **User Management** tab.

> In Development Mode an app works with at most 5 authorized users, and the app owner needs Premium.
>
> Never share your Client Secret or commit it to a repository. You do not need to put it in the code; you enter it in the app settings.

## 2. Hubitat installation

### Driver

1. **Drivers Code → + New Driver**
2. Paste the contents of `SpotifyConnectorDevice.groovy` and click **Save**.

### App

1. **Apps Code → + New App**
2. Paste the contents of `SpotifyConnectorApp.groovy` and click **Save**.

### Enable OAuth (required)

1. With the app code open in the editor, choose **OAuth** from the **⋮** menu at the top right (older interfaces have an **OAuth** button).
2. Click **Enable OAuth in App**.
3. Leave the generated values as they are and click **Update**.

The OAuth Client ID and Secret shown here **belong to Hubitat**. Do not enter them in the app settings; use the ones from the **Spotify** Dashboard.

### Add the app and connect to Spotify

1. **Apps → + Add User App → Spotify Connector**
2. Enter your Spotify **Client ID** and **Client Secret**.
3. Click **Spotify'a bağlan / yeniden bağlan** (Connect / reconnect to Spotify).
4. Approve the permissions on the Spotify page. When you see "Spotify bağlandı" (Spotify connected), close the tab.
5. Click **Done** on the app page.

A device named `Spotify` is created under **Devices**.

### App settings

| Setting | Description |
|---|---|
| Sorgulama aralığı (polling interval) | How often the state is read, in seconds (5–59, default 10) |
| Aktif cihaz yokken kullanılacak cihaz adı (fallback device name) | Used when no device is selected and none is active |

## 3. Usage

### Commands

| Command | Action |
|---|---|
| `play` | Starts or resumes playback |
| `pause` | Pauses |
| `stop` | Pauses and rewinds to the start of the track |
| `nextTrack` | Next track |
| `previousTrack` | Previous track |
| `search` | Searches for the text you enter |
| `playResult` | Plays a result (`song1`, `artist2`, `album3`, etc.) |
| `selectDevice` | Saves the playback device (`device1`–`device20` or `default`) |
| `refresh` | Updates the state and the device list |

### Search and play

1. Type your text in the `search` box and run the command.
2. Results appear under **Current States** as `song1`–`song5`, `artist1`–`artist5` and `album1`–`album5`.
3. Pick the matching code in the `playResult` list and run it.

Hubitat command lists are static, so the list shows codes instead of names. A selected song starts within its album, so `nextTrack` continues with the album.

### Select a playback device

1. Open Spotify on the device you want to use, then run `refresh`.
2. Check which names appear in `device1`–`device20` under **Current States**.
3. Pick one in the `selectDevice` list and run it. Your choice is shown in `selectedDevice`.

The choice is kept until you change it, and `play` and `playResult` use that device. Selecting alone does not start playback. An unavailable device is marked `(çevrimdışı)` (offline); if it is selected, nothing plays and a warning is logged.

If you have not selected a device, or you select `default`, the active Spotify device is used. If there is no active device, the fallback device from the app settings is used, and if that is not available, the first device in the list.

### Attributes (Rule Machine, dashboards)

`transportStatus`, `playingDevice`, `trackName`, `artistName`, `albumName`, `song1`–`song5`, `artist1`–`artist5`, `album1`–`album5`, `device1`–`device20`, `selectedDevice`

A value of `-` means there is no information.

## Troubleshooting

| Symptom | What to check |
|---|---|
| `INVALID_CLIENT: Invalid redirect URI` | Does the Redirect URI in the Dashboard match exactly? |
| Access token error on the app page | Is OAuth enabled in the app code? |
| `403` error | Is Premium active and the user added in User Management? `pause` can also return 403 when already paused. |
| A device is missing | Open Spotify on it and run `refresh`. The `Spotify cihazları` (Spotify devices) log line shows everything Spotify returns. Devices marked `kısıtlı` (restricted) cannot be controlled and are not listed. |
| `429` warning | Increase the polling interval. |

See the Hubitat **Logs** page for details.

## Limitations

- The Spotify API has no true stop command.
- State is polled, so it can lag by a few seconds.
- Up to 20 devices are listed.
- If two devices share a name, the first one is used.

This is not an official Spotify or Hubitat product.
