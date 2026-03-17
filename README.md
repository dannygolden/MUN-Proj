# 🛩️ Drone Command Center

A full-stack drone telemetry and video streaming platform for the **DJI Mavic 3 Pro**, consisting of:

- **Next.js Dashboard** — Web-based command center with Tailwind CSS
- **Kotlin Android App** — DJI MSDK v5 bridge that sends telemetry/video to the backend
- **Nginx RTMP Server** — Receives RTMP video from the drone app, converts to HLS for browser playback

---

## Architecture

```
┌──────────────────┐       RTMP Stream        ┌──────────────────┐
│  Android App     │ ───────────────────────► │  Nginx RTMP      │
│  (DJI MSDK v5)   │                          │  Server          │
│                  │   HTTP (telemetry,        │  :1935 RTMP      │
│  Kotlin +        │   health, errors,         │  :8080 HLS       │
│  Retrofit        │   notifications)          └────────┬─────────┘
└────────┬─────────┘                                    │ HLS
         │                                              ▼
         │ REST API                           ┌──────────────────┐
         └──────────────────────────────────► │  Next.js         │
                                              │  Dashboard       │
                                              │  :3000           │
                                              │                  │
                                              │  - Video feed    │
                                              │  - Drone map     │
                                              │  - Health status │
                                              │  - Missions      │
                                              │  - Error logs    │
                                              │  - Access logs   │
                                              │  - Notifications │
                                              └────────┬─────────┘
                                                       │
                                              ┌────────▼─────────┐
                                              │  PostgreSQL      │
                                              │  :5432           │
                                              └──────────────────┘
```

---

## Quick Start (Docker)

```bash
# Clone and navigate
cd drone_app

# Start all services (Postgres + Nginx RTMP + Dashboard)
docker compose up -d

# Run database migrations
cd dashboard
npx prisma migrate dev --name init

# Open the dashboard
# http://localhost:3000
```

---

## Dashboard (Next.js)

### Local Development

```bash
cd dashboard

# Install dependencies
npm install

# Copy env file and configure
cp .env.example .env

# Generate Prisma client
npx prisma generate

# Run database migrations
npx prisma migrate dev --name init

# Start dev server
npm run dev
```

### Dashboard Features

| Feature | Route | Description |
|---------|-------|-------------|
| **Login** | `/login` | Email/password authentication (NextAuth.js) |
| **Overview** | `/dashboard` | Battery, altitude, speed, signal cards + notifications |
| **Video Feed** | `/dashboard/video` | Live HLS video from drone via Nginx RTMP |
| **Drone Map** | `/dashboard/map` | Real-time drone position on OpenStreetMap with flight path |
| **Missions** | `/dashboard/missions` | Create waypoint missions by clicking on the map |
| **Health** | `/dashboard/health` | Drone & controller health (GPS, IMU, compass, motors, battery) |
| **Error Logs** | `/dashboard/errors` | Filterable error logs from the drone |
| **Access Logs** | `/dashboard/access-logs` | User access audit trail |
| **Notifications** | `/dashboard/notifications` | DJI warnings, alerts, and system notifications |

### API Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/auth/register` | Register new user |
| POST/GET | `/api/telemetry` | Ingest/query telemetry |
| POST/GET | `/api/health` | Ingest/query drone health |
| POST/GET | `/api/errors` | Ingest/query error logs |
| POST/GET/PATCH | `/api/notifications` | Ingest/query/mark-read notifications |
| POST/GET | `/api/missions` | Create/list missions |
| PATCH/DELETE | `/api/missions/[id]` | Update/delete missions |
| GET | `/api/access-logs` | Query access logs |

---

## Android App (Kotlin)

### Prerequisites

1. **Android Studio** (latest stable)
2. **DJI Developer Account** — Register at [developer.dji.com](https://developer.dji.com)
3. **DJI MSDK v5 API Key** — Create an app and get your API key
4. **DJI Mavic 3 Pro** with a compatible controller

### Setup

```bash
# Open in Android Studio
cd android
# File -> Open -> select this directory

# Configure your DJI API key in AndroidManifest.xml
# Replace YOUR_DJI_API_KEY_HERE with your actual key

# Configure backend URL in app/build.gradle.kts
# Change BACKEND_URL to your server's IP address

# Build and run on a device connected to the DJI controller
```

### What the Android App Does

1. **Connects to DJI drone** via MSDK v5 USB accessory
2. **Streams telemetry** (GPS, altitude, speed, heading, battery) to the backend every 1 second
3. **Streams health data** (flight mode, IMU, compass, motors, controller status) every 5 seconds
4. **Forwards DJI notifications** (low battery, motor events, home point changes) to the backend
5. **Displays live camera feed** from the drone on the device screen
6. **RTMP video streaming** — The app can push the video feed to the Nginx RTMP server

### Important Notes

- The Android app **must be connected to the DJI controller via USB**
- For RTMP streaming, configure `RTMP_URL` in `build.gradle.kts` with your server's IP
- Use `10.0.2.2` for the Android emulator (maps to host `localhost`)
- For a physical device, use your server's LAN IP address

---

## Nginx RTMP Server

### Configuration

The Nginx RTMP server accepts video streams on port `1935` and converts them to HLS on port `8080`.

- **RTMP Ingest URL**: `rtmp://<server>:1935/live`
- **Stream Key**: `drone1` (configurable)
- **HLS Playback**: `http://<server>:8080/hls/drone1.m3u8`
- **Statistics**: `http://<server>:8080/stat`

### Testing with FFmpeg

```bash
# Test with a local video file
ffmpeg -re -i test_video.mp4 -c copy -f flv rtmp://localhost:1935/live/drone1

# Test with webcam
ffmpeg -f dshow -i video="Your Webcam" -c:v libx264 -preset veryfast -f flv rtmp://localhost:1935/live/drone1
```

---

## Tech Stack

| Component | Technology |
|-----------|------------|
| Dashboard Frontend | Next.js 15, React, Tailwind CSS, TypeScript |
| Dashboard Auth | NextAuth.js (credentials provider) |
| Maps | Leaflet + React-Leaflet + OpenStreetMap |
| Video Player | HLS.js |
| Database | PostgreSQL + Prisma ORM |
| Video Server | Nginx RTMP → HLS |
| Android App | Kotlin, DJI MSDK v5, Retrofit, Coroutines |
| Infrastructure | Docker Compose |

---

## Environment Variables

| Variable | Description | Default |
|----------|-------------|---------|
| `DATABASE_URL` | PostgreSQL connection string | `postgresql://drone_user:drone_pass@localhost:5432/drone_db` |
| `NEXTAUTH_SECRET` | JWT signing secret | (must set) |
| `NEXTAUTH_URL` | Dashboard URL | `http://localhost:3000` |
| `NEXT_PUBLIC_HLS_URL` | HLS playback base URL | `http://localhost:8080/hls` |
