# Flame Chat Server

Tiny server that powers the **Chat** and **Friends** screens in Flame Launcher.
No dependencies, only Node.js 16+.

## Run it
    node server.js            # listens on port 3000 (or $PORT)

In the launcher: Chat -> gear icon -> enter the server URL and your chat name.

## Where to host
- **Free cloud** (Render, Railway, Replit, Glitch...): create a Node project from this folder,
  start command `node server.js`. Use the `https://` URL they give you.
- **Your own phone/PC (friends on the same Wi-Fi)**: run it in Termux (`pkg install nodejs`)
  or on a PC and use `http://<your-ip>:3000`.

Everyone who wants to chat together must use the **same server URL**.
Messages are kept in memory only (last 1000) and are lost when the server restarts.
