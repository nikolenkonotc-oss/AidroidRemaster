# Aidroid Remaster — FreeLLMAPI on Android

Aidroid Remaster can provision the upstream FreeLLMAPI router locally on Android through Termux.

## What setup automates

- Checks the local FreeLLMAPI endpoint.
- Updates installed Termux packages, reinstalls `libc++`, Node.js LTS, and Git, then verifies Node can actually start (not merely that its executable exists). This repairs stale native-library combinations such as `CANNOT LINK EXECUTABLE: __hash_memory`.
- Clones or safely fast-forward updates the upstream FreeLLMAPI repository in `~/aidroid/freellmapi`.
- Installs npm dependencies and generates a private `.env` file with a random encryption key.
- Binds FreeLLMAPI to `127.0.0.1:3001`, never to the public network.
- Creates a random local FreeLLMAPI dashboard account and an Aidroid client-profile token.
- Stores generated credentials in Aidroid's secure credential storage.
- Enables available keyless providers, fetches the model catalog, and selects `auto`.
- Writes a Termux:Boot startup script and uses Termux:API wake lock when that add-on is already present.

## One-time Android requirements

1. Install Termux from F-Droid and open it once.
2. Grant Aidroid the Android `RUN_COMMAND` permission when prompted.
3. If Termux rejects external commands, set `allow-external-apps=true` in Termux's `~/.termux/termux.properties` and restart Termux.
4. For startup after device reboot, install Termux:Boot from the same source and open it once. Termux:API is optional but can help prevent Android from suspending the router.

Android does not allow Aidroid to silently install other apps or grant their permissions. These are one-time user actions.

## Credentials and free-tier limits

Aidroid creates only its own local FreeLLMAPI dashboard account and inference client-profile token. It cannot create API keys for Google, Groq, or other upstream providers. Providers that support anonymous/keyless access can be enabled automatically; other providers require the user's own keys.

The upstream README's aggregate monthly free-tier capacity is not an individual user token balance. Actual availability depends on provider accounts, quotas, routing catalog, and upstream outages.

## Runtime limitations

The upstream project's Android Termux path is experimental/community-supported. Android battery management can suspend Termux. The generated boot script requires Termux:Boot; Termux:API wake lock is optional. FreeLLMAPI synchronizes its model catalog according to its own free/live catalog policy. This Aidroid integration does not claim an independent always-on updater for the router's source code.
