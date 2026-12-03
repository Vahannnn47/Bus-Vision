from typing import Optional

from fastapi import FastAPI, HTTPException, Query
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel

import engine

app = FastAPI(title="Bus Vision API", version="0.1.0")
app.add_middleware(CORSMiddleware, allow_origins=["*"], allow_methods=["*"], allow_headers=["*"])


class ChatRequest(BaseModel):
    message: str
    sim_time: Optional[str] = None  # "HH:MM" to simulate another time of day


def _check_stop(s):
    if s not in engine.STOPS:
        raise HTTPException(404, f"Unknown stop '{s}'. Use GET /stops for valid ids.")


@app.get("/health")
def health():
    return {"status": "ok", "time": engine.now_local().isoformat(timespec="seconds")}


@app.get("/stops")
def stops():
    return [{"id": k, "name_hy": v[0], "lat": v[1], "lon": v[2]} for k, v in engine.STOPS.items()]


@app.get("/routes")
def routes():
    return [{"number": n, "color": engine.ROUTE_COLORS[n], "stops": s, "path": [engine.pt(x) for x in s]}
            for n, s in engine.ROUTES.items()]


@app.get("/buses")
def buses(sim_time: Optional[str] = Query(None, description="HH:MM, simulate another time of day")):
    if sim_time:
        try:
            h, m = map(int, sim_time.strip().split(":"))
            if not (0 <= h < 24 and 0 <= m < 60):
                raise ValueError()
        except Exception:
            raise HTTPException(400, "Invalid sim_time format. Use 'HH:MM' e.g. '08:30'.")
    when = engine.now_local(sim_time)
    st = engine.build_live_state(when)
    segments = []
    for num, stops_ in engine.ROUTES.items():
        ratios = st["ratio"][num + ":A"]
        for i, (a, b) in enumerate(zip(stops_[:-1], stops_[1:])):
            segments.append(dict(route=num, from_stop=a, to_stop=b, ratio=round(float(ratios[i]), 2),
                                 path=[engine.pt(a), engine.pt(b)]))
    out = [dict(id=b["id"], number=b["number"], line=b["line"], next_stop=b["next_stop"], lat=b["lat"], lon=b["lon"],
                load=round(b["load"], 2), free=b["free"]) for b in st["buses"]]
    return {"time": when.strftime("%H:%M:%S"), "buses": out, "segments": segments}


@app.get("/plan")
def plan(origin: str, destination: str, sim_time: Optional[str] = None):
    _check_stop(origin)
    _check_stop(destination)
    if origin == destination:
        raise HTTPException(400, "Origin and destination must differ.")
    when = engine.now_local(sim_time)
    options = engine.plan(engine.build_live_state(when), origin, destination)
    return {"origin": origin, "destination": destination, "time": when.strftime("%H:%M"),
            "options": [engine.option_to_json(o) for o in options]}


@app.post("/chat")
def chat(req: ChatRequest):
    return engine.chat(req.message, engine.now_local(req.sim_time))
