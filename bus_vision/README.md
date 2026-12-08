# Bus Vision – backend + Android app

```
bus_vision/
├── backend/   FastAPI service (models, live fleet, route planner, chat)
└── android/   Android Studio project (Kotlin, Jetpack Compose, Retrofit, OpenStreetMap)
```

All data is **simulated** (approximate Yerevan stops, demo routes 44/18/259/77). Replace `engine.build_live_state`
with real GPS / GTFS-Realtime later; the API and the app stay the same.

## 1. Run the backend

```bash
cd backend
python -m venv .venv && source .venv/bin/activate     # Windows: .venv\Scripts\activate
pip install -r requirements.txt
uvicorn main:app --host 0.0.0.0 --port 8000
```

First start trains the two ML models (~3 s) and caches them in `backend/models/`.
Open http://localhost:8000/docs to try every endpoint.

| Endpoint | Purpose |
|---|---|
| `GET /health` | server check |
| `GET /stops` | stops (id, Armenian name, lat/lon) |
| `GET /routes` | routes with stop order + path |
| `GET /buses` | live buses (position, free places) + congestion per road segment |
| `GET /plan?origin=Komitas&destination=Zeytun` | up to 3 route options + notification timeline |
| `POST /chat` `{"message": "Կոմիտասից Օպերա"}` | chat (Armenian/English) → answer + options |

Add `sim_time=08:30` (or `"sim_time"` in the chat body) to simulate rush hour.
Optional: `export ANTHROPIC_API_KEY=...` makes `/chat` use Claude for understanding and phrasing (works offline without it).

Docker: `docker build -t busvision backend && docker run -p 8000:8000 busvision`

### Backend inside Google Colab (no local Python needed)
```python
!pip -q install fastapi "uvicorn[standard]" pyngrok nest_asyncio scikit-learn networkx joblib pandas numpy anthropic
# upload engine.py and main.py to /content first (Files panel), then:
import nest_asyncio, uvicorn, threading
from pyngrok import ngrok
nest_asyncio.apply()
ngrok.set_auth_token("YOUR_NGROK_TOKEN")          # free token from ngrok.com
threading.Thread(target=lambda: uvicorn.run("main:app", host="0.0.0.0", port=8000), daemon=True).start()
print(ngrok.connect(8000).public_url)             # put this URL (+ "/") into Config.BASE_URL
```
Colab sessions stop when idle, so this is for demos only.

## 2. Open the Android app

1. Install **Android Studio** (Koala or newer) with an SDK for API 35.
2. *File → Open* → select the `android/` folder. Let Gradle sync (it downloads Gradle 8.9 and dependencies).
3. Edit `app/src/main/java/com/busvision/app/Config.kt`:
   * **Emulator:** keep `http://10.0.2.2:8000/` (the emulator's alias for your computer).
   * **Real phone (same Wi-Fi):** `http://<your-PC-IP>:8000/` (find it with `ipconfig` / `ifconfig`); allow port 8000 in your firewall.
   * **Colab / cloud:** the public https URL, ending with `/`.
4. Start the backend, then press **Run ▶**.

## 3. What the app does

* **Map tab** – OpenStreetMap with live buses (marker tint = free places), roads coloured by congestion, refreshed every 5 s.
* **Plan tab** – choose two stops → up to 3 options (fastest / comfortable / balanced). *Show on map* draws it; *Start trip 🔔* sends the notifications ("Bus 18 is here, board now", "Next stop: get off"…).
* **Chat tab** – write in Armenian or English (e.g. `Կոմիտասից Օպերա`). Answers come from the planner; options can be opened in the Plan tab.

Notifications are sped up 30× for demos (`Config.DEMO_SPEEDUP`, set `1f` for real time).

## 4. Next steps toward production
* Real data: GTFS / operator GPS feed, passenger counts (YOLOv8 on a bus camera, or door sensors), traffic API.
* Foreground service + location + FCM for trip notifications while the app is closed.
* Auth, rate limiting and HTTPS on the backend; keep API keys on the server only.
* Free-text stop search/autocomplete (real stops will be hundreds, not 13).

---
*Project maintained and configured for BusVision system.*

